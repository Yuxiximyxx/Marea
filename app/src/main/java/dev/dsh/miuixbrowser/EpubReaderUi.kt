package dev.dsh.miuixbrowser

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.SliderDefaults
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.SwitchDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.glass.AddBookmark
import top.yukonga.miuix.kmp.icon.glass.Book
import top.yukonga.miuix.kmp.icon.glass.ChevronBackward
import top.yukonga.miuix.kmp.icon.glass.ChevronForward
import top.yukonga.miuix.kmp.icon.glass.Close
import top.yukonga.miuix.kmp.icon.glass.Copy
import top.yukonga.miuix.kmp.icon.glass.Delete
import top.yukonga.miuix.kmp.icon.glass.Edit
import top.yukonga.miuix.kmp.icon.glass.Notes
import top.yukonga.miuix.kmp.icon.glass.Ok
import top.yukonga.miuix.kmp.icon.glass.Pause
import top.yukonga.miuix.kmp.icon.glass.Play
import top.yukonga.miuix.kmp.icon.glass.RotateLeft
import top.yukonga.miuix.kmp.icon.glass.Search
import top.yukonga.miuix.kmp.icon.glass.Settings
import top.yukonga.miuix.kmp.icon.glass.Theme
import top.yukonga.miuix.kmp.icon.glass.Timer
import top.yukonga.miuix.kmp.icon.glass.VolumeUp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * 与 Legado 阅读界面、Marea GlassBar 同源的玻璃材质配色板。
 * 玻璃模式开启时使用半透明纵向渐变 + 边缘高光描边；关闭时退回实色卡片。
 */
internal data class ReaderGlassPalette(
    val dark: Boolean,
    val glassEnabled: Boolean,
    val panelBrush: Brush,
    val panelBorder: Color,
    val buttonBrush: Brush,
    val buttonBorder: Color,
    val cardBg: Color,
    val cardActiveBg: Color,
    val fg: Color,
    val subFg: Color,
    val accent: Color,
    val onAccent: Color,
    val sliderTrack: Color,
    val danger: Color,
)

@Composable
internal fun rememberReaderGlassPalette(
    dark: Boolean,
    accent: Color,
    glassEnabled: Boolean,
): ReaderGlassPalette = remember(dark, accent, glassEnabled) {
    if (dark) {
        val panelBrush = if (glassEnabled) {
            Brush.verticalGradient(listOf(Color(0xEB28282F), Color(0xE618181D)))
        } else {
            Brush.verticalGradient(listOf(Color(0xFF1F1F24), Color(0xFF1F1F24)))
        }
        val buttonBrush = if (glassEnabled) {
            Brush.verticalGradient(listOf(Color(0xDE32323A), Color(0xD4222228)))
        } else {
            Brush.verticalGradient(listOf(Color(0xFF28282F), Color(0xFF28282F)))
        }
        ReaderGlassPalette(
            dark = true,
            glassEnabled = glassEnabled,
            panelBrush = panelBrush,
            panelBorder = Color.White.copy(alpha = if (glassEnabled) 0.16f else 0.08f),
            buttonBrush = buttonBrush,
            buttonBorder = Color.White.copy(alpha = if (glassEnabled) 0.20f else 0.10f),
            cardBg = Color.White.copy(alpha = 0.075f),
            cardActiveBg = accent.copy(alpha = 0.22f),
            fg = Color(0xFFF2F2F7),
            subFg = Color(0xFF9E9EA8),
            accent = accent,
            onAccent = Color(0xFF0E1420),
            sliderTrack = Color.White.copy(alpha = 0.16f),
            danger = Color(0xFFFF6961),
        )
    } else {
        val panelBrush = if (glassEnabled) {
            Brush.verticalGradient(listOf(Color(0xF0FFFFFF), Color(0xE8ECEFF4)))
        } else {
            Brush.verticalGradient(listOf(Color(0xFFF8F8FA), Color(0xFFF8F8FA)))
        }
        val buttonBrush = if (glassEnabled) {
            Brush.verticalGradient(listOf(Color(0xF2FFFFFF), Color(0xE6F0F2F6)))
        } else {
            Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFFFFFFF)))
        }
        ReaderGlassPalette(
            dark = false,
            glassEnabled = glassEnabled,
            panelBrush = panelBrush,
            panelBorder = Color.Black.copy(alpha = 0.08f),
            buttonBrush = buttonBrush,
            buttonBorder = Color.Black.copy(alpha = 0.09f),
            cardBg = Color.Black.copy(alpha = 0.045f),
            cardActiveBg = accent.copy(alpha = 0.14f),
            fg = Color(0xFF1E1E22),
            subFg = Color(0xFF6B6B73),
            accent = accent,
            onAccent = Color.White,
            sliderTrack = Color.Black.copy(alpha = 0.12f),
            danger = Color(0xFFD93829),
        )
    }
}

/** 玻璃圆钮：40dp 实体圆 + 44dp 触控热区，对齐 Legado ReadMenuGlassButtonSurface。 */
@Composable
internal fun ReaderGlassCircleButton(
    icon: ImageVector,
    description: String,
    palette: ReaderGlassPalette,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    iconSize: Dp = 20.dp,
    selected: Boolean = false,
    onClick: () -> Unit,
) {
    val borderColor = if (selected) palette.accent else palette.buttonBorder
    val borderWidth = if (selected) 1.5.dp else 1.dp
    val tint = if (selected) palette.accent else palette.fg
    Box(
        modifier = modifier
            .size(size + 4.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .shadow(if (palette.dark) 6.dp else 5.dp, CircleShape)
                .clip(CircleShape)
                .background(
                    if (selected) Brush.verticalGradient(listOf(palette.cardActiveBg, palette.cardActiveBg))
                    else palette.buttonBrush,
                )
                .border(BorderStroke(borderWidth, borderColor), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = description,
                modifier = Modifier.size(iconSize),
                tint = tint,
            )
        }
    }
}

/** 底部/浮层玻璃面板容器：圆角 26dp、玻璃渐变 + 边缘高光描边 + 拦截点击防穿透翻页。 */
@Composable
internal fun ReaderGlassPanel(
    palette: ReaderGlassPalette,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 26.dp,
    horizontalPadding: Dp = 16.dp,
    verticalPadding: Dp = 14.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadow(if (palette.dark) 18.dp else 14.dp, shape)
            .clip(shape)
            .background(palette.panelBrush)
            .border(1.dp, palette.panelBorder, shape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {}
            .padding(horizontal = horizontalPadding, vertical = verticalPadding),
        content = content,
    )
}

/** Legado CardTabRow 风格的分段标签栏。 */
@Composable
internal fun ReaderSegmentedTabs(
    titles: List<String>,
    selectedIndex: Int,
    palette: ReaderGlassPalette,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val containerShape = RoundedCornerShape(14.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(containerShape)
            .background(palette.cardBg)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        titles.forEachIndexed { idx, title ->
            val selected = idx == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (selected) palette.cardActiveBg else Color.Transparent)
                    .then(
                        if (selected) Modifier.border(
                            1.dp,
                            palette.accent.copy(alpha = 0.45f),
                            RoundedCornerShape(11.dp),
                        ) else Modifier,
                    )
                    .clickable { onSelect(idx) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = title,
                    fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (selected) palette.accent else palette.subFg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** 通用选项胶囊行（翻页动画、字体、字重、分栏、对齐）。 */
@Composable
internal fun <T> ReaderChoiceRow(
    options: List<Pair<T, String>>,
    selected: T,
    palette: ReaderGlassPalette,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { (value, label) ->
            val isSelected = value == selected
            val shape = RoundedCornerShape(12.dp)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(36.dp)
                    .clip(shape)
                    .background(if (isSelected) palette.cardActiveBg else palette.cardBg)
                    .border(
                        1.dp,
                        if (isSelected) palette.accent.copy(alpha = 0.65f) else palette.panelBorder,
                        shape,
                    )
                    .clickable { onSelect(value) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    fontSize = 12.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isSelected) palette.accent else palette.fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun ReaderSliderCard(
    title: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    palette: ReaderGlassPalette,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    steps: Int = 0,
    leadingAction: (@Composable () -> Unit)? = null,
    trailingAction: (@Composable () -> Unit)? = null,
) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.cardBg)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = palette.fg,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = valueText,
                fontSize = 12.sp,
                color = if (enabled) palette.accent else palette.subFg,
            )
        }
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            leadingAction?.invoke()
            Slider(
                value = value.coerceIn(valueRange.start, valueRange.endInclusive),
                onValueChange = onValueChange,
                valueRange = valueRange,
                steps = steps,
                enabled = enabled,
                height = 24.dp,
                colors = SliderDefaults.sliderColors(
                    foregroundColor = palette.accent,
                    backgroundColor = palette.sliderTrack,
                    thumbColor = Color.White,
                ),
                modifier = Modifier.weight(1f),
            )
            trailingAction?.invoke()
        }
    }
}

@Composable
private fun StepperChip(
    label: String,
    palette: ReaderGlassPalette,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = Modifier
            .height(30.dp)
            .clip(shape)
            .background(palette.cardBg)
            .border(1.dp, palette.panelBorder, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = palette.fg,
        )
    }
}

// =====================================================================
// 1. 顶栏（去重：只保留「返回」玻璃圆钮 + 「书名+章名胶囊」）
// =====================================================================

@Composable
internal fun ReaderTopBar(
    title: String,
    chapter: String,
    palette: ReaderGlassPalette,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pillShape = RoundedCornerShape(50)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ReaderGlassCircleButton(
            icon = MiuixIcons.Glass.ChevronBackward,
            description = "返回",
            palette = palette,
            onClick = onBack,
        )
        Row(
            modifier = Modifier
                .weight(1f)
                .height(42.dp)
                .shadow(if (palette.dark) 8.dp else 6.dp, pillShape)
                .clip(pillShape)
                .background(palette.buttonBrush)
                .border(1.dp, palette.buttonBorder, pillShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {}
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title.ifBlank { "电子书阅读" },
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = palette.fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (chapter.isNotBlank() && chapter != title) {
                    Text(
                        text = chapter,
                        fontSize = 11.sp,
                        color = palette.subFg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

// =====================================================================
// 2. 底部主面板（进度跳转 + 历史回退 + 搜索/目录/书签/朗读/设置）
// =====================================================================

@Composable
internal fun ReaderBottomMainPanel(
    fraction: Float,
    chapter: String,
    canGoBack: Boolean,
    isBookmarked: Boolean,
    ttsRunning: Boolean,
    palette: ReaderGlassPalette,
    onPrevSection: () -> Unit,
    onNextSection: () -> Unit,
    onSeekFraction: (Float) -> Unit,
    onHistoryBack: () -> Unit,
    onOpenJump: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenToc: () -> Unit,
    onToggleBookmark: () -> Unit,
    onToggleTts: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var draggingValue by remember { mutableStateOf<Float?>(null) }
    val displayFraction = (draggingValue ?: fraction).coerceIn(0f, 1f)
    val percentText = String.format(Locale.US, "%.1f%%", displayFraction * 100f)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // 发生目录/搜索/进度跳转后，显示 Readest 同款「返回原位」悬浮胶囊
        if (canGoBack) {
            val pill = RoundedCornerShape(50)
            Row(
                modifier = Modifier
                    .padding(bottom = 8.dp)
                    .shadow(8.dp, pill)
                    .clip(pill)
                    .background(palette.buttonBrush)
                    .border(1.dp, palette.buttonBorder, pill)
                    .clickable(onClick = onHistoryBack)
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = MiuixIcons.Glass.RotateLeft,
                    contentDescription = "返回原位",
                    modifier = Modifier.size(15.dp),
                    tint = palette.accent,
                )
                Text(
                    text = "返回跳转前位置",
                    fontSize = 12.sp,
                    color = palette.fg,
                )
            }
        }

        ReaderGlassPanel(palette = palette) {
            // 章节名 + 可点击的百分比精准跳转胶囊
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = chapter.ifBlank { "当前进度" },
                    fontSize = 12.sp,
                    color = palette.subFg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.cardActiveBg)
                        .clickable(onClick = onOpenJump)
                        .padding(horizontal = 9.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = "$percentText 跳转",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = palette.accent,
                    )
                }
            }

            // 进度滑块行：上一章圆钮 + 滑块 + 下一章圆钮（对齐 Legado MenuBottomBar）
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ReaderGlassCircleButton(
                    icon = MiuixIcons.Glass.ChevronBackward,
                    description = "上一章",
                    palette = palette,
                    size = 34.dp,
                    iconSize = 17.dp,
                    onClick = onPrevSection,
                )
                Slider(
                    value = displayFraction,
                    onValueChange = { draggingValue = it.coerceIn(0f, 1f) },
                    onValueChangeFinished = {
                        val target = draggingValue
                        draggingValue = null
                        if (target != null) onSeekFraction(target)
                    },
                    valueRange = 0f..1f,
                    height = 26.dp,
                    colors = SliderDefaults.sliderColors(
                        foregroundColor = palette.accent,
                        backgroundColor = palette.sliderTrack,
                        thumbColor = Color.White,
                    ),
                    modifier = Modifier.weight(1f),
                )
                ReaderGlassCircleButton(
                    icon = MiuixIcons.Glass.ChevronForward,
                    description = "下一章",
                    palette = palette,
                    size = 34.dp,
                    iconSize = 17.dp,
                    onClick = onNextSection,
                )
            }

            Spacer(Modifier.height(10.dp))

            // 5 个玻璃圆钮工具行（对齐 Legado 默认 5 栏底栏）
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                BottomToolAction(
                    icon = MiuixIcons.Glass.Search,
                    label = "搜索",
                    selected = false,
                    palette = palette,
                    onClick = onOpenSearch,
                )
                BottomToolAction(
                    icon = MiuixIcons.Glass.Book,
                    label = "目录",
                    selected = false,
                    palette = palette,
                    onClick = onOpenToc,
                )
                BottomToolAction(
                    icon = MiuixIcons.Glass.AddBookmark,
                    label = if (isBookmarked) "已书签" else "书签",
                    selected = isBookmarked,
                    palette = palette,
                    onClick = onToggleBookmark,
                )
                BottomToolAction(
                    icon = MiuixIcons.Glass.VolumeUp,
                    label = if (ttsRunning) "朗读中" else "朗读",
                    selected = ttsRunning,
                    palette = palette,
                    onClick = onToggleTts,
                )
                BottomToolAction(
                    icon = MiuixIcons.Glass.Settings,
                    label = "设置",
                    selected = false,
                    palette = palette,
                    onClick = onOpenSettings,
                )
            }
        }
    }
}

@Composable
private fun BottomToolAction(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    palette: ReaderGlassPalette,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(56.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
    ) {
        ReaderGlassCircleButton(
            icon = icon,
            description = label,
            palette = palette,
            size = 40.dp,
            iconSize = 20.dp,
            selected = selected,
            onClick = onClick,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            fontSize = 11.sp,
            color = if (selected) palette.accent else palette.subFg,
            maxLines = 1,
        )
    }
}

// =====================================================================
// 3. 阅读设置玻璃面板（对齐 Legado：外观 / 排版 / 更多 三页签）
// =====================================================================

@Composable
internal fun ReaderSettingsPanel(
    config: EpubReaderConfig,
    visual: EpubResolvedVisual,
    purifyRuleCount: Int,
    palette: ReaderGlassPalette,
    onUpdateConfig: (EpubReaderConfig) -> Unit,
    onOpenReplaceRules: () -> Unit,
    onResetTypography: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var tab by remember { mutableIntStateOf(0) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        ReaderGlassPanel(palette = palette) {
            // 标题栏
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = when (tab) {
                        0 -> "外观与主题"
                        1 -> "排版与布局"
                        else -> "净化与阅读选项"
                    },
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.fg,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.cardBg)
                        .clickable(onClick = onClose)
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                ) {
                    Text(text = "完成", fontSize = 13.sp, color = palette.accent)
                }
            }

            // 内容区（定高内滚，避免在中小屏溢出）
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 370.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when (tab) {
                    0 -> SettingsAppearanceTab(
                        config = config,
                        visual = visual,
                        palette = palette,
                        onUpdateConfig = onUpdateConfig,
                    )
                    1 -> SettingsTypographyTab(
                        config = config,
                        palette = palette,
                        onUpdateConfig = onUpdateConfig,
                    )
                    else -> SettingsMoreTab(
                        config = config,
                        purifyRuleCount = purifyRuleCount,
                        palette = palette,
                        onUpdateConfig = onUpdateConfig,
                        onOpenReplaceRules = onOpenReplaceRules,
                        onResetTypography = onResetTypography,
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // 底部 Legado CardTabRow 风格三页签
            ReaderSegmentedTabs(
                titles = listOf("外观", "排版", "更多"),
                selectedIndex = tab,
                palette = palette,
                onSelect = { tab = it },
            )
        }
    }
}

@Composable
private fun SettingsAppearanceTab(
    config: EpubReaderConfig,
    visual: EpubResolvedVisual,
    palette: ReaderGlassPalette,
    onUpdateConfig: (EpubReaderConfig) -> Unit,
) {
    // 亮度条（对齐 Legado BrightnessBar：自动亮度 + 滑块）
    ReaderSliderCard(
        title = "屏幕亮度",
        valueText = if (config.brightnessAuto) "跟随系统" else "${config.brightness}%",
        value = config.brightness.toFloat(),
        valueRange = 5f..100f,
        enabled = !config.brightnessAuto,
        palette = palette,
        onValueChange = {
            onUpdateConfig(
                config.copy(
                    brightnessAuto = false,
                    brightness = it.roundToInt().coerceIn(5, 100),
                ),
            )
        },
        leadingAction = {
            val active = config.brightnessAuto
            val shape = RoundedCornerShape(10.dp)
            Box(
                modifier = Modifier
                    .height(30.dp)
                    .clip(shape)
                    .background(if (active) palette.cardActiveBg else palette.cardBg)
                    .border(
                        1.dp,
                        if (active) palette.accent.copy(alpha = 0.65f) else palette.panelBorder,
                        shape,
                    )
                    .clickable {
                        onUpdateConfig(config.copy(brightnessAuto = !config.brightnessAuto))
                    }
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "自动",
                    fontSize = 12.sp,
                    color = if (active) palette.accent else palette.fg,
                )
            }
        },
    )

    // 字号滑块 + A-/A+（对齐 Legado GlobalThemePage）
    ReaderSliderCard(
        title = "字号大小",
        valueText = "${config.fontSize} px",
        value = config.fontSize.toFloat(),
        valueRange = 13f..34f,
        steps = 20,
        palette = palette,
        onValueChange = {
            onUpdateConfig(config.copy(fontSize = it.roundToInt().coerceIn(13, 34)))
        },
        leadingAction = {
            StepperChip("A-", palette) {
                onUpdateConfig(config.copy(fontSize = (config.fontSize - 1).coerceAtLeast(13)))
            }
        },
        trailingAction = {
            StepperChip("A+", palette) {
                onUpdateConfig(config.copy(fontSize = (config.fontSize + 1).coerceAtMost(34)))
            }
        },
    )

    // 背景预设卡片组 + 护眼 + 日夜切换（对齐 Legado GlobalThemePage StyleCard）
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.cardBg)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "背景与主题",
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = palette.fg,
                modifier = Modifier.weight(1f),
            )
            // 护眼滤镜
            val eyeShape = RoundedCornerShape(10.dp)
            Box(
                modifier = Modifier
                    .clip(eyeShape)
                    .background(if (config.eyeProtection) palette.cardActiveBg else palette.cardBg)
                    .border(
                        1.dp,
                        if (config.eyeProtection) palette.accent.copy(alpha = 0.65f)
                        else palette.panelBorder,
                        eyeShape,
                    )
                    .clickable {
                        onUpdateConfig(config.copy(eyeProtection = !config.eyeProtection))
                    }
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                Text(
                    text = if (config.eyeProtection) "护眼已开" else "护眼",
                    fontSize = 12.sp,
                    color = if (config.eyeProtection) palette.accent else palette.subFg,
                )
            }
            // 日/夜切换
            val modeShape = RoundedCornerShape(10.dp)
            Row(
                modifier = Modifier
                    .clip(modeShape)
                    .background(palette.cardActiveBg)
                    .border(1.dp, palette.accent.copy(alpha = 0.55f), modeShape)
                    .clickable {
                        val nextDark = !visual.dark
                        val nextPreset = if (!nextDark &&
                            EPUB_THEME_PRESETS.firstOrNull { it.id == config.presetId }?.forceDark == true
                        ) {
                            "legado"
                        } else {
                            config.presetId
                        }
                        onUpdateConfig(config.copy(darkMode = nextDark, presetId = nextPreset))
                    }
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = MiuixIcons.Glass.Theme,
                    contentDescription = "日夜模式",
                    modifier = Modifier.size(14.dp),
                    tint = palette.accent,
                )
                Text(
                    text = if (visual.dark) "夜间" else "日间",
                    fontSize = 12.sp,
                    color = palette.accent,
                )
            }
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            items(EPUB_THEME_PRESETS, key = { it.id }) { preset ->
                val selected = config.presetId == preset.id
                val previewDark = preset.forceDark || visual.dark
                val bgColor = parseHexColor(
                    if (previewDark) preset.nightBg else preset.dayBg,
                    if (previewDark) Color.Black else Color(0xFFEEEEEE),
                )
                val fgColor = parseHexColor(
                    if (previewDark) preset.nightFg else preset.dayFg,
                    if (previewDark) Color(0xFFADADAD) else Color(0xFF3E3D3B),
                )
                val cardShape = RoundedCornerShape(10.dp)
                Box(
                    modifier = Modifier
                        .width(64.dp)
                        .height(54.dp)
                        .clip(cardShape)
                        .background(bgColor)
                        .border(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) palette.accent else palette.panelBorder,
                            shape = cardShape,
                        )
                        .clickable {
                            onUpdateConfig(
                                config.copy(
                                    presetId = preset.id,
                                    darkMode = if (preset.forceDark) true else config.darkMode,
                                ),
                            )
                        },
                ) {
                    Text(
                        text = preset.name,
                        fontSize = 11.sp,
                        color = fgColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 4.dp),
                    )
                    if (selected) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .height(14.dp)
                                .background(palette.accent),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = MiuixIcons.Glass.Ok,
                                contentDescription = "已选中",
                                modifier = Modifier.size(10.dp),
                                tint = palette.onAccent,
                            )
                        }
                    }
                }
            }
        }
    }

    // 翻页动画（对齐 Legado PageAnim）
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.cardBg)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "翻页方式与动画",
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = palette.fg,
        )
        ReaderChoiceRow(
            options = EpubPageAnim.entries.map { it to it.label },
            selected = config.pageAnim,
            palette = palette,
            onSelect = { onUpdateConfig(config.copy(pageAnim = it)) },
        )
    }
}

@Composable
private fun SettingsTypographyTab(
    config: EpubReaderConfig,
    palette: ReaderGlassPalette,
    onUpdateConfig: (EpubReaderConfig) -> Unit,
) {
    // 字体选择
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.cardBg)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("字体", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = palette.fg)
        ReaderChoiceRow(
            options = EpubFontFamily.entries.map { it to it.label },
            selected = config.fontFamily,
            palette = palette,
            onSelect = { onUpdateConfig(config.copy(fontFamily = it)) },
        )
        Spacer(Modifier.height(2.dp))
        Text("字重", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = palette.fg)
        ReaderChoiceRow(
            options = listOf(300 to "细体", 400 to "常规", 500 to "中等", 600 to "粗体"),
            selected = config.fontWeight,
            palette = palette,
            onSelect = { onUpdateConfig(config.copy(fontWeight = it)) },
        )
    }

    // 行距 & 段距
    ReaderSliderCard(
        title = "行距",
        valueText = String.format(Locale.US, "%.1fx", config.lineHeight),
        value = config.lineHeight,
        valueRange = 1.2f..2.4f,
        steps = 11,
        palette = palette,
        onValueChange = {
            val snapped = (it * 10f).roundToInt() / 10f
            onUpdateConfig(config.copy(lineHeight = snapped.coerceIn(1.2f, 2.4f)))
        },
    )
    ReaderSliderCard(
        title = "段距",
        valueText = String.format(Locale.US, "%.1fem", config.paragraphSpacing),
        value = config.paragraphSpacing,
        valueRange = 0.2f..1.4f,
        steps = 11,
        palette = palette,
        onValueChange = {
            val snapped = (it * 10f).roundToInt() / 10f
            onUpdateConfig(config.copy(paragraphSpacing = snapped.coerceIn(0.2f, 1.4f)))
        },
    )

    // 边距（左右 + 上下）
    ReaderSliderCard(
        title = "左右边距",
        valueText = "${config.marginH}%",
        value = config.marginH.toFloat(),
        valueRange = 2f..14f,
        steps = 11,
        palette = palette,
        onValueChange = {
            onUpdateConfig(config.copy(marginH = it.roundToInt().coerceIn(2, 14)))
        },
    )
    ReaderSliderCard(
        title = "上下边距",
        valueText = "${config.marginV} px",
        value = config.marginV.toFloat(),
        valueRange = 16f..64f,
        steps = 11,
        palette = palette,
        onValueChange = {
            onUpdateConfig(config.copy(marginV = it.roundToInt().coerceIn(16, 64)))
        },
    )

    // 分栏布局 + 对齐方式（Readest / Anx Reader 精选特性）
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.cardBg)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("分栏排版", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = palette.fg)
        ReaderChoiceRow(
            options = EpubColumnMode.entries.map { it to it.label },
            selected = config.columns,
            palette = palette,
            onSelect = { onUpdateConfig(config.copy(columns = it)) },
        )
        Spacer(Modifier.height(2.dp))
        Text("段落对齐", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = palette.fg)
        ReaderChoiceRow(
            options = listOf("justify" to "两端对齐", "left" to "左对齐"),
            selected = config.textAlign,
            palette = palette,
            onSelect = { onUpdateConfig(config.copy(textAlign = it)) },
        )
    }
}

@Composable
private fun SettingsMoreTab(
    config: EpubReaderConfig,
    purifyRuleCount: Int,
    palette: ReaderGlassPalette,
    onUpdateConfig: (EpubReaderConfig) -> Unit,
    onOpenReplaceRules: () -> Unit,
    onResetTypography: () -> Unit,
) {
    // 替换净化开关
    SettingsSwitchRow(
        title = "替换净化",
        summary = if (config.purifyEnabled) {
            "已启用，当前匹配 $purifyRuleCount 条规则"
        } else {
            "已关闭，按原书正文显示"
        },
        checked = config.purifyEnabled,
        palette = palette,
        onCheckedChange = { onUpdateConfig(config.copy(purifyEnabled = it)) },
    )

    // 替换规则管理入口
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.cardBg)
            .clickable(onClick = onOpenReplaceRules)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "管理替换净化规则",
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = palette.fg,
            )
            Text(
                text = "与 Legado 共享同一套规则库，修改后返回即时生效",
                fontSize = 11.sp,
                color = palette.subFg,
            )
        }
        Icon(
            imageVector = MiuixIcons.Glass.ChevronForward,
            contentDescription = "进入规则管理",
            modifier = Modifier.size(18.dp),
            tint = palette.subFg,
        )
    }

    // 屏幕常亮
    SettingsSwitchRow(
        title = "阅读时保持屏幕常亮",
        summary = "避免长段落阅读或朗读时自动熄屏",
        checked = config.keepScreenOn,
        palette = palette,
        onCheckedChange = { onUpdateConfig(config.copy(keepScreenOn = it)) },
    )

    // 重置排版
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.cardBg)
            .clickable(onClick = onResetTypography)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "恢复默认排版参数",
            fontSize = 13.sp,
            color = palette.accent,
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    summary: String,
    checked: Boolean,
    palette: ReaderGlassPalette,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.cardBg)
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = palette.fg,
            )
            Text(
                text = summary,
                fontSize = 11.sp,
                color = palette.subFg,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.switchColors(
                checkedTrackColor = palette.accent,
                checkedThumbColor = palette.onAccent,
            ),
        )
    }
}

// =====================================================================
// 4. 目录 / 书签 / 笔记 统一抽屉（Readest & Anx Reader 风格）
// =====================================================================

@Composable
internal fun ReaderNavigationSheet(
    bookTitle: String,
    currentChapter: String,
    toc: List<EpubTocEntry>,
    bookmarks: List<EpubBookmark>,
    annotations: List<EpubAnnotation>,
    initialTab: Int,
    palette: ReaderGlassPalette,
    onJumpHref: (String) -> Unit,
    onJumpCfi: (String) -> Unit,
    onAddBookmark: () -> Unit,
    onDeleteBookmark: (EpubBookmark) -> Unit,
    onEditAnnotation: (EpubAnnotation) -> Unit,
    onDeleteAnnotation: (EpubAnnotation) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var tab by remember(initialTab) { mutableIntStateOf(initialTab) }
    val dateFmt = remember { SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.panelBrush)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = bookTitle.ifBlank { "导航" },
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            ReaderGlassCircleButton(
                icon = MiuixIcons.Glass.Close,
                description = "关闭",
                palette = palette,
                size = 36.dp,
                iconSize = 18.dp,
                onClick = onClose,
            )
        }

        Spacer(Modifier.height(10.dp))

        ReaderSegmentedTabs(
            titles = listOf(
                "目录 (${toc.size})",
                "书签 (${bookmarks.size})",
                "笔记 (${annotations.size})",
            ),
            selectedIndex = tab,
            palette = palette,
            onSelect = { tab = it },
        )

        Spacer(Modifier.height(10.dp))

        when (tab) {
            0 -> {
                if (toc.isEmpty()) {
                    EmptyListHint("本书无目录信息", palette)
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        items(toc) { entry ->
                            val isCurrent = currentChapter.isNotBlank() && entry.label == currentChapter
                            val shape = RoundedCornerShape(12.dp)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(shape)
                                    .background(if (isCurrent) palette.cardActiveBg else Color.Transparent)
                                    .clickable { onJumpHref(entry.href) }
                                    .padding(
                                        start = (12 + entry.depth * 16).dp,
                                        end = 12.dp,
                                        top = 11.dp,
                                        bottom = 11.dp,
                                    ),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = entry.label,
                                    fontSize = 14.sp,
                                    fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (isCurrent) palette.accent else palette.fg,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
            1 -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.cardActiveBg)
                        .clickable(onClick = onAddBookmark)
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "+ 为当前页添加书签",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = palette.accent,
                    )
                }
                if (bookmarks.isEmpty()) {
                    EmptyListHint("暂无书签，点底部书签按钮即可收藏当前位置", palette)
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(bookmarks, key = { it.cfi }) { bm ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(palette.cardBg)
                                    .clickable { onJumpCfi(bm.cfi) }
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = bm.chapter.ifBlank { "未命名章节" },
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = palette.fg,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (bm.snippet.isNotBlank()) {
                                        Spacer(Modifier.height(3.dp))
                                        Text(
                                            text = bm.snippet,
                                            fontSize = 12.sp,
                                            color = palette.subFg,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "${(bm.fraction * 100).roundToInt()}% · ${
                                            if (bm.createdAt > 0) dateFmt.format(Date(bm.createdAt)) else ""
                                        }",
                                        fontSize = 11.sp,
                                        color = palette.accent,
                                    )
                                }
                                Icon(
                                    imageVector = MiuixIcons.Glass.Delete,
                                    contentDescription = "删除书签",
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clickable { onDeleteBookmark(bm) },
                                    tint = palette.subFg,
                                )
                            }
                        }
                    }
                }
            }
            else -> {
                if (annotations.isEmpty()) {
                    EmptyListHint("暂无高亮与笔记，长按选中正文即可划线记笔记", palette)
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(annotations, key = { it.cfi }) { ann ->
                            val swatch = parseHexColor(ann.color, Color(0xFFF7C948))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(palette.cardBg)
                                    .clickable { onJumpCfi(ann.cfi) }
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(4.dp)
                                        .height(46.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(swatch),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ann.text.ifBlank { "高亮摘录" },
                                        fontSize = 13.sp,
                                        color = palette.fg,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (ann.note.isNotBlank()) {
                                        Spacer(Modifier.height(5.dp))
                                        Text(
                                            text = "笔记：${ann.note}",
                                            fontSize = 12.sp,
                                            color = palette.accent,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = buildString {
                                            if (ann.chapter.isNotBlank()) append(ann.chapter)
                                            if (ann.style == "underline") {
                                                if (isNotEmpty()) append(" · ")
                                                append("下划线")
                                            }
                                            if (ann.createdAt > 0) {
                                                if (isNotEmpty()) append(" · ")
                                                append(dateFmt.format(Date(ann.createdAt)))
                                            }
                                        },
                                        fontSize = 11.sp,
                                        color = palette.subFg,
                                    )
                                }
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Icon(
                                        imageVector = MiuixIcons.Glass.Edit,
                                        contentDescription = "编辑笔记",
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clickable { onEditAnnotation(ann) },
                                        tint = palette.subFg,
                                    )
                                    Icon(
                                        imageVector = MiuixIcons.Glass.Delete,
                                        contentDescription = "删除高亮",
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clickable { onDeleteAnnotation(ann) },
                                        tint = palette.subFg,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyListHint(text: String, palette: ReaderGlassPalette) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, fontSize = 13.sp, color = palette.subFg)
    }
}

// =====================================================================
// 5. 全文搜索结果玻璃面板
// =====================================================================

@Composable
internal fun ReaderSearchPanel(
    query: String,
    searching: Boolean,
    results: List<EpubSearchResult>,
    palette: ReaderGlassPalette,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onSelectResult: (EpubSearchResult) -> Unit,
    onClear: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        ReaderGlassPanel(palette = palette) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextField(
                    value = query,
                    onValueChange = onQueryChange,
                    label = "搜索全书正文",
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.cardActiveBg)
                        .clickable(onClick = onSearch)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    Text(
                        text = if (searching) "搜索中" else "搜索",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = palette.accent,
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = when {
                        searching -> "正在检索全书章节…"
                        results.isNotEmpty() -> "找到 ${results.size} 处匹配"
                        else -> "输入关键词检索本书"
                    },
                    fontSize = 12.sp,
                    color = palette.subFg,
                    modifier = Modifier.weight(1f),
                )
                if (results.isNotEmpty()) {
                    Text(
                        text = "清除高亮",
                        fontSize = 12.sp,
                        color = palette.subFg,
                        modifier = Modifier
                            .clickable(onClick = onClear)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
                Text(
                    text = "关闭",
                    fontSize = 12.sp,
                    color = palette.accent,
                    modifier = Modifier
                        .clickable(onClick = onClose)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }

            if (results.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(results) { item ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.cardBg)
                                .clickable { onSelectResult(item) }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                        ) {
                            if (item.label.isNotBlank()) {
                                Text(
                                    text = item.label,
                                    fontSize = 11.sp,
                                    color = palette.accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(2.dp))
                            }
                            Text(
                                text = buildAnnotatedString {
                                    append(item.pre)
                                    withStyle(
                                        SpanStyle(
                                            color = palette.accent,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                    ) {
                                        append(item.match)
                                    }
                                    append(item.post)
                                },
                                fontSize = 13.sp,
                                color = palette.fg,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

// =====================================================================
// 6. 精准进度跳转玻璃面板
// =====================================================================

@Composable
internal fun ReaderProgressJumpPanel(
    currentFraction: Float,
    palette: ReaderGlassPalette,
    onJumpFraction: (Float) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var input by remember(currentFraction) {
        mutableStateOf(String.format(Locale.US, "%.1f", currentFraction * 100f))
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        ReaderGlassPanel(palette = palette) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "精准进度跳转 (0% – 100%)",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.fg,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "取消",
                    fontSize = 13.sp,
                    color = palette.subFg,
                    modifier = Modifier
                        .clickable(onClick = onClose)
                        .padding(6.dp),
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextField(
                    value = input,
                    onValueChange = { s ->
                        if (s.length <= 6 && s.all { it.isDigit() || it == '.' }) input = s
                    },
                    label = "输入百分比",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.cardActiveBg)
                        .clickable {
                            val pct = input.toFloatOrNull()?.coerceIn(0f, 100f) ?: return@clickable
                            onJumpFraction(pct / 100f)
                            onClose()
                        }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Text(
                        text = "跳转",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = palette.accent,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(0, 25, 50, 75, 100).forEach { pct ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.cardBg)
                            .clickable {
                                onJumpFraction(pct / 100f)
                                onClose()
                            }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(text = "$pct%", fontSize = 12.sp, color = palette.fg)
                    }
                }
            }
        }
    }
}

// =====================================================================
// 7. 文本选词浮动高亮条 & 笔记编辑玻璃面板
// =====================================================================

@Composable
internal fun ReaderSelectionToolbar(
    palette: ReaderGlassPalette,
    onHighlight: (hexColor: String, style: String) -> Unit,
    onOpenNote: () -> Unit,
    onCopy: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pill = RoundedCornerShape(24.dp)
    Row(
        modifier = modifier
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 14.dp)
            .shadow(16.dp, pill)
            .clip(pill)
            .background(palette.panelBrush)
            .border(1.dp, palette.panelBorder, pill)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {}
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // 4 色高亮圆点
        EPUB_HIGHLIGHT_COLORS.forEach { swatch ->
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(swatch.color)
                    .border(1.5.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                    .clickable { onHighlight(swatch.hex, "highlight") },
            )
        }
        // 下划线
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(palette.cardBg)
                .clickable { onHighlight("#5AA9FA", "underline") }
                .padding(horizontal = 9.dp, vertical = 6.dp),
        ) {
            Text(text = "划线", fontSize = 12.sp, color = palette.fg)
        }
        // 笔记
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(palette.cardActiveBg)
                .clickable(onClick = onOpenNote)
                .padding(horizontal = 9.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = MiuixIcons.Glass.Notes,
                contentDescription = "笔记",
                modifier = Modifier.size(14.dp),
                tint = palette.accent,
            )
            Text(text = "笔记", fontSize = 12.sp, color = palette.accent)
        }
        // 复制
        Icon(
            imageVector = MiuixIcons.Glass.Copy,
            contentDescription = "复制",
            modifier = Modifier
                .size(20.dp)
                .clickable(onClick = onCopy),
            tint = palette.fg,
        )
        // 关闭
        Icon(
            imageVector = MiuixIcons.Glass.Close,
            contentDescription = "取消选择",
            modifier = Modifier
                .size(18.dp)
                .clickable(onClick = onDismiss),
            tint = palette.subFg,
        )
    }
}

@Composable
internal fun ReaderNoteEditorPanel(
    quoteText: String,
    initialNote: String,
    initialColor: String,
    initialStyle: String,
    isExisting: Boolean,
    palette: ReaderGlassPalette,
    onSave: (note: String, color: String, style: String) -> Unit,
    onDelete: (() -> Unit)?,
    onCopyQuote: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var note by remember(quoteText, initialNote) { mutableStateOf(initialNote) }
    var colorHex by remember(initialColor) { mutableStateOf(initialColor) }
    var style by remember(initialStyle) { mutableStateOf(initialStyle) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        ReaderGlassPanel(palette = palette) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (isExisting) "编辑高亮笔记" else "添加高亮笔记",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.fg,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "复制原文",
                    fontSize = 12.sp,
                    color = palette.subFg,
                    modifier = Modifier
                        .clickable(onClick = onCopyQuote)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
                Text(
                    text = "取消",
                    fontSize = 13.sp,
                    color = palette.subFg,
                    modifier = Modifier
                        .clickable(onClick = onClose)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                )
            }

            Spacer(Modifier.height(8.dp))

            // 原文摘录
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.cardBg)
                    .padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(34.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(parseHexColor(colorHex, Color(0xFFF7C948))),
                )
                Text(
                    text = quoteText,
                    fontSize = 12.sp,
                    color = palette.subFg,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(Modifier.height(10.dp))

            // 颜色 + 样式选择
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                EPUB_HIGHLIGHT_COLORS.forEach { swatch ->
                    val active = swatch.hex.equals(colorHex, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(swatch.color)
                            .border(
                                if (active) 2.5.dp else 1.dp,
                                if (active) palette.fg else Color.White.copy(alpha = 0.5f),
                                CircleShape,
                            )
                            .clickable { colorHex = swatch.hex },
                    )
                }
                Spacer(Modifier.weight(1f))
                listOf("highlight" to "高亮", "underline" to "下划线").forEach { (key, label) ->
                    val active = style == key
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) palette.cardActiveBg else palette.cardBg)
                            .clickable { style = key }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = label,
                            fontSize = 12.sp,
                            color = if (active) palette.accent else palette.subFg,
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            TextField(
                value = note,
                onValueChange = { note = it },
                label = "写下想法或批注（可留空）",
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isExisting && onDelete != null) {
                    Text(
                        text = "删除高亮",
                        fontSize = 13.sp,
                        color = palette.danger,
                        modifier = Modifier
                            .clickable(onClick = onDelete)
                            .padding(8.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.accent)
                        .clickable { onSave(note.trim(), colorHex, style) }
                        .padding(horizontal = 18.dp, vertical = 9.dp),
                ) {
                    Text(
                        text = "保存",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.onAccent,
                    )
                }
            }
        }
    }
}

// =====================================================================
// 8. TTS 听书底部玻璃条（离线系统语音 + 语速 + 定时关闭）
// =====================================================================

@Composable
internal fun ReaderTtsBar(
    playing: Boolean,
    currentText: String,
    rate: Float,
    sleepMinutes: Int,
    palette: ReaderGlassPalette,
    onPrev: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onCycleRate: () -> Unit,
    onCycleSleepTimer: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        ReaderGlassPanel(palette = palette, verticalPadding = 12.dp) {
            Text(
                text = currentText.ifBlank { if (playing) "正在准备朗读…" else "朗读已暂停" },
                fontSize = 12.sp,
                color = palette.subFg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                // 语速循环
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.cardBg)
                        .clickable(onClick = onCycleRate)
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                ) {
                    Text(
                        text = String.format(Locale.US, "%.2gx", rate),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = palette.fg,
                    )
                }

                // 播放控制
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ReaderGlassCircleButton(
                        icon = MiuixIcons.Glass.ChevronBackward,
                        description = "上一句",
                        palette = palette,
                        size = 36.dp,
                        iconSize = 18.dp,
                        onClick = onPrev,
                    )
                    ReaderGlassCircleButton(
                        icon = if (playing) MiuixIcons.Glass.Pause else MiuixIcons.Glass.Play,
                        description = if (playing) "暂停朗读" else "继续朗读",
                        palette = palette,
                        size = 44.dp,
                        iconSize = 22.dp,
                        selected = true,
                        onClick = onTogglePlay,
                    )
                    ReaderGlassCircleButton(
                        icon = MiuixIcons.Glass.ChevronForward,
                        description = "下一句",
                        palette = palette,
                        size = 36.dp,
                        iconSize = 18.dp,
                        onClick = onNext,
                    )
                }

                // 定时 + 退出
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (sleepMinutes > 0) palette.cardActiveBg else palette.cardBg)
                            .clickable(onClick = onCycleSleepTimer)
                            .padding(horizontal = 8.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            imageVector = MiuixIcons.Glass.Timer,
                            contentDescription = "定时关闭",
                            modifier = Modifier.size(14.dp),
                            tint = if (sleepMinutes > 0) palette.accent else palette.subFg,
                        )
                        Text(
                            text = if (sleepMinutes > 0) "${sleepMinutes}m" else "定时",
                            fontSize = 11.sp,
                            color = if (sleepMinutes > 0) palette.accent else palette.subFg,
                        )
                    }
                    ReaderGlassCircleButton(
                        icon = MiuixIcons.Glass.Close,
                        description = "退出朗读",
                        palette = palette,
                        size = 34.dp,
                        iconSize = 16.dp,
                        onClick = onStop,
                    )
                }
            }
        }
    }
}
