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

const css = () => `
    html { color-scheme: ${dark ? 'dark' : 'light'}; font-size: ${fontSize}px; }
    ${dark ? 'html, body { background: #121212 !important; color: #d8d8d8 !important; } a:link { color: #8ab4f8 !important; }' : ''}
    p, li, blockquote, dd { line-height: 1.6; text-align: justify; }
    pre { white-space: pre-wrap !important; }
`

const applyStyle = () => {
    document.body.classList.toggle('dark', dark)
    try { view?.renderer?.setStyles?.(css()) } catch (e) { /* fixed-layout has no setStyles */ }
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

async function open(name, cfi) {
    try {
        const res = await fetch('/book/current')
        if (!res.ok) throw new Error('book fetch ' + res.status)
        const blob = await res.blob()
        const file = new File([blob], name || 'book.epub')
        view = document.createElement('foliate-view')
        document.body.append(view)
        view.addEventListener('relocate', e => {
            const d = e.detail ?? {}
            emit({
                type: 'relocate',
                cfi: d.cfi ?? '',
                fraction: d.fraction ?? 0,
                tocLabel: d.tocItem?.label ?? '',
            })
        })
        view.addEventListener('load', e => {
            const doc = e.detail?.doc
            if (!doc) return
            doc.addEventListener('click', ev => {
                const w = doc.documentElement?.clientWidth || window.innerWidth
                const x = ev.clientX / Math.max(w, 1)
                if (x < 0.3) view.prev()
                else if (x > 0.7) view.next()
                else emit({ type: 'tap-center' })
            })
        })
        await view.open(file)
        applyStyle()
        emit({
            type: 'ready',
            title: titleOf(view.book),
            toc: flattenToc(view.book?.toc, 0, []),
        })
        await view.init(cfi ? { lastLocation: cfi } : { showTextStart: true })
    } catch (e) {
        emit({ type: 'error', message: String(e?.message ?? e) })
    }
}

window.MareaEpub = {
    open: (name, cfi, size, isDark) => {
        fontSize = size || 18
        dark = !!isDark
        open(name, cfi)
    },
    next: () => view?.next(),
    prev: () => view?.prev(),
    goToHref: href => { view?.goTo(href)?.catch?.(() => {}) },
    goToFraction: f => { view?.goToFraction(f)?.catch?.(() => {}) },
    setFontSize: size => { fontSize = size; applyStyle() },
    setDark: isDark => { dark = !!isDark; applyStyle() },
}
emit({ type: 'shell-ready' })
