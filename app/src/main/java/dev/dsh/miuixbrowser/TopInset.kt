package dev.dsh.miuixbrowser

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.offset

/**
 * 与 `Modifier.padding(top = …)` 等价，但顶部留白在「布局阶段」才读取。
 *
 * 状态栏留白随滚动收起 / 回落时是一段逐帧变化的弹簧动画：如果在组合阶段读取它，
 * 动画的每一帧都会让整个 BrowserScreen（两千多行的大组合）重新组合一遍；
 * 放到布局阶段读取后，每帧只重新测量 / 摆放这一块，组合完全不参与。
 */
internal fun Modifier.topInsetPx(top: Density.() -> Int): Modifier = layout { measurable, constraints ->
    val t = top().coerceAtLeast(0)
    val placeable = measurable.measure(constraints.offset(vertical = -t))
    val h = (placeable.height + t).coerceIn(constraints.minHeight, constraints.maxHeight)
    layout(placeable.width, h) { placeable.placeRelative(0, t) }
}

/**
 * [topInsetPx] 的底部对称版：底部留白在「布局阶段」才读取。
 *
 * 悬浮底栏浮在 WebView 之上，网页最下方一截会被栏体盖住：页面能滚时
 * 还能靠底栏自动隐藏够着，不可滚动的短页面则永远够不着。给 WebView
 * 容器底部留出「导航条 inset + 栏高 + 距底」的高度，网页视口随之
 * 收缩、内容整体顶到栏上方；留白量跟随底栏隐藏状态动画（与顶部
 * 状态栏留白同一套弹簧），底栏收起时留白回零、网页恢复全幅。
 */
internal fun Modifier.bottomInsetPx(bottom: Density.() -> Int): Modifier = layout { measurable, constraints ->
    val b = bottom().coerceAtLeast(0)
    val placeable = measurable.measure(constraints.offset(vertical = -b))
    val h = (placeable.height + b).coerceIn(constraints.minHeight, constraints.maxHeight)
    layout(placeable.width, h) { placeable.placeRelative(0, 0) }
}
