// Marea epub shell: minimal bridge around foliate-js <foliate-view>.
// Android side exposes window.AndroidEpub.onEvent(jsonString).
// Book bytes are fetched same-origin from /book/current (WebViewAssetLoader
// path handler mapping the content:// Uri); nothing leaves the device.
import './view.js'

const emit = obj => {
    try { window.AndroidEpub?.onEvent(JSON.stringify(obj)) } catch (e) { /* bridge gone */ }
}

let view = null
let fontSize = 18
let dark = false
let purifyOn = true
let purifyRules = []
let lastCfi = ''
let purifyRulesRaw = []
let readerStyle = { background: '#ffffff', foreground: '#3e3d3b', lineHeight: 1.6 }
let sawLoad = false
let sawRelocate = false

const css = () => `
    html {
        color-scheme: ${dark ? 'dark' : 'light'};
        font-size: ${fontSize}px !important;
    }
    html:is(#_#_, html), body:is(#_#_, body) {
        background: ${readerStyle.background} !important;
        background-color: ${readerStyle.background} !important;
        color: ${readerStyle.foreground} !important;
        -webkit-text-fill-color: currentColor !important;
    }
    body:is(#_#_, body) :is(#_#_, *):not(a):not(a *):not(svg):not(svg *) {
        color: ${readerStyle.foreground} !important;
        -webkit-text-fill-color: currentColor !important;
        background-color: transparent !important;
    }
    body {
        font-family: sans-serif;
        line-height: ${readerStyle.lineHeight} !important;
    }
    h1:is(#_#_, h1), h2:is(#_#_, h2), h3:is(#_#_, h3),
    h4:is(#_#_, h4), h5:is(#_#_, h5), h6:is(#_#_, h6) {
        color: ${readerStyle.foreground} !important;
        line-height: 1.35 !important;
    }
    a:is(#_#_, a), a:is(#_#_, a) :is(#_#_, *) {
        color: ${dark ? '#8ab4f8' : '#834e00'} !important;
        -webkit-text-fill-color: currentColor !important;
    }
    p, li, blockquote, dd {
        line-height: ${readerStyle.lineHeight} !important;
        text-align: justify;
        margin-top: 0;
        margin-bottom: 0.35em;
    }
    pre { white-space: pre-wrap !important; }
`

const stripInlineColors = doc => {
    if (!doc?.body) return
    const clear = el => {
        const s = el?.style
        if (!s?.length) return
        s.removeProperty('color')
        s.removeProperty('-webkit-text-fill-color')
        s.removeProperty('background')
        s.removeProperty('background-color')
    }
    clear(doc.documentElement)
    clear(doc.body)
    for (const el of doc.body.querySelectorAll('[style]')) {
        if (el.closest('svg')) continue
        clear(el)
    }
}

const applyStyle = () => {
    document.body.classList.toggle('dark', dark)
    document.documentElement.style.colorScheme = dark ? 'dark' : 'light'
    document.documentElement.style.background = readerStyle.background
    document.body.style.background = readerStyle.background
    try { view?.renderer?.setStyles?.(css()) } catch (e) { /* fixed-layout has no setStyles */ }
}


// 替换净化（v1.13.1）：复用 Legado 已启用的正文替换规则（原生侧从同一
// Room 库读出传入），章节 load 事件在分页渲染前触发，此时只改文本节点
// 的 nodeValue，不动标签结构，CFI 元素路径不变。@js: 规则依赖 Rhino
// 绑定（result/chapter/book），壳页 CSP 禁 eval，跳过并计数上报。
const compileRule = rule => {
    if (!rule.pattern) return null
    if (rule.replacement?.startsWith('@js:')) return 'skip-js'
    if (!rule.isRegex) return { literal: rule.pattern, replacement: rule.replacement ?? '' }
    let pattern = rule.pattern
    let flags = 'g'
    const inline = pattern.match(/^\(\?([ims]+)\)/)
    if (inline) { flags += inline[1]; pattern = pattern.slice(inline[0].length) }
    // Java \Q...\E 字面段转义
    pattern = pattern.replace(/\\Q([\s\S]*?)\\E/g, (_, lit) =>
        lit.replace(/[.*+?^${}()|[\]\\]/g, '\\$&'))
    if (pattern.includes('\\p{')) flags += 'u'
    try {
        return { regex: new RegExp(pattern, [...new Set(flags)].join('')),
                 replacement: jsReplacement(rule.replacement ?? '') }
    } catch (e) { return 'skip-invalid' }
}

// Java appendReplacement 替换串 -> JS replace 替换串：
// $0 是整段匹配（JS 写 $&），\$ 是字面 $（JS 写 $$），$1..$9 两边一致。
const jsReplacement = rep => rep
    .replace(/\\\$/g, '\u0001')
    .replace(/\$0(?!\d)/g, () => '$&')
    .replace(/\u0001/g, () => '$$')

const setPurifyRules = (rules, on) => {
    purifyOn = !!on
    purifyRules = []
    let skipped = 0
    for (const rule of rules ?? []) {
        const compiled = compileRule(rule)
        if (compiled === 'skip-js' || compiled === 'skip-invalid') skipped++
        else if (compiled) purifyRules.push(compiled)
    }
    return skipped
}

const purifyDoc = doc => {
    if (!purifyOn || !purifyRules.length || !doc?.body) return
    const walker = doc.createTreeWalker(doc.body, NodeFilter.SHOW_TEXT, {
        acceptNode: node => {
            const tag = node.parentElement?.tagName
            return (tag === 'SCRIPT' || tag === 'STYLE' || tag === 'TEXTAREA')
                ? NodeFilter.FILTER_REJECT : NodeFilter.FILTER_ACCEPT
        },
    })
    const nodes = []
    while (walker.nextNode()) nodes.push(walker.currentNode)
    for (const node of nodes) {
        let text = node.nodeValue
        if (!text?.trim()) continue
        for (const rule of purifyRules) {
            text = rule.regex
                ? text.replace(rule.regex, rule.replacement)
                : text.split(rule.literal).join(rule.replacement)
        }
        if (text !== node.nodeValue) node.nodeValue = text
    }
}

const reloadCurrent = () => {
    // 同章节重新 display 会重新 load 文档，净化开关/规则变更即时生效
    if (view && lastCfi) view.goTo(lastCfi)?.catch?.(() => {})
}

const flattenToc = (items, depth, out) => {
    for (const item of items ?? []) {
        const label = typeof item.label === 'string' ? item.label : ''
        if (label) out.push({ label, href: item.href ?? '', depth })
        if (item.subitems?.length) flattenToc(item.subitems, depth + 1, out)
    }
    return out
}

const titleOf = book => {
    const t = book?.metadata?.title
    if (typeof t === 'string') return t
    if (t && typeof t === 'object') return t[Object.keys(t)[0]] ?? ''
    return ''
}

async function open(name, cfi, initialFraction) {
    try {
        const res = await fetch('/book/current')
        if (!res.ok) throw new Error('book fetch ' + res.status)
        const blob = await res.blob()
        const file = new File([blob], name || 'book.epub')
        view = document.createElement('foliate-view')
        document.body.append(view)
        view.addEventListener('relocate', e => {
            sawRelocate = true
            const d = e.detail ?? {}
            lastCfi = d.cfi ?? lastCfi
            emit({
                type: 'relocate',
                cfi: d.cfi ?? '',
                fraction: d.fraction ?? 0,
                tocLabel: d.tocItem?.label ?? '',
            })
        })
        view.addEventListener('load', e => {
            sawLoad = true
            const doc = e.detail?.doc
            if (!doc) return
            try { stripInlineColors(doc) } catch (err) { /* keep reading */ }
            try { purifyDoc(doc) } catch (err) { /* 单章净化失败不挡阅读 */ }
            try {
                const fr = doc.defaultView?.frameElement?.getBoundingClientRect?.()
                const cs = doc.defaultView?.getComputedStyle?.(doc.body)
                console.log('[marea-load]', JSON.stringify({
                    url: doc.URL,
                    textLen: doc.body?.innerText?.trim?.().length ?? 0,
                    vp: [window.innerWidth, window.innerHeight],
                    frame: fr ? [Math.round(fr.width), Math.round(fr.height)] : null,
                    color: cs?.color,
                    bg: cs?.backgroundColor,
                }))
            } catch (err) { /* diag only */ }
            doc.addEventListener('click', ev => {
                if (ev.target?.closest?.('a[href]')) return
                // Translate iframe-local clientX into outer viewport X so
                // multi-page columnized chapters (where iframe width = N * pageWidth)
                // still map left/center/right taps accurately on page 2+.
                const frameRect = doc.defaultView?.frameElement?.getBoundingClientRect?.()
                const viewportX = (frameRect?.left ?? 0) + ev.clientX
                const viewportW = window.innerWidth || doc.documentElement?.clientWidth || 1
                const x = viewportX / Math.max(viewportW, 1)
                if (x < 0.3) view.prev()
                else if (x > 0.7) view.next()
                else emit({ type: 'tap-center' })
            })
        })
        // Fallback tap handler for clicks on top/bottom margin bands outside the iframe
        view.addEventListener('click', ev => {
            const x = ev.clientX / Math.max(window.innerWidth || 1, 1)
            if (x < 0.3) view.prev()
            else if (x > 0.7) view.next()
            else emit({ type: 'tap-center' })
        })
        await view.open(file)
        // Legado-like page margins (must include CSS unit 'px'; unitless
        // breaks paginator's CSS grid-template-rows minmax() and collapses height to 0).
        view.renderer?.setAttribute?.('margin', '36px')
        view.renderer?.setAttribute?.('gap', '6%')
        applyStyle()
        emit({
            type: 'ready',
            title: titleOf(view.book),
            toc: flattenToc(view.book?.toc, 0, []),
        })
        // Watchdog: if the first section never loads/relocates (e.g. a
        // WebView that blocks blob: iframe navigation), report an error
        // so native side falls back to Legado instead of a blank page.
        setTimeout(() => {
            if (!sawLoad && !sawRelocate)
                emit({ type: 'error', message: 'first section load timeout' })
        }, 15000)
        await view.init(cfi ? { lastLocation: cfi } : { showTextStart: true })
        // v1.13.2：无 foliate 进度但书架有 Legado 进度时，按比例定位
        if (!cfi && initialFraction > 0) {
            await view.goToFraction(Math.min(initialFraction, 1))?.catch?.(() => {})
        }
    } catch (e) {
        emit({ type: 'error', message: String(e?.message ?? e) })
    }
}

window.MareaEpub = {
    open: (name, cfi, size, isDark, rules, purify, initialFraction, style) => {
        fontSize = size || 20
        dark = !!isDark
        if (style) readerStyle = { ...readerStyle, ...style }
        applyStyle()
        purifyRulesRaw = rules ?? []
        const skipped = setPurifyRules(purifyRulesRaw, purify)
        if (skipped) emit({ type: 'purify-skipped', count: skipped })
        open(name, cfi, initialFraction || -1)
    },
    setPurify: (on, rules) => {
        const skipped = setPurifyRules(rules ?? purifyRulesRaw, on)
        if (rules) purifyRulesRaw = rules
        if (skipped) emit({ type: 'purify-skipped', count: skipped })
        reloadCurrent()
    },
    next: () => view?.next(),
    prev: () => view?.prev(),
    nextSection: () => view?.renderer?.nextSection?.() ?? view?.next(),
    prevSection: () => view?.renderer?.prevSection?.() ?? view?.prev(),
    goToHref: href => { view?.goTo(href)?.catch?.(() => {}) },
    goToFraction: f => { view?.goToFraction(f)?.catch?.(() => {}) },
    setFontSize: size => { fontSize = size; applyStyle() },
    setDark: isDark => { dark = !!isDark; applyStyle() },
    setStyle: style => {
        if (style) readerStyle = { ...readerStyle, ...style }
        applyStyle()
    },
    search: async query => {
        if (!view || !query) return
        try {
            for await (const result of view.search({ query })) {
                if (result === 'done') break
                if (result?.cfi) {
                    await view.goTo(result.cfi)
                    emit({ type: 'search-found', excerpt: result.excerpt ?? '' })
                    return
                }
            }
            emit({ type: 'search-none' })
        } catch (e) {
            emit({ type: 'search-none' })
        }
    },
}
emit({ type: 'shell-ready' })
