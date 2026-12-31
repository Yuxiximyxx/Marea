// Marea epub shell: bridge around foliate-js <foliate-view>.
// Android side exposes window.AndroidEpub.onEvent(jsonString).
// Book bytes are fetched same-origin from /book/current (WebViewAssetLoader
// path handler mapping the content:// Uri); nothing leaves the device.
import './view.js'
import { Overlayer } from './overlayer.js'

const emit = obj => {
    try { window.AndroidEpub?.onEvent(JSON.stringify(obj)) } catch (e) { /* bridge gone */ }
}

const TTS_KEY = 'marea-tts-active'

const FONT_STACKS = {
    original: '',
    sans: '"Noto Sans CJK SC", "PingFang SC", "Roboto", sans-serif',
    serif: '"Noto Serif CJK SC", "Songti SC", Georgia, serif',
    mono: '"JetBrains Mono", "Roboto Mono", ui-monospace, monospace',
}

let view = null
let fontSize = 20
let dark = false
let purifyOn = true
let purifyRules = []
let purifyRulesRaw = []
let lastCfi = ''
let lastRange = null
let currentSectionIndex = 0
let sawLoad = false
let sawRelocate = false
let searchToken = 0
let ttsActive = false
let ttsPendingAdvance = false

// Saved annotations keyed by CFI: { value, color, style, note, text, chapter }
const annotationMap = new Map()

let readerStyle = {
    background: '#ffffff',
    foreground: '#3e3d3b',
    accent: '#834e00',
    lineHeight: 1.6,
    paragraphSpacing: 0.4,
    marginV: 32,
    marginH: 6,
    fontFamily: 'original',
    fontWeight: 400,
    textAlign: 'justify',
    pageAnim: 'slide', // 'slide' | 'fade' | 'none' | 'scroll'
    columns: 'auto',   // 'auto' | 'single' | 'double'
}

const resolvedAccent = () => readerStyle.accent || (dark ? '#8ab4f8' : '#834e00')

const css = () => {
    const stack = FONT_STACKS[readerStyle.fontFamily] || ''
    const fontFamilyCss = stack
        ? `body, p, div, span, li, blockquote, dd { font-family: ${stack} !important; }`
        : ''
    const weight = Number(readerStyle.fontWeight) || 400
    const fontWeightCss = weight !== 400
        ? `body, p, li, blockquote, dd { font-weight: ${weight} !important; }`
        : ''
    const align = readerStyle.textAlign === 'left' ? 'left' : 'justify'
    const paraGap = Number.isFinite(Number(readerStyle.paragraphSpacing))
        ? Number(readerStyle.paragraphSpacing)
        : 0.4
    return `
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
            line-height: ${readerStyle.lineHeight} !important;
        }
        ${fontFamilyCss}
        ${fontWeightCss}
        h1:is(#_#_, h1), h2:is(#_#_, h2), h3:is(#_#_, h3),
        h4:is(#_#_, h4), h5:is(#_#_, h5), h6:is(#_#_, h6) {
            color: ${readerStyle.foreground} !important;
            line-height: 1.35 !important;
        }
        a:is(#_#_, a), a:is(#_#_, a) :is(#_#_, *) {
            color: ${resolvedAccent()} !important;
            -webkit-text-fill-color: currentColor !important;
        }
        p, li, blockquote, dd {
            line-height: ${readerStyle.lineHeight} !important;
            text-align: ${align} !important;
            margin-top: 0;
            margin-bottom: ${paraGap}em !important;
        }
        pre, code { white-space: pre-wrap !important; }
    `
}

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

const applyLayoutAttributes = () => {
    const r = view?.renderer
    if (!r?.setAttribute) return
    // Always include CSS unit 'px' on margin (unitless breaks grid-template-rows minmax).
    const mv = Math.max(8, Math.min(80, Math.round(Number(readerStyle.marginV) || 32)))
    const mh = Math.max(2, Math.min(18, Number(readerStyle.marginH) || 6))
    r.setAttribute('margin', `${mv}px`)
    r.setAttribute('gap', `${mh}%`)

    const anim = readerStyle.pageAnim || 'slide'
    if (anim === 'scroll') {
        r.setAttribute('flow', 'scrolled')
        r.removeAttribute('animated')
    } else {
        r.setAttribute('flow', 'paginated')
        if (anim === 'slide') r.setAttribute('animated', '')
        else r.removeAttribute('animated')
    }

    const cols = readerStyle.columns || 'auto'
    if (cols === 'single') {
        r.setAttribute('max-column-count', '1')
        r.setAttribute('max-column-count-portrait', '1')
        r.setAttribute('max-inline-size', '1440px')
    } else if (cols === 'double') {
        r.setAttribute('max-column-count', '2')
        r.setAttribute('max-column-count-portrait', '2')
        r.setAttribute('max-inline-size', '360px')
    } else {
        r.setAttribute('max-column-count', '2')
        r.setAttribute('max-column-count-portrait', '1')
        r.setAttribute('max-inline-size', '720px')
    }
}

const applyStyle = () => {
    document.body.classList.toggle('dark', dark)
    document.documentElement.style.colorScheme = dark ? 'dark' : 'light'
    document.documentElement.style.background = readerStyle.background
    document.body.style.background = readerStyle.background
    applyLayoutAttributes()
    try { view?.renderer?.setStyles?.(css()) } catch (e) { /* fixed-layout has no setStyles */ }
}

const triggerFadeTurn = () => {
    if (readerStyle.pageAnim !== 'fade' || !view) return
    view.classList.add('fade-turning')
    requestAnimationFrame(() => {
        requestAnimationFrame(() => view?.classList?.remove('fade-turning'))
    })
}

// 替换净化（v1.13.1）：复用 Legado 已启用的正文替换规则，只改文本节点 nodeValue。
const compileRule = rule => {
    if (!rule.pattern) return null
    if (rule.replacement?.startsWith('@js:')) return 'skip-js'
    if (!rule.isRegex) return { literal: rule.pattern, replacement: rule.replacement ?? '' }
    let pattern = rule.pattern
    let flags = 'g'
    const inline = pattern.match(/^\(\?([ims]+)\)/)
    if (inline) { flags += inline[1]; pattern = pattern.slice(inline[0].length) }
    pattern = pattern.replace(/\\Q([\s\S]*?)\\E/g, (_, lit) =>
        lit.replace(/[.*+?^${}()|[\]\\]/g, '\\$&'))
    if (pattern.includes('\\p{')) flags += 'u'
    try {
        return {
            regex: new RegExp(pattern, [...new Set(flags)].join('')),
            replacement: jsReplacement(rule.replacement ?? ''),
        }
    } catch (e) { return 'skip-invalid' }
}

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

// --- Highlights & Annotations ---

const drawSavedAnnotationsForSection = index => {
    if (!view || !annotationMap.size) return
    for (const ann of annotationMap.values()) {
        try {
            const resolved = view.resolveNavigation(ann.value)
            if (resolved && resolved.index === index) {
                view.addAnnotation(ann)?.catch?.(() => {})
            }
        } catch (e) { /* skip unresolvable */ }
    }
}

const setupSelectionListener = (doc, index) => {
    let selTimer = null
    const notifySelection = () => {
        try {
            const sel = doc.defaultView?.getSelection?.()
            if (!sel || sel.isCollapsed || !sel.rangeCount) {
                emit({ type: 'selection-changed', active: false })
                return
            }
            const text = sel.toString().replace(/\s+/g, ' ').trim()
            if (!text) {
                emit({ type: 'selection-changed', active: false })
                return
            }
            const range = sel.getRangeAt(0)
            const cfi = view?.getCFI?.(index, range) ?? ''
            if (!cfi) return
            const rect = range.getBoundingClientRect()
            const frameRect = doc.defaultView?.frameElement?.getBoundingClientRect?.()
            const x = ((frameRect?.left ?? 0) + rect.left + rect.width / 2) / Math.max(window.innerWidth || 1, 1)
            const y = ((frameRect?.top ?? 0) + rect.top) / Math.max(window.innerHeight || 1, 1)
            emit({
                type: 'selection-changed',
                active: true,
                cfi,
                text: text.slice(0, 600),
                x: Math.max(0, Math.min(1, x)),
                y: Math.max(0, Math.min(1, y)),
            })
        } catch (e) { /* ignore transient selection errors */ }
    }
    doc.addEventListener('selectionchange', () => {
        if (selTimer) clearTimeout(selTimer)
        selTimer = setTimeout(notifySelection, 220)
    })
}

// --- TTS Support (built on foliate-js tts.js + Overlayer) ---

const ssmlToPlainText = ssml => {
    if (!ssml) return ''
    try {
        const doc = new DOMParser().parseFromString(ssml, 'application/xml')
        return (doc.documentElement?.textContent ?? '').replace(/\s+/g, ' ').trim()
    } catch (e) {
        return ssml.replace(/<[^>]+>/g, ' ').replace(/\s+/g, ' ').trim()
    }
}

const clearTtsOverlay = () => {
    try {
        for (const item of view?.renderer?.getContents?.() ?? []) {
            item?.overlayer?.remove?.(TTS_KEY)
        }
    } catch (e) { /* ignore */ }
}

const highlightTtsRange = range => {
    if (!range || !view) return
    try {
        view.renderer?.scrollToAnchor?.(range, false)
        const content = view.renderer?.getContents?.()?.[0]
        if (content?.overlayer) {
            content.overlayer.add(TTS_KEY, range, Overlayer.highlight, {
                color: dark ? '#8ab4f8' : '#e09132',
            })
        }
    } catch (e) { /* ignore */ }
}

async function ensureTtsReady() {
    if (!view) return null
    await view.initTTS('sentence', highlightTtsRange)
    return view.tts
}

async function emitTtsStep(direction) {
    if (!view) return
    const tts = await ensureTtsReady()
    if (!tts) {
        emit({ type: 'tts-ended' })
        return
    }
    let text = ''
    for (let guard = 0; guard < 30; guard++) {
        let ssml
        if (direction === 'start') {
            if (lastRange && lastRange.startContainer?.ownerDocument === tts.doc) {
                try {
                    ssml = tts.from(lastRange)
                    tts.setMark('0')
                } catch (e) {
                    ssml = tts.next(true)
                }
            } else {
                ssml = tts.next(true)
            }
            direction = 'next'
        } else if (direction === 'prev') {
            ssml = tts.prev(true)
        } else {
            ssml = tts.next(true)
        }
        if (ssml == null) break
        text = ssmlToPlainText(ssml)
        if (text) break
    }
    if (text) {
        emit({ type: 'tts-utterance', text })
        return
    }
    // Reached end of current chapter: advance to next section when playing forward
    if (direction === 'next' && ttsActive) {
        ttsPendingAdvance = true
        const prevIdx = currentSectionIndex
        await view.renderer?.nextSection?.()?.catch?.(() => {})
        // If we were already at the very last section, no load will fire
        setTimeout(() => {
            if (ttsPendingAdvance && currentSectionIndex === prevIdx) {
                ttsPendingAdvance = false
                ttsActive = false
                clearTtsOverlay()
                emit({ type: 'tts-ended' })
            }
        }, 600)
    } else if (direction === 'prev') {
        emit({ type: 'tts-boundary', boundary: 'start' })
    } else {
        ttsActive = false
        clearTtsOverlay()
        emit({ type: 'tts-ended' })
    }
}

async function open(name, cfi, initialFraction) {
    try {
        const res = await fetch('/book/current')
        if (!res.ok) throw new Error('book fetch ' + res.status)
        const blob = await res.blob()
        const file = new File([blob], name || 'book.epub')
        view = document.createElement('foliate-view')
        document.body.append(view)

        view.addEventListener('draw-annotation', e => {
            const { draw, annotation } = e.detail
            const color = annotation.color || '#f7c948'
            if (annotation.style === 'underline') {
                draw(Overlayer.underline, { color, width: 2.5 })
            } else {
                draw(Overlayer.highlight, { color })
            }
        })

        view.addEventListener('show-annotation', e => {
            const { value } = e.detail
            if (value) emit({ type: 'annotation-tap', cfi: value })
        })

        view.addEventListener('create-overlay', e => {
            drawSavedAnnotationsForSection(e.detail.index)
        })

        view.addEventListener('relocate', e => {
            sawRelocate = true
            const d = e.detail ?? {}
            lastCfi = d.cfi ?? lastCfi
            lastRange = d.range ?? lastRange
            const snippet = d.range?.toString?.()?.replace(/\s+/g, ' ')?.trim()?.slice(0, 90) ?? ''
            emit({
                type: 'relocate',
                cfi: d.cfi ?? '',
                fraction: d.fraction ?? 0,
                tocLabel: d.tocItem?.label ?? '',
                snippet,
                canGoBack: !!view.history?.canGoBack,
                canGoForward: !!view.history?.canGoForward,
                locCurrent: d.location?.current ?? -1,
                locTotal: d.location?.total ?? -1,
            })
        })

        view.addEventListener('load', e => {
            sawLoad = true
            const doc = e.detail?.doc
            const index = e.detail?.index ?? 0
            currentSectionIndex = index
            if (!doc) return
            try { stripInlineColors(doc) } catch (err) { /* keep reading */ }
            try { purifyDoc(doc) } catch (err) { /* single-chapter purify failure must not block */ }
            setupSelectionListener(doc, index)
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
                // If user is selecting text, don't flip page or toggle chrome
                const sel = doc.defaultView?.getSelection?.()
                if (sel && !sel.isCollapsed && sel.toString().trim().length > 0) return
                // Check if user tapped an existing highlight annotation
                const ov = view?.renderer?.getContents?.()?.find(x => x.doc === doc)?.overlayer
                if (ov) {
                    const [hitKey] = ov.hitTest(ev)
                    if (hitKey && hitKey !== TTS_KEY && !hitKey.startsWith('foliate-search:')) return
                }
                const frameRect = doc.defaultView?.frameElement?.getBoundingClientRect?.()
                const viewportX = (frameRect?.left ?? 0) + ev.clientX
                const viewportW = window.innerWidth || doc.documentElement?.clientWidth || 1
                const x = viewportX / Math.max(viewportW, 1)
                if (readerStyle.pageAnim === 'scroll') {
                    emit({ type: 'tap-center' })
                    return
                }
                if (x < 0.3) { triggerFadeTurn(); view.prev() }
                else if (x > 0.7) { triggerFadeTurn(); view.next() }
                else emit({ type: 'tap-center' })
            })
            if (ttsPendingAdvance && ttsActive) {
                ttsPendingAdvance = false
                setTimeout(() => emitTtsStep('next'), 180)
            }
        })

        // Fallback tap handler for clicks on top/bottom margin bands outside the iframe
        view.addEventListener('click', ev => {
            if (readerStyle.pageAnim === 'scroll') {
                emit({ type: 'tap-center' })
                return
            }
            const x = ev.clientX / Math.max(window.innerWidth || 1, 1)
            if (x < 0.3) { triggerFadeTurn(); view.prev() }
            else if (x > 0.7) { triggerFadeTurn(); view.next() }
            else emit({ type: 'tap-center' })
        })

        await view.open(file)
        applyStyle()
        emit({
            type: 'ready',
            title: titleOf(view.book),
            toc: flattenToc(view.book?.toc, 0, []),
        })
        setTimeout(() => {
            if (!sawLoad && !sawRelocate)
                emit({ type: 'error', message: 'first section load timeout' })
        }, 15000)
        await view.init(cfi ? { lastLocation: cfi } : { showTextStart: true })
        if (!cfi && initialFraction > 0) {
            await view.goToFraction(Math.min(initialFraction, 1))?.catch?.(() => {})
        }
    } catch (e) {
        emit({ type: 'error', message: String(e?.message ?? e) })
    }
}

window.MareaEpub = {
    open: (name, cfi, size, isDark, rules, purify, initialFraction, style, annotations) => {
        fontSize = size || 20
        dark = !!isDark
        if (style) readerStyle = { ...readerStyle, ...style }
        annotationMap.clear()
        for (const ann of annotations ?? []) {
            if (ann?.value) annotationMap.set(ann.value, ann)
        }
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
    next: () => { triggerFadeTurn(); return view?.next() },
    prev: () => { triggerFadeTurn(); return view?.prev() },
    nextSection: () => view?.renderer?.nextSection?.() ?? view?.next(),
    prevSection: () => view?.renderer?.prevSection?.() ?? view?.prev(),
    goToHref: href => { view?.goTo(href)?.catch?.(() => {}) },
    goToCfi: cfi => { view?.goTo(cfi)?.catch?.(() => {}) },
    goToFraction: f => { view?.goToFraction(f)?.catch?.(() => {}) },
    historyBack: () => { view?.history?.back?.() },
    historyForward: () => { view?.history?.forward?.() },
    setFontSize: size => { fontSize = size; applyStyle() },
    setDark: isDark => { dark = !!isDark; applyStyle() },
    setStyle: style => {
        if (style) {
            if (typeof style.fontSize === 'number') fontSize = style.fontSize
            if (typeof style.dark === 'boolean') dark = style.dark
            readerStyle = { ...readerStyle, ...style }
        }
        applyStyle()
    },
    setAnnotations: list => {
        for (const old of annotationMap.values()) {
            try { view?.deleteAnnotation?.(old) } catch (e) { /* ignore */ }
        }
        annotationMap.clear()
        for (const ann of list ?? []) {
            if (ann?.value) {
                annotationMap.set(ann.value, ann)
                view?.addAnnotation?.(ann)?.catch?.(() => {})
            }
        }
    },
    addAnnotation: ann => {
        if (!ann?.value) return
        annotationMap.set(ann.value, ann)
        view?.addAnnotation?.(ann)?.catch?.(() => {})
        view?.deselect?.()
        emit({ type: 'selection-changed', active: false })
    },
    deleteAnnotation: cfi => {
        if (!cfi) return
        const old = annotationMap.get(cfi) || { value: cfi }
        annotationMap.delete(cfi)
        view?.deleteAnnotation?.(old)?.catch?.(() => {})
    },
    clearSelection: () => {
        view?.deselect?.()
        emit({ type: 'selection-changed', active: false })
    },
    ttsStart: () => {
        ttsActive = true
        ttsPendingAdvance = false
        emitTtsStep('start')
    },
    ttsNext: () => {
        if (!ttsActive) return
        emitTtsStep('next')
    },
    ttsPrev: () => {
        if (!ttsActive) return
        emitTtsStep('prev')
    },
    ttsStop: () => {
        ttsActive = false
        ttsPendingAdvance = false
        clearTtsOverlay()
    },
    search: async query => {
        const q = (query ?? '').trim()
        const token = ++searchToken
        if (!view || !q) {
            view?.clearSearch?.()
            emit({ type: 'search-results', query: q, results: [], done: true })
            return
        }
        const collected = []
        const MAX_RESULTS = 120
        try {
            for await (const result of view.search({ query: q })) {
                if (token !== searchToken) return
                if (result === 'done') break
                if (result?.subitems?.length) {
                    const label = result.label ?? ''
                    for (const sub of result.subitems) {
                        if (!sub?.cfi) continue
                        collected.push({
                            cfi: sub.cfi,
                            label,
                            pre: sub.excerpt?.pre ?? '',
                            match: sub.excerpt?.match ?? q,
                            post: sub.excerpt?.post ?? '',
                        })
                        if (collected.length >= MAX_RESULTS) break
                    }
                    if (collected.length >= MAX_RESULTS) break
                } else if (result?.cfi) {
                    collected.push({
                        cfi: result.cfi,
                        label: '',
                        pre: result.excerpt?.pre ?? '',
                        match: result.excerpt?.match ?? q,
                        post: result.excerpt?.post ?? '',
                    })
                    if (collected.length >= MAX_RESULTS) break
                }
            }
            if (token !== searchToken) return
            emit({ type: 'search-results', query: q, results: collected, done: true })
            if (collected.length === 0) emit({ type: 'search-none' })
        } catch (e) {
            if (token !== searchToken) return
            emit({ type: 'search-results', query: q, results: collected, done: true })
            if (collected.length === 0) emit({ type: 'search-none' })
        }
    },
    clearSearch: () => {
        searchToken++
        view?.clearSearch?.()
    },
}
emit({ type: 'shell-ready' })
