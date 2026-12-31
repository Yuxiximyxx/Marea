// Marea epub shell: bridge around foliate-js <foliate-view>.
// Android side exposes window.AndroidEpub.onEvent(jsonString).
// Book bytes are fetched same-origin from /book/current (WebViewAssetLoader
// path handler mapping the content:// Uri); custom local fonts are served
// same-origin from /fonts/<file>; nothing leaves the device.
import './view.js'
import { Overlayer } from './overlayer.js'

const emit = obj => {
    try { window.AndroidEpub?.onEvent(JSON.stringify(obj)) } catch (e) { /* bridge gone */ }
}

const TTS_KEY = 'marea-tts-active'

const FONT_STACKS = {
    system: 'system-ui, -apple-system, "Noto Sans CJK SC", "Roboto", sans-serif',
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
let lastSectionFraction = 0
let currentSectionIndex = 0
let sawLoad = false
let sawRelocate = false
let searchToken = 0
let ttsActive = false
let ttsPendingAdvance = false
let dragSuppressedUntil = 0

// Saved annotations keyed by CFI: { value, color, style, note, text, chapter }
const annotationMap = new Map()

let readerStyle = {
    background: '#ffffff',
    foreground: '#3e3d3b',
    accent: '#834e00',
    lineHeight: 1.6,
    paragraphSpacing: 0.4,
    imageSpacing: 12,
    marginV: 32,
    marginH: 6,
    fontFamily: 'system',
    customFontUrl: '',
    customFontName: '',
    fontWeight: 400,
    textAlign: 'justify',
    pageAnim: 'slide', // 'simulation' | 'cover' | 'slide' | 'scroll' | 'fade' | 'none'
    columns: 'auto',   // 'auto' | 'single' | 'double'
    insetTop: 0,
    insetBottom: 0,
    insetLeft: 0,
    insetRight: 0,
}

const resolvedAccent = () => readerStyle.accent || (dark ? '#8ab4f8' : '#834e00')

const resolveAbsUrl = rel => {
    if (!rel) return ''
    try { return new URL(rel, window.location.href).href } catch { return rel }
}

const css = () => {
    const familyKey = readerStyle.fontFamily || 'system'
    let fontFaceCss = ''
    let fontStack = ''
    if (familyKey === 'custom' && readerStyle.customFontUrl) {
        const absUrl = resolveAbsUrl(readerStyle.customFontUrl)
        const safeUrl = absUrl.replace(/["\\]/g, '\\$&')
        fontFaceCss = `
            @font-face {
                font-family: "MareaCustomFont";
                src: url("${safeUrl}");
                font-weight: 100 900;
                font-style: normal;
                font-display: swap;
            }
        `
        fontStack = '"MareaCustomFont", system-ui, -apple-system, sans-serif'
    } else {
        fontStack = FONT_STACKS[familyKey] ?? FONT_STACKS.system
    }

    const fontFamilyCss = fontStack
        ? `html, body, p, div, span, li, blockquote, dd, dt, td, th, h1, h2, h3, h4, h5, h6 { font-family: ${fontStack} !important; }`
        : ''
    const weight = Number(readerStyle.fontWeight) || 400
    const fontWeightCss = weight !== 400
        ? `body, p, li, blockquote, dd { font-weight: ${weight} !important; }`
        : ''
    const align = readerStyle.textAlign === 'left' ? 'left' : 'justify'
    const paraGap = Number.isFinite(Number(readerStyle.paragraphSpacing))
        ? Number(readerStyle.paragraphSpacing)
        : 0.4
    const imgGap = Math.max(0, Math.min(48, Math.round(Number(readerStyle.imageSpacing ?? 12))))

    return `
        ${fontFaceCss}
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
        /* 插入图片与上下文间距（仅作用于独立插图/块级图，避免误伤行内小图标） */
        .marea-img-wrap {
            margin-top: 0 !important;
            margin-bottom: 0 !important;
            padding-top: 0 !important;
            padding-bottom: 0 !important;
            text-indent: 0 !important;
            text-align: center !important;
        }
        figure {
            margin-top: ${imgGap}px !important;
            margin-bottom: ${imgGap}px !important;
            text-align: center !important;
        }
        img.marea-block-img, svg.marea-block-img {
            display: block !important;
            margin-top: ${imgGap}px !important;
            margin-bottom: ${imgGap}px !important;
            margin-left: auto !important;
            margin-right: auto !important;
        }
        figure img.marea-block-img, figure svg.marea-block-img {
            margin-top: 0 !important;
            margin-bottom: 0 !important;
        }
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

const hasMeaningfulSiblingText = el => {
    const parent = el.parentElement
    if (!parent) return false
    for (const node of parent.childNodes) {
        if (node === el) continue
        if (node.nodeType === Node.TEXT_NODE && node.nodeValue?.trim()) return true
        if (node.nodeType === Node.ELEMENT_NODE && node.tagName !== 'BR' && node.textContent?.trim()) {
            return true
        }
    }
    return false
}

const markBlockImages = doc => {
    if (!doc?.body) return
    const classify = el => {
        if (!el || !el.isConnected) return
        if (el.closest('svg') && el.tagName.toLowerCase() !== 'svg') return
        const parent = el.parentElement
        const solo = !hasMeaningfulSiblingText(el)
        const cs = doc.defaultView?.getComputedStyle?.(el)
        const rect = el.getBoundingClientRect?.()
        const nw = el.naturalWidth || rect?.width || 0
        const nh = el.naturalHeight || rect?.height || 0
        const isBlockLike = solo || cs?.display === 'block' || (nw >= 48 && nh >= 48)
        if (isBlockLike) {
            el.classList.add('marea-block-img')
            if (solo && parent && /^(P|DIV|SPAN|A)$/.test(parent.tagName)) {
                parent.classList.add('marea-img-wrap')
            }
        }
    }
    for (const el of doc.body.querySelectorAll('img, svg')) {
        classify(el)
        if (el.tagName.toLowerCase() === 'img' && !el.complete) {
            el.addEventListener('load', () => {
                classify(el)
                view?.renderer?.render?.()
            }, { once: true })
        }
    }
}

const isCustomTurnMode = () =>
    readerStyle.pageAnim === 'simulation' || readerStyle.pageAnim === 'cover'

const applyLayoutAttributes = () => {
    const r = view?.renderer
    if (!r?.setAttribute) return
    // Always include CSS unit 'px' on margin (unitless breaks grid-template-rows minmax).
    const mv = Math.max(8, Math.min(80, Math.round(Number(readerStyle.marginV) || 32)))
    const mh = Math.max(2, Math.min(18, Number(readerStyle.marginH) || 6))
    const imgGap = Math.max(0, Math.min(48, Math.round(Number(readerStyle.imageSpacing ?? 12))))
    const inTop = Math.max(0, Math.round(Number(readerStyle.insetTop) || 0))
    const inBottom = Math.max(0, Math.round(Number(readerStyle.insetBottom) || 0))
    const inLeft = Math.max(0, Math.round(Number(readerStyle.insetLeft) || 0))
    const inRight = Math.max(0, Math.round(Number(readerStyle.insetRight) || 0))

    r.setAttribute('margin', `${mv}px`)
    r.setAttribute('gap', `${mh}%`)
    r.setAttribute('image-spacing', `${imgGap}`)
    r.setAttribute('inset-top', `${inTop}px`)
    r.setAttribute('inset-bottom', `${inBottom}px`)
    r.setAttribute('inset-left', `${inLeft}px`)
    r.setAttribute('inset-right', `${inRight}px`)

    const anim = readerStyle.pageAnim || 'slide'
    if (anim === 'scroll') {
        r.setAttribute('flow', 'scrolled')
        r.removeAttribute('animated')
        r.removeAttribute('custom-turn')
    } else {
        r.setAttribute('flow', 'paginated')
        if (anim === 'slide') r.setAttribute('animated', '')
        else r.removeAttribute('animated')
        if (anim === 'simulation' || anim === 'cover') r.setAttribute('custom-turn', anim)
        else r.removeAttribute('custom-turn')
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
    // 自定义字体加载完成后重算分栏，防止字宽变化导致截断
    try {
        const doc = view?.renderer?.getContents?.()?.[0]?.doc
        doc?.fonts?.ready?.then?.(() => view?.renderer?.render?.())
    } catch (e) { /* ignore */ }
}

const triggerFadeTurn = () => {
    if (readerStyle.pageAnim !== 'fade' || !view) return
    view.classList.add('fade-turning')
    requestAnimationFrame(() => {
        requestAnimationFrame(() => view?.classList?.remove('fade-turning'))
    })
}

// =========================================================================
// 覆盖 (Cover) 与 仿真卷页 (Simulation) 翻页动画引擎（支持点击与手势跟手）
// =========================================================================

const ptStage = document.getElementById('pt-stage')
const ptUnder = document.getElementById('pt-under')
const ptUnderFrame = document.getElementById('pt-under-frame')
const ptFront = document.getElementById('pt-front')
const ptFrontFrame = document.getElementById('pt-front-frame')
const ptBack = document.getElementById('pt-back')
const ptBackInner = document.getElementById('pt-back-inner')
const ptBackFrame = document.getElementById('pt-back-frame')
const ptBackTint = document.getElementById('pt-back-tint')
const ptCanvas = document.getElementById('pt-canvas')

let ptAnimRaf = 0
let ptBusy = false
let ptDrag = null

const parseHexRgb = hex => {
    const m = String(hex || '').trim().match(/^#([0-9a-f]{3}|[0-9a-f]{6})$/i)
    if (!m) return dark ? [18, 18, 22] : [245, 245, 245]
    let s = m[1]
    if (s.length === 3) s = s[0] + s[0] + s[1] + s[1] + s[2] + s[2]
    const n = parseInt(s, 16)
    return [(n >> 16) & 255, (n >> 8) & 255, n & 255]
}

const paperBackColor = () => {
    const [r, g, b] = parseHexRgb(readerStyle.background)
    if (dark) {
        // 纯黑 OLED 下微微提亮纸背，确保仿真卷页背面的纸张立体折痕清晰可见
        const nr = Math.min(255, Math.round(r * 0.72 + 44))
        const ng = Math.min(255, Math.round(g * 0.72 + 44))
        const nb = Math.min(255, Math.round(b * 0.72 + 52))
        return `rgb(${nr}, ${ng}, ${nb})`
    }
    const nr = Math.max(0, Math.round(r * 0.93))
    const ng = Math.max(0, Math.round(g * 0.92))
    const nb = Math.max(0, Math.round(b * 0.89))
    return `rgb(${nr}, ${ng}, ${nb})`
}

const ensureCanvasSize = () => {
    const w = Math.max(1, window.innerWidth)
    const h = Math.max(1, window.innerHeight)
    const dpr = Math.min(window.devicePixelRatio || 1, 2)
    const pw = Math.round(w * dpr)
    const ph = Math.round(h * dpr)
    if (ptCanvas.width !== pw || ptCanvas.height !== ph) {
        ptCanvas.width = pw
        ptCanvas.height = ph
    }
    const ctx = ptCanvas.getContext('2d')
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0)
    ctx.clearRect(0, 0, w, h)
    return { ctx, w, h }
}

const copyDocIntoSnapshot = (info, layerEl, frameEl, mirrorGhost = false) => {
    if (!info?.doc || !info.containerRect || !info.iframeRect) return false
    const { doc, containerRect, iframeRect } = info
    layerEl.style.background = mirrorGhost ? paperBackColor() : readerStyle.background
    const clip = frameEl.parentElement
    clip.style.left = `${containerRect.left}px`
    clip.style.top = `${containerRect.top}px`
    clip.style.width = `${containerRect.width}px`
    clip.style.height = `${containerRect.height}px`

    frameEl.style.left = `${iframeRect.left - containerRect.left}px`
    frameEl.style.top = `${iframeRect.top - containerRect.top}px`
    frameEl.style.width = `${iframeRect.width}px`
    frameEl.style.height = `${iframeRect.height}px`
    frameEl.style.opacity = mirrorGhost ? (dark ? '0.16' : '0.15') : '1'

    const dst = frameEl.contentDocument
    if (!dst) return false
    try {
        dst.documentElement.className = doc.documentElement.className
        dst.documentElement.style.cssText = doc.documentElement.style.cssText
        dst.head.innerHTML = doc.head.innerHTML
        dst.body.className = doc.body.className
        dst.body.style.cssText = doc.body.style.cssText
        dst.body.innerHTML = doc.body.innerHTML
        return true
    } catch (e) {
        return false
    }
}

const hidePageTurnStage = () => {
    if (ptAnimRaf) {
        cancelAnimationFrame(ptAnimRaf)
        ptAnimRaf = 0
    }
    ptStage.style.display = 'none'
    ptUnder.style.display = 'none'
    ptBack.style.display = 'none'
    ptFront.style.transform = ''
    ptFront.style.clipPath = ''
    ptBack.style.clipPath = ''
    ptBackInner.style.transform = ''
    ptBusy = false
}

// Sutherland-Hodgman 半平面裁剪：保留 n·(P - M) <= 0 (keepNeg=true) 或 >= 0 (keepNeg=false)
const clipPolyHalfPlane = (poly, mx, my, nx, ny, keepNeg) => {
    if (!poly.length) return []
    const sign = keepNeg ? -1 : 1
    const dist = p => ((p[0] - mx) * nx + (p[1] - my) * ny) * sign
    const out = []
    for (let i = 0; i < poly.length; i++) {
        const cur = poly[i]
        const prev = poly[(i + poly.length - 1) % poly.length]
        const dc = dist(cur)
        const dp = dist(prev)
        const inC = dc >= -1e-5
        const inP = dp >= -1e-5
        if (inC !== inP) {
            const denom = dp - dc
            if (Math.abs(denom) > 1e-7) {
                const t = dp / denom
                out.push([prev[0] + t * (cur[0] - prev[0]), prev[1] + t * (cur[1] - prev[1])])
            }
        }
        if (inC) out.push(cur)
    }
    return out
}

const toCssPolygon = poly => {
    if (!poly || poly.length < 3) return 'polygon(0 0, 0 0, 0 0)'
    return `polygon(${poly.map(([x, y]) => `${x.toFixed(1)}px ${y.toFixed(1)}px`).join(', ')})`
}

const traceCanvasPoly = (ctx, poly) => {
    if (!poly || poly.length < 3) return false
    ctx.beginPath()
    ctx.moveTo(poly[0][0], poly[0][1])
    for (let i = 1; i < poly.length; i++) ctx.lineTo(poly[i][0], poly[i][1])
    ctx.closePath()
    return true
}

const renderCoverFrame = offsetX => {
    const { ctx, w, h } = ensureCanvasSize()
    const x = Math.max(-w, Math.min(0, offsetX))
    ptFront.style.clipPath = ''
    ptFront.style.transform = `translate3d(${x.toFixed(1)}px, 0, 0)`
    ptBack.style.display = 'none'

    // 覆盖翻页右侧投影（贴合页边自然柔和过渡）
    const edgeX = w + x
    if (edgeX > 1 && edgeX < w - 1) {
        const shadowW = Math.min(34, Math.max(16, w * 0.08))
        const alphaScale = Math.min(1, edgeX / (w * 0.15)) * Math.min(1, (w - edgeX) / (w * 0.08) + 0.35)
        const grad = ctx.createLinearGradient(edgeX, 0, edgeX + shadowW, 0)
        if (dark) {
            grad.addColorStop(0, `rgba(0, 0, 0, ${(0.58 * alphaScale).toFixed(3)})`)
            grad.addColorStop(0.4, `rgba(0, 0, 0, ${(0.24 * alphaScale).toFixed(3)})`)
            grad.addColorStop(1, 'rgba(0, 0, 0, 0)')
        } else {
            grad.addColorStop(0, `rgba(0, 0, 0, ${(0.28 * alphaScale).toFixed(3)})`)
            grad.addColorStop(0.42, `rgba(0, 0, 0, ${(0.10 * alphaScale).toFixed(3)})`)
            grad.addColorStop(1, 'rgba(0, 0, 0, 0)')
        }
        ctx.fillStyle = grad
        ctx.fillRect(edgeX, 0, shadowW, h)

        // 页边细高光/装订线
        ctx.fillStyle = dark ? 'rgba(255,255,255,0.10)' : 'rgba(0,0,0,0.08)'
        ctx.fillRect(edgeX - 1, 0, 1, h)
    }
}

/**
 * 仿真卷页单帧渲染：
 * A = (ax, ay) 为拖动/翻页角点，F = (W, cornerY) 为被掀起的原纸角。
 * 折痕线为 AF 的垂直平分线，平面几何精确裁出：
 *   - frontPoly：仍平铺在左侧的前页；
 *   - peeledPoly：右侧已露出的下一页；
 *   - backPoly：沿折痕线镜像翻折过来的纸张背面（带微弱透字与 3D 圆柱光照）。
 */
const renderSimulationFrame = (ax, ay, cornerY) => {
    const { ctx, w, h } = ensureCanvasSize()
    const fx = w
    const fy = cornerY

    let dx = fx - ax
    let dy = fy - ay
    if (dx < 2) dx = 2
    // 限制折痕倾角，避免竖直拖拽过度导致折痕穿出左边缘失真
    const maxDy = Math.max(dx * 0.52, w * 0.24)
    if (Math.abs(dy) > maxDy) dy = Math.sign(dy) * maxDy

    const len = Math.hypot(dx, dy)
    if (len < 3) {
        ptFront.style.clipPath = ''
        ptFront.style.transform = ''
        ptBack.style.display = 'none'
        return
    }
    // 单位法向量 n 从平面侧指向被掀起角 F
    const nx = dx / len
    const ny = dy / len
    // 折痕线上中点 M = (A + F) / 2
    const mx = (ax + fx) * 0.5
    const my = (ay + fy) * 0.5

    const rect = [[0, 0], [w, 0], [w, h], [0, h]]
    const frontPoly = clipPolyHalfPlane(rect, mx, my, nx, ny, true)
    const peeledPoly = clipPolyHalfPlane(rect, mx, my, nx, ny, false)

    // 1. 裁剪前页
    ptFront.style.transform = ''
    ptFront.style.clipPath = toCssPolygon(frontPoly)

    if (peeledPoly.length < 3) {
        ptBack.style.display = 'none'
        return
    }

    // 2. 将被掀起区域沿折痕线反射得到翻折纸背多边形 backPoly
    const reflect = ([x, y]) => {
        const d = (x - mx) * nx + (y - my) * ny
        return [x - 2 * d * nx, y - 2 * d * ny]
    }
    const backPoly = peeledPoly.map(reflect)

    // 计算翻折面最大深度（垂直折痕线方向）
    let maxFlapDepth = 0
    for (const [x, y] of peeledPoly) {
        const d = (x - mx) * nx + (y - my) * ny
        if (d > maxFlapDepth) maxFlapDepth = d
    }

    // 3. 镜像背面层（微弱透出纸背文字，增强真实纸质感）
    ptBack.style.display = 'block'
    ptBack.style.clipPath = toCssPolygon(backPoly)
    const c0 = nx * mx + ny * my
    const ma = 1 - 2 * nx * nx
    const mb = -2 * nx * ny
    const mc = -2 * nx * ny
    const md = 1 - 2 * ny * ny
    const mtx = 2 * c0 * nx
    const mty = 2 * c0 * ny
    ptBackInner.style.transform =
        `matrix(${ma.toFixed(5)}, ${mb.toFixed(5)}, ${mc.toFixed(5)}, ${md.toFixed(5)}, ${mtx.toFixed(2)}, ${mty.toFixed(2)})`
    ptBackTint.style.background = dark
        ? 'rgba(34, 34, 42, 0.56)'
        : 'rgba(255, 252, 245, 0.36)'

    // 4. Canvas 绘制三层真实光影：
    // (a) 投射到下一页的柔和阴影（沿 +n 方向衰减）
    const castW = Math.max(20, Math.min(64, maxFlapDepth * 0.45 + 16))
    ctx.save()
    if (traceCanvasPoly(ctx, peeledPoly)) {
        ctx.clip()
        const gCast = ctx.createLinearGradient(mx, my, mx + nx * castW, my + ny * castW)
        if (dark) {
            gCast.addColorStop(0, 'rgba(0, 0, 0, 0.62)')
            gCast.addColorStop(0.38, 'rgba(0, 0, 0, 0.28)')
            gCast.addColorStop(1, 'rgba(0, 0, 0, 0)')
        } else {
            gCast.addColorStop(0, 'rgba(0, 0, 0, 0.34)')
            gCast.addColorStop(0.38, 'rgba(0, 0, 0, 0.14)')
            gCast.addColorStop(1, 'rgba(0, 0, 0, 0)')
        }
        ctx.fillStyle = gCast
        ctx.fillRect(0, 0, w, h)
    }
    ctx.restore()

    // (b) 前页折痕内侧的微阴影（沿 -n 方向 14px）
    ctx.save()
    if (traceCanvasPoly(ctx, frontPoly)) {
        ctx.clip()
        const creaseW = Math.min(18, Math.max(8, maxFlapDepth * 0.12))
        const gCrease = ctx.createLinearGradient(mx, my, mx - nx * creaseW, my - ny * creaseW)
        gCrease.addColorStop(0, dark ? 'rgba(0, 0, 0, 0.30)' : 'rgba(0, 0, 0, 0.12)')
        gCrease.addColorStop(1, 'rgba(0, 0, 0, 0)')
        ctx.fillStyle = gCrease
        ctx.fillRect(0, 0, w, h)
    }
    ctx.restore()

    // (c) 卷起纸背本身向左侧前页投出的浮空阴影
    ctx.save()
    if (traceCanvasPoly(ctx, frontPoly)) {
        ctx.clip()
        ctx.shadowColor = dark ? 'rgba(0, 0, 0, 0.60)' : 'rgba(0, 0, 0, 0.24)'
        ctx.shadowBlur = Math.min(24, Math.max(10, maxFlapDepth * 0.16))
        ctx.shadowOffsetX = -nx * 6
        ctx.shadowOffsetY = -ny * 6
        if (traceCanvasPoly(ctx, backPoly)) {
            ctx.fillStyle = 'rgba(0, 0, 0, 0.01)'
            ctx.fill()
        }
    }
    ctx.restore()

    // (d) 翻折纸背的 3D 圆柱高光与曲率明暗（沿 -n 方向跨过卷起纸面）
    ctx.save()
    if (traceCanvasPoly(ctx, backPoly)) {
        ctx.clip()
        const cylW = Math.max(24, Math.min(w * 0.85, maxFlapDepth))
        const gBack = ctx.createLinearGradient(mx, my, mx - nx * cylW, my - ny * cylW)
        if (dark) {
            gBack.addColorStop(0.0, 'rgba(0, 0, 0, 0.34)')
            gBack.addColorStop(0.14, 'rgba(255, 255, 255, 0.15)')
            gBack.addColorStop(0.45, 'rgba(255, 255, 255, 0.03)')
            gBack.addColorStop(0.85, 'rgba(0, 0, 0, 0.22)')
            gBack.addColorStop(1.0, 'rgba(0, 0, 0, 0.42)')
        } else {
            gBack.addColorStop(0.0, 'rgba(0, 0, 0, 0.16)')
            gBack.addColorStop(0.14, 'rgba(255, 255, 255, 0.56)')
            gBack.addColorStop(0.42, 'rgba(255, 255, 255, 0.12)')
            gBack.addColorStop(0.84, 'rgba(0, 0, 0, 0.09)')
            gBack.addColorStop(1.0, 'rgba(0, 0, 0, 0.22)')
        }
        ctx.fillStyle = gBack
        ctx.fillRect(0, 0, w, h)

        // 纸张边缘细轮廓线
        ctx.strokeStyle = dark ? 'rgba(255, 255, 255, 0.16)' : 'rgba(0, 0, 0, 0.12)'
        ctx.lineWidth = 1
        ctx.stroke()
    }
    ctx.restore()
}

const simCoordsForProgress = (t, touchY) => {
    const w = Math.max(1, window.innerWidth)
    const h = Math.max(1, window.innerHeight)
    const cornerY = (typeof touchY === 'number' && touchY < h * 0.42) ? 0 : h
    // 让 A(t) 沿自然拇指弧线从右缘扫向左侧超出屏外，折痕平稳滑过整页
    const ax = w * (1 - 2.02 * t)
    const arc = Math.sin(Math.PI * Math.min(1, Math.max(0, t)))
    const ay = cornerY === h
        ? h * (0.82 - 0.18 * arc)
        : h * (0.18 + 0.18 * arc)
    return { ax, ay, cornerY }
}

const runRafTween = (from, to, durationMs, onFrame) => new Promise(resolve => {
    if (ptAnimRaf) cancelAnimationFrame(ptAnimRaf)
    const easeOutCubic = x => 1 - Math.pow(1 - x, 3)
    const start = performance.now()
    const tick = now => {
        const raw = Math.min(1, Math.max(0, (now - start) / Math.max(1, durationMs)))
        const v = from + (to - from) * easeOutCubic(raw)
        onFrame(v)
        if (raw < 1) {
            ptAnimRaf = requestAnimationFrame(tick)
        } else {
            ptAnimRaf = 0
            resolve()
        }
    }
    ptAnimRaf = requestAnimationFrame(tick)
})

const nextFrame = () => new Promise(r => requestAnimationFrame(() => requestAnimationFrame(r)))

async function animatedTurn(dir, touchY = null) {
    if (!view) return
    const mode = readerStyle.pageAnim || 'slide'
    if (mode === 'scroll') return
    if (mode === 'fade') {
        triggerFadeTurn()
        return dir > 0 ? view.next() : view.prev()
    }
    if (mode !== 'simulation' && mode !== 'cover') {
        return dir > 0 ? view.next() : view.prev()
    }

    if (ptBusy) hidePageTurnStage()
    const info = view.renderer?.getSnapshotInfo?.()
    if (!info || info.scrolled) {
        return dir > 0 ? view.next() : view.prev()
    }
    if (dir > 0 && info.atEnd) return
    if (dir < 0 && info.atStart) return

    ptBusy = true
    const w = Math.max(1, window.innerWidth)
    const duration = mode === 'simulation' ? 360 : 280

    try {
        if (dir > 0) {
            // 下一页：当前页留在上层 ptFront，底层 <foliate-view> 瞬间切到下一页
            const ok = copyDocIntoSnapshot(info, ptFront, ptFrontFrame, false)
            if (mode === 'simulation') copyDocIntoSnapshot(info, ptBack, ptBackFrame, true)
            if (!ok) {
                hidePageTurnStage()
                return view.next()
            }
            ptUnder.style.display = 'none'
            ptStage.style.display = 'block'
            if (mode === 'cover') renderCoverFrame(0)
            else {
                const { ax, ay, cornerY } = simCoordsForProgress(0.02, touchY)
                renderSimulationFrame(ax, ay, cornerY)
            }
            await view.next()
            await runRafTween(0.02, 1, duration, t => {
                if (mode === 'cover') {
                    renderCoverFrame(-w * t)
                } else {
                    const { ax, ay, cornerY } = simCoordsForProgress(t, touchY)
                    renderSimulationFrame(ax, ay, cornerY)
                }
            })
        } else {
            // 上一页：当前页放到 ptUnder 垫底，底层切到上一页后截入 ptFront 从左展开覆盖/铺平
            const okUnder = copyDocIntoSnapshot(info, ptUnder, ptUnderFrame, false)
            if (!okUnder) {
                hidePageTurnStage()
                return view.prev()
            }
            ptUnder.style.display = 'block'
            ptFront.style.transform = `translate3d(${-w}px, 0, 0)`
            ptBack.style.display = 'none'
            ptStage.style.display = 'block'

            await view.prev()
            await nextFrame()
            const prevInfo = view.renderer?.getSnapshotInfo?.()
            if (!prevInfo || !copyDocIntoSnapshot(prevInfo, ptFront, ptFrontFrame, false)) {
                hidePageTurnStage()
                return
            }
            if (mode === 'simulation') copyDocIntoSnapshot(prevInfo, ptBack, ptBackFrame, true)

            await runRafTween(0.98, 0, duration, t => {
                if (mode === 'cover') {
                    renderCoverFrame(-w * t)
                } else {
                    const { ax, ay, cornerY } = simCoordsForProgress(t, touchY)
                    renderSimulationFrame(ax, ay, cornerY)
                }
            })
        }
    } finally {
        hidePageTurnStage()
    }
}

// 交互式跟手滑动（覆盖 / 仿真模式）
const setupCustomTurnTouch = targetDoc => {
    if (!targetDoc) return
    const toViewportXY = (touch, doc) => {
        if (doc && doc !== document) {
            const fr = doc.defaultView?.frameElement?.getBoundingClientRect?.()
            return {
                x: (fr?.left ?? 0) + touch.clientX,
                y: (fr?.top ?? 0) + touch.clientY,
            }
        }
        return { x: touch.clientX, y: touch.clientY }
    }

    const onStart = ev => {
        if (!isCustomTurnMode() || ev.touches.length !== 1) return
        const sel = targetDoc.defaultView?.getSelection?.()
        if (sel && !sel.isCollapsed && sel.toString().trim().length > 0) return
        const pt = toViewportXY(ev.touches[0], targetDoc)
        ptDrag = {
            startX: pt.x,
            startY: pt.y,
            lastX: pt.x,
            lastY: pt.y,
            lastT: ev.timeStamp,
            vx: 0,
            active: false,
            preparing: false,
            dir: 0,
            mode: readerStyle.pageAnim,
            cornerY: pt.y < window.innerHeight * 0.42 ? 0 : window.innerHeight,
            progress: 0,
            ready: false,
        }
    }

    const onMove = ev => {
        if (!ptDrag || !isCustomTurnMode()) return
        if (ev.touches.length !== 1) {
            if (ptDrag.active) finishDrag(true)
            ptDrag = null
            return
        }
        const pt = toViewportXY(ev.touches[0], targetDoc)
        const dx = pt.x - ptDrag.startX
        const dy = pt.y - ptDrag.startY
        const dt = Math.max(1, ev.timeStamp - ptDrag.lastT)
        ptDrag.vx = (pt.x - ptDrag.lastX) / dt
        ptDrag.lastX = pt.x
        ptDrag.lastY = pt.y
        ptDrag.lastT = ev.timeStamp

        if (!ptDrag.active) {
            if (Math.abs(dx) < 12) return
            if (Math.abs(dy) > Math.abs(dx) * 0.9) {
                ptDrag = null
                return
            }
            const dir = dx < 0 ? 1 : -1
            const info = view?.renderer?.getSnapshotInfo?.()
            if (!info || info.scrolled || (dir > 0 && info.atEnd) || (dir < 0 && info.atStart)) {
                ptDrag = null
                return
            }
            ptDrag.active = true
            ptDrag.dir = dir
            ptDrag.preparing = true
            ev.preventDefault()

            const dragRef = ptDrag
            const w = Math.max(1, window.innerWidth)
            if (ptBusy) hidePageTurnStage()
            ptBusy = true

            if (dir > 0) {
                copyDocIntoSnapshot(info, ptFront, ptFrontFrame, false)
                if (dragRef.mode === 'simulation') copyDocIntoSnapshot(info, ptBack, ptBackFrame, true)
                ptUnder.style.display = 'none'
                ptStage.style.display = 'block'
                view.next().then(() => {
                    dragRef.preparing = false
                    dragRef.ready = true
                    if (ptDrag === dragRef) updateDragFrame(dragRef)
                })
            } else {
                copyDocIntoSnapshot(info, ptUnder, ptUnderFrame, false)
                ptUnder.style.display = 'block'
                ptFront.style.transform = `translate3d(${-w}px, 0, 0)`
                ptBack.style.display = 'none'
                ptStage.style.display = 'block'
                view.prev().then(() => nextFrame()).then(() => {
                    const prevInfo = view?.renderer?.getSnapshotInfo?.()
                    if (prevInfo) {
                        copyDocIntoSnapshot(prevInfo, ptFront, ptFrontFrame, false)
                        if (dragRef.mode === 'simulation') copyDocIntoSnapshot(prevInfo, ptBack, ptBackFrame, true)
                    }
                    dragRef.preparing = false
                    dragRef.ready = true
                    if (ptDrag === dragRef) updateDragFrame(dragRef)
                })
            }
            updateDragFrame(dragRef)
            return
        }

        ev.preventDefault()
        updateDragFrame(ptDrag)
    }

    const updateDragFrame = drag => {
        const w = Math.max(1, window.innerWidth)
        const h = Math.max(1, window.innerHeight)
        if (drag.dir > 0) {
            const p = Math.max(0, Math.min(1, (drag.startX - drag.lastX) / w))
            drag.progress = p
            if (drag.mode === 'cover') {
                renderCoverFrame(-w * p)
            } else {
                const ax = Math.min(w - 4, drag.lastX - (w - drag.startX) * 0.25)
                const ay = Math.max(24, Math.min(h - 24, drag.lastY))
                renderSimulationFrame(ax, ay, drag.cornerY)
            }
        } else {
            const p = Math.max(0, Math.min(1, (drag.lastX - drag.startX) / w))
            drag.progress = p
            const t = 1 - p
            if (drag.mode === 'cover') {
                renderCoverFrame(-w * t)
            } else {
                const ax = Math.min(w - 4, drag.lastX - w * 0.12)
                const ay = Math.max(24, Math.min(h - 24, drag.lastY))
                renderSimulationFrame(ax, ay, drag.cornerY)
            }
        }
    }

    const finishDrag = async (cancelled = false) => {
        const drag = ptDrag
        ptDrag = null
        if (!drag || !drag.active) return
        dragSuppressedUntil = Date.now() + 180

        const w = Math.max(1, window.innerWidth)
        const fastSwipe = drag.dir > 0 ? drag.vx < -0.35 : drag.vx > 0.35
        const commit = !cancelled && (drag.progress > 0.22 || fastSwipe)
        const fromT = drag.dir > 0 ? drag.progress : (1 - drag.progress)
        const toT = drag.dir > 0 ? (commit ? 1 : 0) : (commit ? 0 : 1)
        const dur = Math.max(120, Math.round(Math.abs(toT - fromT) * (drag.mode === 'simulation' ? 340 : 260)))

        await runRafTween(fromT, toT, dur, t => {
            if (drag.mode === 'cover') {
                renderCoverFrame(-w * t)
            } else {
                const { ax, ay, cornerY } = simCoordsForProgress(t, drag.lastY)
                renderSimulationFrame(ax, ay, cornerY)
            }
        })
        if (!commit) {
            // 用户滑回取消翻页：恢复回原页
            if (drag.dir > 0) await view.prev()
            else await view.next()
        }
        hidePageTurnStage()
    }

    const onEnd = () => { if (ptDrag?.active) finishDrag(false); else ptDrag = null }
    const onCancel = () => { if (ptDrag?.active) finishDrag(true); else ptDrag = null }

    const opts = { passive: false }
    targetDoc.addEventListener('touchstart', onStart, opts)
    targetDoc.addEventListener('touchmove', onMove, opts)
    targetDoc.addEventListener('touchend', onEnd)
    targetDoc.addEventListener('touchcancel', onCancel)
}

// 替换净化（v1.13.1+）：复用 Legado 已启用的正文替换规则，改文本节点 nodeValue 并折叠被净空的段落。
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
    const touchedBlocks = new Set()
    for (const node of nodes) {
        let text = node.nodeValue
        if (!text?.trim()) continue
        const before = text
        for (const rule of purifyRules) {
            text = rule.regex
                ? text.replace(rule.regex, rule.replacement)
                : text.split(rule.literal).join(rule.replacement)
        }
        if (text !== before) {
            node.nodeValue = text
            const block = node.parentElement?.closest?.('p, div, li')
            if (block) touchedBlocks.add(block)
        }
    }
    // 整段广告/水印被净空后折叠空块，不留大片空白行
    for (const block of touchedBlocks) {
        if (!block.textContent?.trim() && !block.querySelector('img, svg, video, hr')) {
            block.style.display = 'none'
        }
    }
}

const reloadCurrent = async () => {
    if (!view) return
    const savedCfi = lastCfi
    const savedSectionFrac = lastSectionFraction
    if (typeof view.renderer?.reload === 'function') {
        await view.renderer.reload(savedSectionFrac)?.catch?.(() => {})
        if (savedCfi) {
            // 规则若删掉了原 CFI 所在节点，goTo 可能失败；失败时保持按章节内比例恢复的位置
            await view.goTo(savedCfi)?.catch?.(() => {})
        }
    } else if (savedCfi) {
        await view.goTo(savedCfi)?.catch?.(() => {})
    }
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
            const rawText = sel.toString().trim()
            const text = rawText.replace(/\s+/g, ' ').trim()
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
                rawText: rawText.slice(0, 600),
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
    if (direction === 'next' && ttsActive) {
        ttsPendingAdvance = true
        const prevIdx = currentSectionIndex
        await view.renderer?.nextSection?.()?.catch?.(() => {})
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
        setupCustomTurnTouch(document)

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
            // 记录当前章内局部比例，便于替换净化重载本章后精准回位
            const info = view.renderer?.getSnapshotInfo?.()
            if (info) {
                if (info.scrolled) {
                    const maxScroll = Math.max(1, (info.iframeRect?.height || 1))
                    lastSectionFraction = Math.max(0, Math.min(1, info.scrollTop / maxScroll))
                } else if (info.pages > 2) {
                    lastSectionFraction = Math.max(0, Math.min(1, (info.page - 1) / Math.max(1, info.pages - 2)))
                }
            }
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
            try { markBlockImages(doc) } catch (err) { /* keep reading */ }
            setupSelectionListener(doc, index)
            setupCustomTurnTouch(doc)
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
                    font: cs?.fontFamily,
                }))
            } catch (err) { /* diag only */ }
            doc.addEventListener('click', ev => {
                if (Date.now() < dragSuppressedUntil) return
                if (ev.target?.closest?.('a[href]')) return
                const sel = doc.defaultView?.getSelection?.()
                if (sel && !sel.isCollapsed && sel.toString().trim().length > 0) return
                const ov = view?.renderer?.getContents?.()?.find(x => x.doc === doc)?.overlayer
                if (ov) {
                    const [hitKey] = ov.hitTest(ev)
                    if (hitKey && hitKey !== TTS_KEY && !hitKey.startsWith('foliate-search:')) return
                }
                const frameRect = doc.defaultView?.frameElement?.getBoundingClientRect?.()
                const viewportX = (frameRect?.left ?? 0) + ev.clientX
                const viewportY = (frameRect?.top ?? 0) + ev.clientY
                const viewportW = window.innerWidth || doc.documentElement?.clientWidth || 1
                const x = viewportX / Math.max(viewportW, 1)
                if (readerStyle.pageAnim === 'scroll') {
                    emit({ type: 'tap-center' })
                    return
                }
                if (x < 0.3) animatedTurn(-1, viewportY)
                else if (x > 0.7) animatedTurn(1, viewportY)
                else emit({ type: 'tap-center' })
            })
            if (ttsPendingAdvance && ttsActive) {
                ttsPendingAdvance = false
                setTimeout(() => emitTtsStep('next'), 180)
            }
        })

        // Fallback tap handler for clicks on top/bottom margin bands outside the iframe
        view.addEventListener('click', ev => {
            if (Date.now() < dragSuppressedUntil) return
            if (readerStyle.pageAnim === 'scroll') {
                emit({ type: 'tap-center' })
                return
            }
            const x = ev.clientX / Math.max(window.innerWidth || 1, 1)
            if (x < 0.3) animatedTurn(-1, ev.clientY)
            else if (x > 0.7) animatedTurn(1, ev.clientY)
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
    next: () => animatedTurn(1),
    prev: () => animatedTurn(-1),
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
    // 测试/截屏辅助：将覆盖或仿真翻页定格在指定进度 (0..1) 供无头 Chromium 核验
    debugPreviewTurn: async (mode, progress = 0.45) => {
        const info = view?.renderer?.getSnapshotInfo?.()
        if (!info || info.scrolled) return false
        hidePageTurnStage()
        const w = Math.max(1, window.innerWidth)
        copyDocIntoSnapshot(info, ptFront, ptFrontFrame, false)
        if (mode === 'simulation') copyDocIntoSnapshot(info, ptBack, ptBackFrame, true)
        ptUnder.style.display = 'none'
        ptStage.style.display = 'block'
        await view.next()
        await nextFrame()
        if (mode === 'cover') {
            renderCoverFrame(-w * progress)
        } else {
            const { ax, ay, cornerY } = simCoordsForProgress(progress, window.innerHeight * 0.78)
            renderSimulationFrame(ax, ay, cornerY)
        }
        return true
    },
    debugClearPreview: () => hidePageTurnStage(),
    debugGetMetrics: () => {
        const doc = view?.renderer?.getContents?.()?.[0]?.doc
        const info = view?.renderer?.getSnapshotInfo?.()
        const bodyCs = doc?.body ? doc.defaultView?.getComputedStyle?.(doc.body) : null
        const img = doc?.body?.querySelector?.('img')
        const imgCs = img ? doc.defaultView?.getComputedStyle?.(img) : null
        return {
            fontFamily: bodyCs?.fontFamily ?? '',
            imgMarginTop: imgCs?.marginTop ?? '',
            imgMarginBottom: imgCs?.marginBottom ?? '',
            imgBlockClass: img?.classList?.contains?.('marea-block-img') ?? false,
            textSnippet: doc?.body?.innerText?.slice?.(0, 260) ?? '',
            containerRect: info?.containerRect ? {
                top: Math.round(info.containerRect.top),
                bottom: Math.round(info.containerRect.bottom),
                height: Math.round(info.containerRect.height),
            } : null,
            scrolled: info?.scrolled ?? false,
            pageAnim: readerStyle.pageAnim,
        }
    },
}
emit({ type: 'shell-ready' })
