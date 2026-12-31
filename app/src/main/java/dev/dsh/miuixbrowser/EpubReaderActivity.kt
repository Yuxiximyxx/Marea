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
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.lifecycleScope
import io.legado.app.help.MareaReplaceRules
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import androidx.webkit.WebViewAssetLoader
import org.json.JSONObject
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController
import java.io.ByteArrayInputStream

/**
 * epub 引擎路由（v1.13.0）：epub 默认 foliate-js、设置可切 Legado 兜底；
 * MOBI/AZW3/FB2/CBZ 只有 foliate 能开，恒走 foliate；txt 恒走 Legado。
 */
object EpubRouting {
    private val EBOOK_EXTS = listOf(".epub", ".mobi", ".azw", ".azw3", ".fb2", ".fbz", ".cbz")
    val PICKER_TYPES = arrayOf(
        "text/plain",
        "application/epub+zip",
        "application/x-mobipocket-ebook",
        "application/vnd.amazon.ebook",
        "application/x-fictionbook+xml",
        "application/vnd.comicbook+zip",
    )

    fun isEbook(name: String?, mime: String?): Boolean {
        val n = name?.lowercase().orEmpty()
        if (EBOOK_EXTS.any { n.endsWith(it) }) return true
        return mime in setOf(
            "application/epub+zip",
            "application/x-mobipocket-ebook",
            "application/vnd.amazon.ebook",
            "application/x-fictionbook+xml",
            "application/vnd.comicbook+zip",
        )
    }

    fun isTxt(name: String?, mime: String?): Boolean =
        name?.endsWith(".txt", true) == true || mime == "text/plain"

    fun isReadable(name: String?, mime: String?): Boolean = isTxt(name, mime) || isEbook(name, mime)

    /** 按设置与格式选阅读器 Intent；调用方只管 startActivity。 */
    fun intentFor(context: Context, uri: Uri, name: String?, space: Int): Intent {
        val epubLike = isEbook(name, null)
        val onlyFoliate = epubLike && name?.endsWith(".epub", true) != true
        return if (epubLike && (onlyFoliate || readEpubEngine(context) == EPUB_ENGINE_FOLIATE)) {
            EpubReaderActivity.intent(context, uri, name, space)
        } else {
            LegadoReaderHostActivity.intent(context, uri, name, space)
        }
    }
}

private data class TocEntry(val label: String, val href: String, val depth: Int)

/**
 * foliate-js epub 阅读页（v1.13.0）：WebView 只加载 appassets 壳页，
 * 书籍字节经 AssetLoader 路径映射从 content:// 流入，不落明文目录；
 * 书内脚本被 CSP + iframe sandbox 双封，JS 桥只传目录/进度/翻页。
 * 打开失败时 epub 自动回退 Legado，其余格式报错退出。
 */
class EpubReaderActivity : ComponentActivity() {

    companion object {
        private const val EXTRA_URI = "epub_reader_uri"
        private const val EXTRA_NAME = "epub_reader_name"
        private const val EXTRA_SPACE = "epub_reader_space"
        // v1.13.2 书架路由（legado 侧 MareaEpubRouting 按同名键传入）
        private const val EXTRA_BOOK_URL = "epub_reader_book_url"
        private const val EXTRA_TITLE = "epub_reader_title"
        private const val EXTRA_INITIAL_FRACTION = "epub_reader_initial_fraction"

        fun intent(context: Context, uri: Uri, name: String?, space: Int): Intent =
            Intent(context, EpubReaderActivity::class.java).apply {
                putExtra(EXTRA_URI, uri.toString())
                if (!name.isNullOrBlank()) putExtra(EXTRA_NAME, name)
                putExtra(EXTRA_SPACE, space)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
    }

    private var webView: WebView? = null
    private var bookUri: Uri? = null
    private var bookName: String = "book.epub"
    private var space: Int = 0
    private var fellBack = false
    // v1.13.2：书架来的书带 Legado bookUrl，进度与书架互通
    private var legadoBookUrl: String? = null
    private var initialFraction: Float = -1f
    private var lastFraction: Double = -1.0
    private var lastTocLabel: String = ""
    private var lastSyncAt: Long = 0L

    private val titleState = mutableStateOf("")
    private val chromeState = mutableStateOf(true)
    private val loadingState = mutableStateOf(true)
    private val fractionState = mutableFloatStateOf(0f)
    private val tocState = mutableStateListOf<TocEntry>()
    // 替换净化（v1.13.1）：默认跟随 Legado 规则启用状态（开关默认开，
    // 只跑已启用规则）；用户关掉后记住选择。
    private val purifyState = mutableStateOf(true)
    private var shellReady = false
    private var opened = false
    private var rulesJson: String? = null
    private var rulesTitle: String = ""

    private fun progressPrefs() = getSharedPreferences(
        if (space == 1) "epub_progress_private" else "epub_progress",
        Context.MODE_PRIVATE,
    )

    /** 进度键：书架书用 Legado bookUrl（文件位置变了也不丢），其余用 uri。 */
    private fun progressKey(): String = legadoBookUrl ?: bookUri.toString()

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        contentResolver.query(
            uri,
            arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),
            null, null, null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0)?.takeIf { it.isNotBlank() } else null
        }
    }.getOrNull()

    /** foliate 进度回写书架（节流 2 秒，退出时强制一次）。 */
    private fun syncProgressToBookshelf(force: Boolean = false) {
        val bookUrl = legadoBookUrl ?: return
        if (lastFraction < 0) return
        val now = System.currentTimeMillis()
        if (!force && now - lastSyncAt < 2000L) return
        lastSyncAt = now
        val fraction = lastFraction
        val label = lastTocLabel
        lifecycleScope.launch(Dispatchers.IO) {
            io.legado.app.help.MareaEpubRouting.syncProgress(bookUrl, fraction, label)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Diag.init(this)
        CrashCapture.install(this)
        enableEdgeToEdge()
        val uri = intent?.getStringExtra(EXTRA_URI)?.let { runCatching { Uri.parse(it) }.getOrNull() }
            ?: intent?.data
        if (uri == null) {
            finish()
            return
        }
        bookUri = uri
        space = intent?.getIntExtra(EXTRA_SPACE, 0) ?: 0
        legadoBookUrl = intent?.getStringExtra(EXTRA_BOOK_URL)?.takeIf { it.isNotBlank() }
        initialFraction = intent?.getFloatExtra(EXTRA_INITIAL_FRACTION, -1f) ?: -1f
        bookName = intent?.getStringExtra(EXTRA_NAME)?.takeIf { it.isNotBlank() }
            ?: queryDisplayName(uri)
            ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
            ?: "book.epub"
        // 外部 VIEW（文件管理器「打开方式」，v1.13.2）：文件名没扩展名时
        // 按 MIME 补上，foliate 靠扩展名判格式；epub 且引擎设置为 Legado
        // 时转交 Legado 宿主，与书架/浏览器内路由口径一致。
        if (!EpubRouting.isEbook(bookName, null)) {
            val ext = when (intent?.type?.lowercase()) {
                "application/epub+zip" -> ".epub"
                "application/x-mobipocket-ebook" -> ".mobi"
                "application/vnd.amazon.ebook" -> ".azw3"
                "application/x-fictionbook+xml" -> ".fb2"
                "application/vnd.comicbook+zip", "application/x-cbz" -> ".cbz"
                else -> null
            }
            if (ext != null) bookName += ext
        }
        if (legadoBookUrl == null && bookName.endsWith(".epub", true) &&
            readEpubEngine(this) == EPUB_ENGINE_LEGADO
        ) {
            Diag.log("epub-reader: external view routed to legado by engine setting")
            runCatching {
                startActivity(LegadoReaderHostActivity.intent(this, uri, bookName, space))
            }
            finish()
            return
        }
        titleState.value = intent?.getStringExtra(EXTRA_TITLE)?.takeIf { it.isNotBlank() }
            ?: bookName.substringBeforeLast('.')
        purifyState.value = getSharedPreferences("mafari_settings", Context.MODE_PRIVATE)
            .getBoolean("epub_purify", true)
        loadPurifyRules(titleState.value)
        Diag.log("epub-reader: create name=$bookName space=$space")

        setContent {
            val dark = isSystemInDarkTheme()
            val controller = remember { ThemeController(ColorSchemeMode.System) }
            MiuixTheme(controller = controller) {
                EpubReaderScreen(dark = dark)
            }
        }
    }

    override fun onPause() {
        super.onPause()
        syncProgressToBookshelf(force = true)
    }

    override fun onDestroy() {
        webView?.destroy()
        webView = null
        super.onDestroy()
    }

    private fun js(script: String) {
        webView?.post { webView?.evaluateJavascript(script, null) }
    }

    /**
     * 从 Legado 同一份 Room 库读已启用的正文替换规则（scope 匹配口径与
     * ContentProcessor 一致：书名/来源命中 scope、excludeScope 排除）。
     * 首次在 shell-ready 前备好随 open 传入；书名元数据出来后按真书名
     * 再查一次，规则集变了就推送壳页重载当前章。
     */
    private fun loadPurifyRules(title: String) {
        if (title.isBlank() || title == rulesTitle) return
        rulesTitle = title
        lifecycleScope.launch {
            val json = withContext(Dispatchers.IO) {
                runCatching {
                    val rules = MareaReplaceRules
                        .enabledContentRules(title, bookUri?.toString().orEmpty())
                    JSONArray().apply {
                        rules.forEach { rule ->
                            put(
                                JSONObject()
                                    .put("pattern", rule[0])
                                    .put("replacement", rule[1])
                                    .put("isRegex", rule[2]),
                            )
                        }
                    }.toString()
                }.onFailure { Diag.log("epub-reader: load replace rules failed: $it") }
                    .getOrDefault("[]")
            }
            val changed = json != rulesJson
            rulesJson = json
            Diag.log("epub-reader: purify rules loaded title=$title changed=$changed")
            if (!opened) maybeOpen()
            else if (changed) {
                js("window.MareaEpub.setPurify(${purifyState.value}, $json)")
            }
        }
    }

    private fun maybeOpen() {
        if (!shellReady || opened || rulesJson == null) return
        opened = true
        val cfi = progressPrefs().getString(progressKey(), "")
            ?.takeIf { it.isNotBlank() }
            // 旧版按 uri 存的进度兜底读一次
            ?: progressPrefs().getString(bookUri.toString(), "") ?: ""
        val font = getSharedPreferences("mafari_settings", Context.MODE_PRIVATE)
            .getInt("epub_font_size", 18)
        val dark = resources.configuration.uiMode and
            android.content.res.Configuration.UI_MODE_NIGHT_MASK ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        js(
            "window.MareaEpub.open(" +
                "${JSONObject.quote(bookName)}, ${JSONObject.quote(cfi)}, " +
                "$font, $dark, $rulesJson, ${purifyState.value}, $initialFraction)",
        )
    }

    override fun onResume() {
        super.onResume()
        // 从规则管理页回来后刷新规则集（强制重查当前书名）
        if (opened) {
            val title = rulesTitle
            rulesTitle = ""
            loadPurifyRules(title)
        }
    }

    private fun fallbackToLegado(reason: String) {
        if (fellBack) return
        fellBack = true
        Diag.log("epub-reader: fallback to legado: $reason")
        val uri = bookUri ?: run { finish(); return }
        if (bookName.endsWith(".epub", true)) {
            Toast.makeText(this, "epub 引擎打开失败，已回退 Legado", Toast.LENGTH_LONG).show()
            runCatching {
                startActivity(LegadoReaderHostActivity.intent(this, uri, bookName, space))
            }
        } else {
            Toast.makeText(this, "打开失败：$reason", Toast.LENGTH_LONG).show()
        }
        finish()
    }

    inner class Bridge {
        @JavascriptInterface
        fun onEvent(json: String) {
            val obj = runCatching { JSONObject(json) }.getOrNull() ?: return
            runOnUiThread {
                when (obj.optString("type")) {
                    "shell-ready" -> {
                        shellReady = true
                        maybeOpen()
                    }
                    "purify-skipped" -> Diag.log(
                        "epub-reader: purify skipped ${obj.optInt("count")} rules " +
                            "(@js: or invalid regex)",
                    )
                    "ready" -> {
                        loadingState.value = false
                        obj.optString("title").takeIf { it.isNotBlank() }?.let { titleState.value = it }
                        val toc = obj.optJSONArray("toc")
                        tocState.clear()
                        if (toc != null) {
                            for (i in 0 until toc.length()) {
                                val item = toc.optJSONObject(i) ?: continue
                                tocState.add(
                                    TocEntry(
                                        item.optString("label"),
                                        item.optString("href"),
                                        item.optInt("depth"),
                                    ),
                                )
                            }
                        }
                        Diag.log("epub-reader: ready toc=${tocState.size}")
                        loadPurifyRules(titleState.value)
                    }
                    "relocate" -> {
                        val fraction = obj.optDouble("fraction", 0.0)
                        fractionState.floatValue = fraction.toFloat()
                        lastFraction = fraction
                        obj.optString("tocLabel").takeIf { it.isNotBlank() }
                            ?.let { lastTocLabel = it }
                        val cfi = obj.optString("cfi")
                        if (cfi.isNotBlank()) {
                            progressPrefs().edit().putString(progressKey(), cfi).apply()
                        }
                        syncProgressToBookshelf()
                    }
                    "tap-center" -> chromeState.value = !chromeState.value
                    "error" -> fallbackToLegado(obj.optString("message", "unknown"))
                }
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createWebView(context: Context): WebView {
        val assetLoader = WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(context))
            .addPathHandler("/book/") { _ ->
                val stream = bookUri?.let {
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
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = false
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
            addJavascriptInterface(Bridge(), "AndroidEpub")
            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(
                    view: WebView,
                    request: WebResourceRequest,
                ): WebResourceResponse {
                    // 只放行 appassets 本域，其余一律断网（书内远程资源不加载）
                    assetLoader.shouldInterceptRequest(request.url)?.let { return it }
                    return WebResourceResponse(
                        "text/plain", "utf-8", 403, "Blocked",
                        emptyMap(), ByteArrayInputStream(ByteArray(0)),
                    )
                }
            }
            loadUrl("https://appassets.androidplatform.net/assets/foliate/reader.html")
        }
    }

    @Composable
    private fun EpubReaderScreen(dark: Boolean) {
        var showToc by remember { mutableStateOf(false) }
        var fontSize by remember {
            mutableIntStateOf(
                getSharedPreferences("mafari_settings", Context.MODE_PRIVATE)
                    .getInt("epub_font_size", 18),
            )
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(MiuixTheme.colorScheme.surface),
        ) {
            AndroidView(
                factory = { ctx -> createWebView(ctx).also { webView = it } },
                modifier = Modifier.fillMaxSize(),
            )
            if (loadingState.value) {
                Text(
                    text = "正在打开…",
                    fontSize = 15.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
            if (chromeState.value) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .background(MiuixTheme.colorScheme.surface.copy(alpha = 0.92f))
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "返回",
                        fontSize = 15.sp,
                        color = MiuixTheme.colorScheme.primary,
                        modifier = Modifier.clickable { finish() },
                    )
                    Spacer(Modifier.width(14.dp))
                    Text(
                        text = titleState.value,
                        fontSize = 16.sp,
                        color = MiuixTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "净化",
                        fontSize = 15.sp,
                        color = if (purifyState.value) {
                            MiuixTheme.colorScheme.primary
                        } else {
                            MiuixTheme.colorScheme.onSurfaceVariantSummary
                        },
                        modifier = Modifier.clickable {
                            purifyState.value = !purifyState.value
                            getSharedPreferences("mafari_settings", Context.MODE_PRIVATE)
                                .edit().putBoolean("epub_purify", purifyState.value).apply()
                            js("window.MareaEpub.setPurify(${purifyState.value})")
                        },
                    )
                    Spacer(Modifier.width(14.dp))
                    Text(
                        text = "规则",
                        fontSize = 15.sp,
                        color = MiuixTheme.colorScheme.primary,
                        modifier = Modifier.clickable {
                            runCatching {
                                startActivity(
                                    LegadoReaderHostActivity.rulesIntent(
                                        this@EpubReaderActivity, space,
                                    ),
                                )
                            }
                        },
                    )
                    Spacer(Modifier.width(14.dp))
                    if (tocState.isNotEmpty()) {
                        Text(
                            text = "目录",
                            fontSize = 15.sp,
                            color = MiuixTheme.colorScheme.primary,
                            modifier = Modifier.clickable { showToc = true },
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(MiuixTheme.colorScheme.surface.copy(alpha = 0.92f))
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "上一页",
                        fontSize = 15.sp,
                        color = MiuixTheme.colorScheme.primary,
                        modifier = Modifier.clickable { js("window.MareaEpub.prev()") },
                    )
                    Spacer(Modifier.width(16.dp))
                    Text(
                        text = "${(fractionState.floatValue * 100).toInt()}%",
                        fontSize = 14.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "A-",
                        fontSize = 15.sp,
                        color = MiuixTheme.colorScheme.primary,
                        modifier = Modifier.clickable {
                            fontSize = (fontSize - 1).coerceAtLeast(13)
                            saveFont(fontSize)
                            js("window.MareaEpub.setFontSize($fontSize)")
                        },
                    )
                    Spacer(Modifier.width(16.dp))
                    Text(
                        text = "A+",
                        fontSize = 15.sp,
                        color = MiuixTheme.colorScheme.primary,
                        modifier = Modifier.clickable {
                            fontSize = (fontSize + 1).coerceAtMost(28)
                            saveFont(fontSize)
                            js("window.MareaEpub.setFontSize($fontSize)")
                        },
                    )
                    Spacer(Modifier.width(16.dp))
                    Text(
                        text = "下一页",
                        fontSize = 15.sp,
                        color = MiuixTheme.colorScheme.primary,
                        modifier = Modifier.clickable { js("window.MareaEpub.next()") },
                    )
                }
            }
            if (showToc) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MiuixTheme.colorScheme.surface)
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "目录",
                            fontSize = 18.sp,
                            color = MiuixTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "关闭",
                            fontSize = 15.sp,
                            color = MiuixTheme.colorScheme.primary,
                            modifier = Modifier.clickable { showToc = false },
                        )
                    }
                    LazyColumn(Modifier.fillMaxSize()) {
                        items(tocState) { entry ->
                            Text(
                                text = entry.label,
                                fontSize = 15.sp,
                                color = MiuixTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showToc = false
                                        js(
                                            "window.MareaEpub.goToHref(" +
                                                "${JSONObject.quote(entry.href)})",
                                        )
                                    }
                                    .padding(
                                        start = (entry.depth * 16).dp,
                                        top = 10.dp,
                                        bottom = 10.dp,
                                    ),
                            )
                        }
                    }
                }
            }
        }
    }

    private fun saveFont(size: Int) {
        getSharedPreferences("mafari_settings", Context.MODE_PRIVATE)
            .edit().putInt("epub_font_size", size).apply()
    }
}
