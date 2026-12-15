package dev.dsh.miuixbrowser

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/* 2026-12-13 规范组件：分组竖条标题 / 问号说明 / 玻璃 Toast / 弹窗在场 / 胶囊行 / 回顶钮 */

/** 分组小标题：主色竖条 + 14sp Medium；[help] 非空时 ? 跟在标题后边，点开说明弹窗（无「知道了」）。 */
@Composable
fun GroupTitle(text: String, help: String? = null) {
    var showHelp by androidx.compose.runtime.remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(width = 3.dp, height = 14.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(MiuixTheme.colorScheme.primary),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = MiuixTheme.colorScheme.onSurface,
        )
        if (help != null) {
            Spacer(Modifier.width(4.dp))
            Box(
                modifier = Modifier.size(40.dp).clip(CircleShape).clickable { showHelp = true },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier.size(18.dp).clip(CircleShape)
                        .border(1.dp, MiuixTheme.colorScheme.onSurfaceVariantSummary, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(text = "?", fontSize = 12.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                }
            }
        }
    }
    if (help != null) {
        AppGlassDialog(
            show = showHelp,
            title = text,
            backdrop = null,
            onDismissRequest = { showHelp = false },
        ) {
            Text(text = help, fontSize = 14.sp, color = MiuixTheme.colorScheme.onSurface)
        }
    }
}

/** 弹窗在场计数：>0 时底栏等采样玻璃层隐藏，关闭恢复。 */
object DialogPresence {
    var count by mutableIntStateOf(0)
        private set
    val active: Boolean get() = count > 0

    @Composable
    fun Track(show: Boolean) {
        DisposableEffect(show) {
            if (show) count++
            onDispose { if (show) count-- }
        }
    }
}

/* ---------------- 玻璃 Toast ----------------
 * 同包门面 [Toast] 顶替 android.widget.Toast：全仓 Toast.makeText(...).show() 调用不变，
 * 有宿主（主界面）时走悬浮玻璃胶囊（短 2.5s / 长 4s、新顶旧），无宿主回落系统 Toast 不丢提示。 */
object Toast {
    const val LENGTH_SHORT = 0
    const val LENGTH_LONG = 1

    class Handle internal constructor(
        private val context: Context,
        private val text: CharSequence,
        private val duration: Int,
    ) {
        fun show() = GlassToast.show(context, text, duration)
    }

    fun makeText(context: Context, text: CharSequence, duration: Int): Handle =
        Handle(context, text, duration)

    fun makeText(context: Context, resId: Int, duration: Int): Handle =
        Handle(context, context.getString(resId), duration)
}

object GlassToast {
    internal data class Msg(val id: Long, val text: String, val long: Boolean)

    internal var current by mutableStateOf<Msg?>(null)
    internal var hostCount = 0
    private var seq = 0L
    private val main = Handler(Looper.getMainLooper())

    fun show(context: Context, text: CharSequence, duration: Int) {
        val app = context.applicationContext
        main.post {
            if (hostCount > 0) {
                current = Msg(++seq, text.toString(), duration == Toast.LENGTH_LONG)
            } else {
                Toast.makeText(app, text, duration).show()
            }
        }
    }
}

/** 玻璃 Toast 宿主：挂主界面根层；玻璃关时实色面 + 细描边 + 阴影。 */
@Composable
fun GlassToastHost(glass: Boolean) {
    DisposableEffect(Unit) {
        GlassToast.hostCount++
        onDispose {
            GlassToast.hostCount--
            if (GlassToast.hostCount == 0) GlassToast.current = null
        }
    }
    val msg = GlassToast.current ?: return
    LaunchedEffect(msg.id) {
        delay(if (msg.long) 4000L else 2500L)
        if (GlassToast.current?.id == msg.id) GlassToast.current = null
    }
    Box(Modifier.fillMaxSize().padding(bottom = 112.dp), contentAlignment = Alignment.BottomCenter) {
        val shape = RoundedCornerShape(50)
        val dark = isAppDarkTheme()
        Box(
            modifier = Modifier
                .shadow(8.dp, shape)
                .clip(shape)
                .background(
                    if (glass) {
                        if (dark) Color(0xFF2A2A2A).copy(alpha = 0.72f) else Color.White.copy(alpha = 0.72f)
                    } else {
                        MiuixTheme.colorScheme.surfaceContainer
                    },
                )
                .border(
                    1.dp,
                    if (dark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f),
                    shape,
                )
                .padding(horizontal = 18.dp, vertical = 10.dp),
        ) {
            Text(text = msg.text, fontSize = 14.sp, color = MiuixTheme.colorScheme.onSurface)
        }
    }
}

/** 悬浮筛选胶囊行（§6.10）：高 36dp 全圆角，选中主色白字，未选中玻璃面 + 1dp 细描边。 */
@Composable
fun CapsuleRow(
    labels: List<String>,
    selectedIndex: Int,
    glass: Boolean,
    modifier: Modifier = Modifier,
    onSelect: (Int) -> Unit,
) {
    val dark = isAppDarkTheme()
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        labels.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            val shape = RoundedCornerShape(50)
            Box(
                modifier = Modifier
                    .height(36.dp)
                    .clip(shape)
                    .background(
                        when {
                            selected -> MiuixTheme.colorScheme.primary
                            glass && dark -> Color(0xFF2A2A2A).copy(alpha = 0.72f)
                            glass -> Color.White.copy(alpha = 0.72f)
                            else -> MiuixTheme.colorScheme.surfaceContainer
                        },
                    )
                    .then(
                        if (selected) Modifier else Modifier.border(
                            1.dp,
                            if (dark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f),
                            shape,
                        ),
                    )
                    .clickable { onSelect(index) }
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    fontSize = 13.sp,
                    color = if (selected) Color.White else MiuixTheme.colorScheme.onSurface,
                )
            }
            if (index != labels.lastIndex) Spacer(Modifier.width(8.dp))
        }
    }
}

/** 回到顶部钮：44dp 玻璃圆钮 + 细描边。 */
@Composable
fun BackToTopButton(glass: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val dark = isAppDarkTheme()
    Box(
        modifier = modifier
            .size(44.dp)
            .shadow(6.dp, CircleShape)
            .clip(CircleShape)
            .background(
                when {
                    glass && dark -> Color(0xFF2A2A2A).copy(alpha = 0.72f)
                    glass -> Color.White.copy(alpha = 0.72f)
                    else -> MiuixTheme.colorScheme.surfaceContainer
                },
            )
            .border(
                1.dp,
                if (dark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f),
                CircleShape,
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = "↑", fontSize = 18.sp, color = MiuixTheme.colorScheme.onSurface)
    }
}
