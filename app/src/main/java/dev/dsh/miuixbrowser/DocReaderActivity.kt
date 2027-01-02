package dev.dsh.miuixbrowser

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import androidx.webkit.WebViewAssetLoader
import dev.dsh.glasskit.LocalMareaBlurMode
import dev.dsh.glasskit.ProvideMareaBlurMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONObject
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.SliderDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.glass.ChevronBackward
import top.yukonga.miuix.kmp.icon.glass.ChevronForward
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController
import java.io.ByteArrayInputStream

/**
 * doc/docx 查看页（v1.14.0）：docx 走 docx-preview 离线渲染，
 * 旧版 .doc 文本提取兜底。界面与 epub 阅读页统一：沉浸全屏、
 * 菜单默认隐藏、点按正文切换玻璃顶栏/底栏、页脚标题+百分比。
 * WebView 只加载 appassets 壳页，文档字节经 AssetLoader 流入，
 * 其余请求一律拦截断网。
 */
class DocReaderActivity : ComponentActivity() {

    companion object {
        // extra 键与 EpubReaderActivity 一致，书架路由桥可共用
        private const val EXTRA_URI = "epub_reader_uri"
        private const val EXTRA_NAME = "epub_reader_name"
        private const val EXTRA_SPACE = "epub_reader_space"
        private const val EXTRA_BOOK_URL = "epub_reader_book_url"
        private const val EXTRA_TITLE = "epub_reader_title"
        private const val EXTRA_INITIAL_FRACTION = "epub_reader_initial_fraction"

        fun intent(context: Context, uri: Uri, name: String?, space: Int): Intent =
            Intent(context, DocReaderActivity::class.java).apply {
                putExtra(EXTRA_URI, uri.toString())
                if (!name.isNullOrBlank()) putExtra(EXTRA_NAME, name)
                putExtra(EXTRA_SPACE, space)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
    }

    private var webView: WebView? = null
    private var docUri: Uri? = null
    private var docName: String = "document.docx"
    private var space: Int = 0
    private var legadoBookUrl: String? = null
    private var initialFraction: Float = -1f
    private var darkMode: Boolean = false
    private var insetTopDp: Int = 0
    private var insetBottomDp: Int = 0

    private val titleState = mutableStateOf("")
    private val chromeState = mutableStateOf(false)
    private val loadingState = mutableStateOf(true)
    private val fractionState = mutableFloatStateOf(0f)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val uri = intent?.getStringExtra(EXTRA_URI)?.let { runCatching { Uri.parse(it) }.getOrNull() }
            ?: intent?.data
        if (uri == null) {
            finish()
            return
        }
        docUri = uri
        space = intent?.getIntExtra(EXTRA_SPACE, 0) ?: 0
        legadoBookUrl = intent?.getStringExtra(EXTRA_BOOK_URL)?.takeIf { it.isNotBlank() }
        initialFraction = intent?.getFloatExtra(EXTRA_INITIAL_FRACTION, -1f) ?: -1f
        docName = intent?.getStringExtra(EXTRA_NAME)?.takeIf { it.isNotBlank() }
            ?: queryDisplayName(uri)
            ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
            ?: "document.docx"
        if (!EpubRouting.isDoc(docName, intent?.type)) {
            val ext = when (intent?.type?.lowercase()) {
                "application/msword" -> ".doc"
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document" -> ".docx"
                else -> null
            }
            if (ext != null) docName += ext
        }
        titleState.value = intent?.getStringExtra(EXTRA_TITLE)?.takeIf { it.isNotBlank() }
            ?: docName.substringBeforeLast('.')
        if (initialFraction in 0f..1f) fractionState.floatValue = initialFraction
        Diag.log("doc-reader: create name=$docName space=$space")

        setContent {
            val dark = isSystemInDarkTheme()
            darkMode = dark
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            val controller = remember(dark) {
                ThemeController(if (dark) ColorSchemeMode.Dark else ColorSchemeMode.Light)
            }
            ProvideMareaBlurMode {
                val blurMode = LocalMareaBlurMode.current
                CompositionLocalProvider(LocalBlurMode provides blurMode) {
                    MiuixTheme(controller = controller) {
                        DocReaderScreen(dark = dark, blurMode = blurMode)
                    }
                }
            }
        }
    }

    override fun onPause() {
        super.onPause()
        syncProgressToBookshelf()
    }

    override fun onDestroy() {
        webView?.destroy()
        webView = null
        super.onDestroy()
    }

    private fun syncProgressToBookshelf() {
        val bookUrl = legadoBookUrl ?: return
        val fraction = fractionState.floatValue.toDouble()
        lifecycleScope.launch(Dispatchers.IO) {
            io.legado.app.help.MareaEpubRouting.syncProgress(bookUrl, fraction, titleState.value)
        }
    }

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
    }.getOrNull()

    private fun js(script: String) {
        webView?.post { webView?.evaluateJavascript(script, null) }
    }

    inner class Bridge {
        @JavascriptInterface
        fun getConfig(): String = JSONObject()
            .put("dark", darkMode)
            .put("name", docName)
            .put("insetTop", insetTopDp)
            .put("insetBottom", insetBottomDp)
            .put("fraction", if (initialFraction in 0f..1f) initialFraction.toDouble() else 0.0)
            .toString()

        @JavascriptInterface
        fun toggleChrome() {
            runOnUiThread { chromeState.value = !chromeState.value }
        }

        @JavascriptInterface
        fun onProgress(fraction: Double) {
            runOnUiThread {
                fractionState.floatValue = fraction.toFloat().coerceIn(0f, 1f)
            }
        }

        @JavascriptInterface
        fun onReady() {
            runOnUiThread { loadingState.value = false }
        }

        @JavascriptInterface
        fun onError(message: String) {
            runOnUiThread {
                loadingState.value = false
                Diag.log("doc-reader error: $message")
                Toast.makeText(this@DocReaderActivity, message, Toast.LENGTH_LONG).show()
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createWebView(context: Context): WebView {
        val assetLoader = WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(context))
            .addPathHandler("/book/") { _ ->
                val stream = docUri?.let {
                    runCatching { contentResolver.openInputStream(it) }.getOrNull()
                }
                if (stream != null) {
                    WebResourceResponse("application/octet-stream", null, stream)
                } else {
                    WebResourceResponse(
                        "text/plain", "utf-8", 404, "Not Found",
                        emptyMap(), ByteArrayInputStream(ByteArray(0)),
                    )
                }
            }
            .build()
        return WebView(context).apply {
            layoutParams = android.view.ViewGroup.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
            )
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = false
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
            settings.builtInZoomControls = true
            settings.displayZoomControls = false
            runCatching { settings.isAlgorithmicDarkeningAllowed = false }
            addJavascriptInterface(Bridge(), "AndroidDoc")
            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(
                    view: WebView,
                    request: WebResourceRequest,
                ): WebResourceResponse? {
                    val scheme = request.url.scheme?.lowercase()
                    if (scheme == "about" || scheme == "blob" || scheme == "data") return null
                    assetLoader.shouldInterceptRequest(request.url)?.let { return it }
                    Diag.log("doc-reader blocked url: ${request.url}")
                    return WebResourceResponse(
                        "text/plain", "utf-8", 403, "Blocked",
                        emptyMap(), ByteArrayInputStream(ByteArray(0)),
                    )
                }

                override fun shouldOverrideUrlLoading(
                    view: WebView,
                    request: WebResourceRequest,
                ): Boolean = true
            }
            loadUrl("https://appassets.androidplatform.net/assets/docx/reader.html")
        }
    }

    @androidx.compose.runtime.Composable
    private fun DocReaderScreen(dark: Boolean, blurMode: Int) {
        val background = if (dark) Color(0xFF111114) else Color.White
        val foreground = if (dark) Color(0xFFE8E8EA) else Color(0xFF1A1A1A)
        val palette = rememberReaderGlassPalette(
            dark = dark,
            accent = MiuixTheme.colorScheme.primary,
            blurMode = blurMode,
        )
        val density = LocalDensity.current
        insetTopDp = with(density) {
            maxOf(WindowInsets.statusBars.getTop(density), WindowInsets.displayCutout.getTop(density)).toDp().value.toInt()
        }
        insetBottomDp = with(density) {
            maxOf(WindowInsets.navigationBars.getBottom(density), WindowInsets.displayCutout.getBottom(density)).toDp().value.toInt()
        }
        BackHandler(enabled = chromeState.value) { chromeState.value = false }
        Box(
            Modifier
                .fillMaxSize()
                .background(background),
        ) {
            AndroidView(
                factory = { ctx ->
                    createWebView(ctx).also {
                        webView = it
                        it.setBackgroundColor(if (dark) 0xFF111114.toInt() else 0xFFFFFFFF.toInt())
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
            if (loadingState.value) {
                Text(
                    text = "正在打开…",
                    fontSize = 15.sp,
                    color = foreground.copy(alpha = 0.7f),
                    modifier = Modifier.align(Alignment.Center),
                )
            }
            // 页脚：左标题 + 右百分比（菜单展开时隐藏，对齐 epub 阅读页）
            if (!chromeState.value) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = titleState.value,
                        fontSize = 11.sp,
                        color = foreground.copy(alpha = 0.56f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "${(fractionState.floatValue.coerceIn(0f, 1f) * 100).toInt()}%",
                        fontSize = 11.sp,
                        color = foreground.copy(alpha = 0.56f),
                    )
                }
            }
            // 菜单默认隐藏，点按正文切换（与 epub 阅读页一致）
            if (chromeState.value) {
                ReaderTopBar(
                    title = titleState.value,
                    chapter = docName,
                    palette = palette,
                    onBack = { finish() },
                    modifier = Modifier.align(Alignment.TopCenter),
                )
                DocBottomPanel(
                    fraction = fractionState.floatValue,
                    palette = palette,
                    onSeek = { f -> js("window.MareaDoc.goToFraction($f)") },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun DocBottomPanel(
        fraction: Float,
        palette: ReaderGlassPalette,
        onSeek: (Float) -> Unit,
        modifier: Modifier = Modifier,
    ) {
        val shape = RoundedCornerShape(24.dp)
        Row(
            modifier = modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .shadow(8.dp, shape)
                .clip(shape)
                .background(palette.panelBrush)
                .border(1.dp, palette.panelBorder, shape)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ReaderGlassCircleButton(
                icon = MiuixIcons.Glass.ChevronBackward,
                description = "到开头",
                palette = palette,
                onClick = { onSeek(0f) },
            )
            Slider(
                value = fraction.coerceIn(0f, 1f),
                onValueChange = onSeek,
                valueRange = 0f..1f,
                height = 24.dp,
                colors = SliderDefaults.sliderColors(
                    foregroundColor = palette.accent,
                    backgroundColor = palette.sliderTrack,
                    thumbColor = Color.White,
                ),
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "${(fraction.coerceIn(0f, 1f) * 100).toInt()}%",
                fontSize = 13.sp,
                color = palette.fg,
            )
            ReaderGlassCircleButton(
                icon = MiuixIcons.Glass.ChevronForward,
                description = "到末尾",
                palette = palette,
                onClick = { onSeek(1f) },
            )
        }
    }
}
