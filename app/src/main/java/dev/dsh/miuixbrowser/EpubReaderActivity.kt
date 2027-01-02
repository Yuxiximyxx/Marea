package dev.dsh.miuixbrowser

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import androidx.webkit.WebViewAssetLoader
import dev.dsh.glasskit.LocalMareaBlurMode
import dev.dsh.glasskit.ProvideMareaBlurMode
import io.legado.app.help.MareaReplaceRules
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController
import java.io.ByteArrayInputStream
import java.io.FileInputStream
import java.util.Locale
import kotlin.math.roundToInt

/**
 * epub 引擎路由（v1.13.0）：epub 默认 foliate-js、设置可切 Legado 兜底；
 * MOBI/AZW3/FB2/CBZ 只有 foliate 能开，恒走 foliate；txt 恒走 Legado。
 */
object EpubRouting {
    private val EBOOK_EXTS = listOf(".epub", ".mobi", ".azw", ".azw3", ".fb2", ".fbz", ".cbz")
    private val DOC_EXTS = listOf(".doc", ".docx")
    val PICKER_TYPES = arrayOf(
        "text/plain",
        "application/msword",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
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

    fun isDoc(name: String?, mime: String?): Boolean {
        val n = name?.lowercase().orEmpty()
        if (DOC_EXTS.any { n.endsWith(it) }) return true
        return mime in setOf(
            "application/msword",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        )
    }

    fun isTxt(name: String?, mime: String?): Boolean =
        name?.endsWith(".txt", true) == true || mime == "text/plain"

    fun isReadable(name: String?, mime: String?): Boolean = isTxt(name, mime) || isEbook(name, mime) || isDoc(name, mime)

    /** 按设置与格式选阅读器 Intent；调用方只管 startActivity。 */
    fun intentFor(context: Context, uri: Uri, name: String?, space: Int): Intent {
        if (isDoc(name, null)) return DocReaderActivity.intent(context, uri, name, space)
        val epubLike = isEbook(name, null)
        val onlyFoliate = epubLike && name?.endsWith(".epub", true) != true
        return if (epubLike && (onlyFoliate || readEpubEngine(context) == EPUB_ENGINE_FOLIATE)) {
            EpubReaderActivity.intent(context, uri, name, space)
        } else {
            LegadoReaderHostActivity.intent(context, uri, name, space)
        }
    }
}

private data class NoteEditRequest(
    val cfi: String,
    val quoteText: String,
    val initialNote: String,
    val initialColor: String,
    val initialStyle: String,
    val isExisting: Boolean,
)

private data class ReplaceQuickEditRequest(
    val initialPattern: String,
)

/**
 * foliate-js epub 阅读页：WebView 只加载 appassets 壳页，
 * 书籍字节经 AssetLoader 路径映射从 content:// 流入，不落明文目录；
 * 书内脚本被 CSP + iframe sandbox 双封，JS 桥只传目录/进度/翻页/高亮/TTS。
 * 打开失败时 epub 自动回退 Legado，其余格式报错退出。
 */
class EpubReaderActivity : ComponentActivity() {

    companion object {
        private const val EXTRA_URI = "epub_reader_uri"
        private const val EXTRA_NAME = "epub_reader_name"
        private const val EXTRA_SPACE = "epub_reader_space"
        private const val EXTRA_BOOK_URL = "epub_reader_book_url"
        private const val EXTRA_TITLE = "epub_reader_title"
        private const val EXTRA_INITIAL_FRACTION = "epub_reader_initial_fraction"

        private val TTS_RATES = listOf(0.8f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)
        private val TTS_SLEEP_OPTIONS = listOf(0, 15, 30, 60)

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
    private var legadoBookUrl: String? = null
    private var initialFraction: Float = -1f
    private var lastFraction: Double = -1.0
    private var lastTocLabel: String = ""
    private var lastCfi: String = ""
    private var lastSnippet: String = ""
    private var lastSyncAt: Long = 0L
    private var originalBrightness: Float = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE

    private lateinit var legadoBaseStyle: EpubBaseStyle
    private val configState = mutableStateOf(EpubReaderConfig())
    private val localFontsState = mutableStateListOf<EpubLocalFontInfo>()

    // 沉浸式系统栏让位高度（dp，对应 WebView CSS px）
    private var insetTopDp: Int = 0
    private var insetBottomDp: Int = 24
    private var insetLeftDp: Int = 0
    private var insetRightDp: Int = 0

    private val titleState = mutableStateOf("")
    // 菜单默认隐藏，点按屏幕中间唤出（对齐 Legado 阅读页）
    private val chromeState = mutableStateOf(false)
    private val loadingState = mutableStateOf(true)
    private val fractionState = mutableFloatStateOf(0f)
    private val chapterState = mutableStateOf("")
    private val canGoBackState = mutableStateOf(false)

    private val tocState = mutableStateListOf<EpubTocEntry>()
    private val bookmarksState = mutableStateListOf<EpubBookmark>()
    private val annotationsState = mutableStateListOf<EpubAnnotation>()

    private val searchResultsState = mutableStateListOf<EpubSearchResult>()
    private val searchingState = mutableStateOf(false)
    private val selectionState = mutableStateOf<EpubSelectionState?>(null)
    private val noteEditState = mutableStateOf<NoteEditRequest?>(null)
    private val replaceEditState = mutableStateOf<ReplaceQuickEditRequest?>(null)

    private val fontPickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        lifecycleScope.launch {
            val imported = withContext(Dispatchers.IO) {
                EpubFontStore.importFont(this@EpubReaderActivity, uri)
            }
            if (imported == null) {
                Toast.makeText(
                    this@EpubReaderActivity,
                    "请选择 .ttf / .otf / .woff / .woff2 字体文件",
                    Toast.LENGTH_SHORT,
                ).show()
            } else {
                refreshLocalFonts()
                updateConfig(
                    configState.value.copy(
                        fontFamily = EpubFontFamily.CUSTOM,
                        customFontFile = imported.fileName,
                        customFontName = imported.displayName,
                    ),
                    markFontExplicit = true,
                )
                Toast.makeText(
                    this@EpubReaderActivity,
                    "已应用自定义字体：${imported.displayName}",
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    private val purifyRuleCountState = mutableIntStateOf(0)
    private var shellReady = false
    private var opened = false
    private var rulesJson: String? = null
    private var rulesTitle: String = ""

    // TTS 离线朗读状态（Android 原生 TextToSpeech + foliate-js tts.js 句级高亮）
    private var ttsEngine: TextToSpeech? = null
    private var ttsInitialized = false
    private var ttsPendingText: String? = null
    private var ttsUtteranceSeq = 0
    private var ttsSleepJob: Job? = null
    private val ttsActiveState = mutableStateOf(false)
    private val ttsPlayingState = mutableStateOf(false)
    private val ttsCurrentTextState = mutableStateOf("")
    private val ttsSleepMinutesState = mutableIntStateOf(0)

    private fun progressPrefs() = getSharedPreferences(
        if (space == 1) "epub_progress_private" else "epub_progress",
        Context.MODE_PRIVATE,
    )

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
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT,
            ),
            navigationBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT,
            ),
        )
        WindowCompat.setDecorFitsSystemWindows(window, false)
        @Suppress("DEPRECATION")
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        @Suppress("DEPRECATION")
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
            window.isStatusBarContrastEnforced = false
        }
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            window.attributes.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        } else {
            window.attributes.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        originalBrightness = window.attributes.screenBrightness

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
        legadoBaseStyle = readLegadoBaseStyle()
        configState.value = EpubReaderConfig.load(this, legadoBaseStyle)
        refreshLocalFonts()
        applyWindowConfig(configState.value)

        // 加载本书书签与高亮笔记（普通 / 隐私空间隔离）
        val key = progressKey()
        bookmarksState.clear()
        bookmarksState.addAll(EpubBookDataStore.loadBookmarks(this, space, key))
        annotationsState.clear()
        annotationsState.addAll(EpubBookDataStore.loadAnnotations(this, space, key))

        loadPurifyRules(titleState.value)
        Diag.log("epub-reader: create name=$bookName space=$space")

        setContent {
            val cfg = configState.value
            val visual = remember(cfg) { cfg.resolveVisual(legadoBaseStyle) }
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !visual.dark
                    isAppearanceLightNavigationBars = !visual.dark
                }
            }
            val controller = remember(visual.dark) {
                ThemeController(if (visual.dark) ColorSchemeMode.Dark else ColorSchemeMode.Light)
            }
            ProvideMareaBlurMode {
                val blurMode = LocalMareaBlurMode.current
                CompositionLocalProvider(LocalBlurMode provides blurMode) {
                    MiuixTheme(controller = controller) {
                        EpubReaderScreen(config = cfg, visual = visual, blurMode = blurMode)
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshLocalFonts()
        if (opened) {
            val title = rulesTitle
            rulesTitle = ""
            loadPurifyRules(title)
        }
    }

    override fun onPause() {
        super.onPause()
        syncProgressToBookshelf(force = true)
    }

    override fun onDestroy() {
        stopTtsInternal()
        ttsEngine?.shutdown()
        ttsEngine = null
        runCatching {
            val lp = window.attributes
            lp.screenBrightness = originalBrightness
            window.attributes = lp
        }
        webView?.destroy()
        webView = null
        super.onDestroy()
    }

    private fun js(script: String) {
        webView?.post { webView?.evaluateJavascript(script, null) }
    }

    private fun applyWindowConfig(cfg: EpubReaderConfig) {
        runCatching {
            val lp = window.attributes
            lp.screenBrightness = if (cfg.brightnessAuto) {
                WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            } else {
                (cfg.brightness / 100f).coerceIn(0.02f, 1.0f)
            }
            window.attributes = lp
            if (cfg.keepScreenOn) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }

    private fun refreshLocalFonts() {
        val list = EpubFontStore.listFonts(this)
        localFontsState.clear()
        localFontsState.addAll(list)
    }

    private fun customFontUrlFor(cfg: EpubReaderConfig): String {
        if (cfg.fontFamily != EpubFontFamily.CUSTOM || cfg.customFontFile.isBlank()) return ""
        val f = EpubFontStore.resolveFontFile(this, cfg.customFontFile) ?: return ""
        return "/fonts/${Uri.encode(f.name)}?t=${f.lastModified()}"
    }

    private fun buildStyleJson(cfg: EpubReaderConfig, visual: EpubResolvedVisual): String =
        cfg.toJsStyleJson(
            visual = visual,
            insetTop = insetTopDp,
            insetBottom = insetBottomDp,
            insetLeft = insetLeftDp,
            insetRight = insetRightDp,
            customFontUrl = customFontUrlFor(cfg),
        )

    private fun updateConfig(next: EpubReaderConfig, markFontExplicit: Boolean = false) {
        val prev = configState.value
        val fontExplicit = markFontExplicit || prev.fontFamily != next.fontFamily
        configState.value = next
        EpubReaderConfig.save(this, next, markFontExplicit = fontExplicit)
        applyWindowConfig(next)

        val visual = next.resolveVisual(legadoBaseStyle)
        webView?.setBackgroundColor(android.graphics.Color.parseColor(visual.backgroundCss))
        js("window.MareaEpub.setStyle(${buildStyleJson(next, visual)})")

        if (prev.purifyEnabled != next.purifyEnabled) {
            js("window.MareaEpub.setPurify(${next.purifyEnabled})")
        }
        if (prev.ttsRate != next.ttsRate) {
            ttsEngine?.setSpeechRate(next.ttsRate)
        }
    }

    private fun resetTypography() {
        val cur = configState.value
        updateConfig(
            cur.copy(
                fontSize = legadoBaseStyle.fontSize.coerceIn(13, 34),
                lineHeight = legadoBaseStyle.lineHeight.toFloat().coerceIn(1.2f, 2.4f),
                paragraphSpacing = 0.4f,
                imageSpacing = 12,
                marginV = 32,
                marginH = 6,
                fontFamily = EpubFontFamily.SYSTEM,
                customFontFile = "",
                customFontName = "",
                fontWeight = 400,
                textAlign = "justify",
                columns = EpubColumnMode.AUTO,
            ),
            markFontExplicit = true,
        )
        Toast.makeText(this, "已恢复默认排版", Toast.LENGTH_SHORT).show()
    }

    private fun deleteLocalFont(info: EpubLocalFontInfo) {
        if (!EpubFontStore.deleteFont(this, info.fileName)) return
        refreshLocalFonts()
        val cur = configState.value
        if (cur.fontFamily == EpubFontFamily.CUSTOM && cur.customFontFile == info.fileName) {
            updateConfig(
                cur.copy(
                    fontFamily = EpubFontFamily.SYSTEM,
                    customFontFile = "",
                    customFontName = "",
                ),
                markFontExplicit = true,
            )
        }
        Toast.makeText(this, "已删除字体：${info.displayName}", Toast.LENGTH_SHORT).show()
    }

    private fun saveQuickReplaceRule(
        name: String,
        pattern: String,
        replacement: String,
        isRegex: Boolean,
        scopeOnlyThisBook: Boolean,
    ) {
        lifecycleScope.launch {
            val scope = if (scopeOnlyThisBook) titleState.value.trim() else ""
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    MareaReplaceRules.addQuickReplaceRule(
                        name = name,
                        pattern = pattern,
                        replacement = replacement,
                        isRegex = isRegex,
                        scope = scope,
                    )
                }
            }
            result.onSuccess {
                replaceEditState.value = null
                if (!configState.value.purifyEnabled) {
                    updateConfig(configState.value.copy(purifyEnabled = true))
                }
                rulesTitle = ""
                loadPurifyRules(titleState.value, forceApply = true)
                Toast.makeText(this@EpubReaderActivity, "已添加替换规则并即时净化", Toast.LENGTH_SHORT).show()
            }.onFailure { err ->
                Toast.makeText(
                    this@EpubReaderActivity,
                    "规则保存失败：${err.message ?: "请检查表达式"}",
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    private fun loadPurifyRules(title: String, forceApply: Boolean = false) {
        if (title.isBlank() || (!forceApply && title == rulesTitle)) return
        rulesTitle = title
        lifecycleScope.launch {
            val pair = withContext(Dispatchers.IO) {
                runCatching {
                    val rules = MareaReplaceRules
                        .enabledContentRules(title, bookUri?.toString().orEmpty())
                    val arr = JSONArray().apply {
                        rules.forEach { rule ->
                            put(
                                JSONObject()
                                    .put("pattern", rule[0])
                                    .put("replacement", rule[1])
                                    .put("isRegex", rule[2]),
                            )
                        }
                    }
                    arr.toString() to rules.size
                }.onFailure { Diag.log("epub-reader: load replace rules failed: $it") }
                    .getOrDefault("[]" to 0)
            }
            val (json, count) = pair
            val changed = json != rulesJson
            rulesJson = json
            purifyRuleCountState.intValue = count
            Diag.log("epub-reader: purify rules loaded title=$title count=$count changed=$changed force=$forceApply")
            if (!opened) maybeOpen()
            else if (changed || forceApply) {
                js("window.MareaEpub.setPurify(${configState.value.purifyEnabled}, $json)")
            }
        }
    }

    private fun maybeOpen() {
        if (!shellReady || opened || rulesJson == null) return
        opened = true
        val cfi = progressPrefs().getString(progressKey(), "")
            ?.takeIf { it.isNotBlank() }
            ?: progressPrefs().getString(bookUri.toString(), "") ?: ""
        val cfg = configState.value
        val visual = cfg.resolveVisual(legadoBaseStyle)
        val styleJson = buildStyleJson(cfg, visual)
        val annsJson = JSONArray().apply {
            annotationsState.forEach { put(it.toJsObject()) }
        }.toString()
        js(
            "window.MareaEpub.open(" +
                "${JSONObject.quote(bookName)}, ${JSONObject.quote(cfi)}, " +
                "${cfg.fontSize}, ${visual.dark}, $rulesJson, ${cfg.purifyEnabled}, " +
                "$initialFraction, $styleJson, $annsJson)",
        )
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

    private fun readLegadoBaseStyle(): EpubBaseStyle {
        val systemDark = resources.configuration.uiMode and
            android.content.res.Configuration.UI_MODE_NIGHT_MASK ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        val resolved = runCatching {
            val dark = io.legado.app.help.config.ReadStyleResolver.isNightTheme()
            val colorConfig = io.legado.app.help.config.ReadBookConfig.durConfig
            val bg = io.legado.app.help.config.ReadStyleResolver.currentBackground(colorConfig)
            val bgInt = if (bg.type == 0 && bg.value.isNotBlank()) {
                runCatching { android.graphics.Color.parseColor(bg.value) }
                    .getOrElse { if (dark) android.graphics.Color.BLACK else 0xFFEEEEEE.toInt() }
            } else {
                if (dark) android.graphics.Color.BLACK else 0xFFEEEEEE.toInt()
            }
            val fgInt = io.legado.app.help.config.ReadBookConfig.textColor
            val lineHeight = (
                io.legado.app.help.config.ReadBookConfig.lineSpacingExtra / 10.0 * 1.25
                ).coerceIn(1.2, 2.4)
            EpubBaseStyle(
                dark = dark,
                backgroundCss = String.format("#%06X", 0xFFFFFF and bgInt),
                foregroundCss = String.format("#%06X", 0xFFFFFF and fgInt),
                fontSize = io.legado.app.help.config.ReadBookConfig.textSize.coerceIn(13, 34),
                lineHeight = lineHeight,
            )
        }.getOrNull()
        if (resolved != null) return resolved
        return if (systemDark) {
            EpubBaseStyle(true, "#000000", "#ADADAD", 20, 1.6)
        } else {
            EpubBaseStyle(false, "#EEEEEE", "#3E3D3B", 20, 1.6)
        }
    }

    // --- 书签 & 高亮笔记 ---

    private fun isCurrentPageBookmarked(): Boolean {
        val cfi = lastCfi
        if (cfi.isBlank()) return false
        return bookmarksState.any { it.cfi == cfi }
    }

    private fun toggleCurrentBookmark() {
        val cfi = lastCfi
        if (cfi.isBlank()) {
            Toast.makeText(this, "页面加载中，请稍候", Toast.LENGTH_SHORT).show()
            return
        }
        val existingIdx = bookmarksState.indexOfFirst { it.cfi == cfi }
        if (existingIdx >= 0) {
            bookmarksState.removeAt(existingIdx)
            EpubBookDataStore.saveBookmarks(this, space, progressKey(), bookmarksState.toList())
            Toast.makeText(this, "已移除当前页书签", Toast.LENGTH_SHORT).show()
        } else {
            bookmarksState.add(
                0,
                EpubBookmark(
                    cfi = cfi,
                    chapter = chapterState.value.ifBlank { titleState.value },
                    snippet = lastSnippet,
                    fraction = fractionState.floatValue.coerceIn(0f, 1f),
                    createdAt = System.currentTimeMillis(),
                ),
            )
            EpubBookDataStore.saveBookmarks(this, space, progressKey(), bookmarksState.toList())
            Toast.makeText(this, "已添加书签", Toast.LENGTH_SHORT).show()
        }
    }

    private fun deleteBookmark(bm: EpubBookmark) {
        bookmarksState.removeAll { it.cfi == bm.cfi }
        EpubBookDataStore.saveBookmarks(this, space, progressKey(), bookmarksState.toList())
    }

    private fun upsertAnnotation(
        cfi: String,
        quoteText: String,
        note: String,
        colorHex: String,
        style: String,
    ) {
        val ann = EpubAnnotation(
            cfi = cfi,
            text = quoteText,
            note = note,
            color = colorHex,
            style = style,
            chapter = chapterState.value.ifBlank { titleState.value },
            createdAt = System.currentTimeMillis(),
        )
        annotationsState.removeAll { it.cfi == cfi }
        annotationsState.add(0, ann)
        EpubBookDataStore.saveAnnotations(this, space, progressKey(), annotationsState.toList())
        js("window.MareaEpub.addAnnotation(${ann.toJsObject()})")
        selectionState.value = null
    }

    private fun deleteAnnotation(cfi: String) {
        annotationsState.removeAll { it.cfi == cfi }
        EpubBookDataStore.saveAnnotations(this, space, progressKey(), annotationsState.toList())
        js("window.MareaEpub.deleteAnnotation(${JSONObject.quote(cfi)})")
    }

    private fun copyToClipboard(text: String) {
        if (text.isBlank()) return
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        cm.setPrimaryClip(ClipData.newPlainText("Marea Reader", text))
        Toast.makeText(this, "已复制到剪贴板", Toast.LENGTH_SHORT).show()
    }

    // --- 离线 TTS 语音朗读 ---

    private fun ensureTtsEngine(onReady: () -> Unit) {
        if (ttsInitialized && ttsEngine != null) {
            onReady()
            return
        }
        if (ttsEngine != null) return
        ttsEngine = TextToSpeech(this) { status ->
            runOnUiThread {
                if (status == TextToSpeech.SUCCESS) {
                    ttsInitialized = true
                    val langRes = ttsEngine?.setLanguage(Locale.getDefault())
                    if (langRes == TextToSpeech.LANG_MISSING_DATA ||
                        langRes == TextToSpeech.LANG_NOT_SUPPORTED
                    ) {
                        ttsEngine?.setLanguage(Locale.CHINESE)
                    }
                    ttsEngine?.setSpeechRate(configState.value.ttsRate)
                    ttsEngine?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) = Unit
                        override fun onDone(utteranceId: String?) {
                            runOnUiThread {
                                if (ttsActiveState.value && ttsPlayingState.value) {
                                    js("window.MareaEpub.ttsNext()")
                                }
                            }
                        }
                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            runOnUiThread {
                                if (ttsActiveState.value && ttsPlayingState.value) {
                                    js("window.MareaEpub.ttsNext()")
                                }
                            }
                        }
                    })
                    onReady()
                    ttsPendingText?.let { pending ->
                        ttsPendingText = null
                        speakNow(pending)
                    }
                } else {
                    Toast.makeText(this, "系统语音引擎初始化失败", Toast.LENGTH_SHORT).show()
                    stopTtsInternal()
                }
            }
        }
    }

    private fun speakNow(text: String) {
        ttsCurrentTextState.value = text
        if (!ttsInitialized || ttsEngine == null) {
            ttsPendingText = text
            return
        }
        val uid = "marea_tts_${++ttsUtteranceSeq}"
        ttsEngine?.setSpeechRate(configState.value.ttsRate)
        ttsEngine?.speak(text, TextToSpeech.QUEUE_FLUSH, null, uid)
    }

    private fun startTts() {
        ttsActiveState.value = true
        ttsPlayingState.value = true
        chromeState.value = false
        ensureTtsEngine {
            if (ttsActiveState.value && ttsPlayingState.value) {
                js("window.MareaEpub.ttsStart()")
            }
        }
    }

    private fun toggleTtsPlayPause() {
        if (!ttsActiveState.value) {
            startTts()
            return
        }
        if (ttsPlayingState.value) {
            ttsPlayingState.value = false
            ttsEngine?.stop()
        } else {
            ttsPlayingState.value = true
            val cur = ttsCurrentTextState.value
            if (cur.isNotBlank()) speakNow(cur)
            else js("window.MareaEpub.ttsNext()")
        }
    }

    private fun cycleTtsRate() {
        val cur = configState.value.ttsRate
        val idx = TTS_RATES.indexOfFirst { kotlin.math.abs(it - cur) < 0.05f }
        val next = TTS_RATES[(idx + 1) % TTS_RATES.size]
        updateConfig(configState.value.copy(ttsRate = next))
    }

    private fun cycleTtsSleepTimer() {
        val cur = ttsSleepMinutesState.intValue
        val idx = TTS_SLEEP_OPTIONS.indexOf(cur)
        val next = TTS_SLEEP_OPTIONS[(idx + 1) % TTS_SLEEP_OPTIONS.size]
        ttsSleepMinutesState.intValue = next
        ttsSleepJob?.cancel()
        if (next > 0) {
            Toast.makeText(this, "已设 ${next} 分钟后停止朗读", Toast.LENGTH_SHORT).show()
            ttsSleepJob = lifecycleScope.launch {
                delay(next * 60_000L)
                stopTtsInternal()
                Toast.makeText(this@EpubReaderActivity, "定时朗读已结束", Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(this, "已取消定时关闭", Toast.LENGTH_SHORT).show()
        }
    }

    private fun stopTtsInternal() {
        ttsSleepJob?.cancel()
        ttsSleepJob = null
        ttsSleepMinutesState.intValue = 0
        ttsActiveState.value = false
        ttsPlayingState.value = false
        ttsCurrentTextState.value = ""
        ttsPendingText = null
        runCatching { ttsEngine?.stop() }
        js("window.MareaEpub.ttsStop()")
    }

    // --- JS 桥 ---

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
                                    EpubTocEntry(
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
                        canGoBackState.value = obj.optBoolean("canGoBack", false)
                        obj.optString("tocLabel").takeIf { it.isNotBlank() }?.let {
                            lastTocLabel = it
                            chapterState.value = it
                        }
                        obj.optString("snippet").takeIf { it.isNotBlank() }?.let {
                            lastSnippet = it
                        }
                        val cfi = obj.optString("cfi")
                        if (cfi.isNotBlank()) {
                            lastCfi = cfi
                            progressPrefs().edit().putString(progressKey(), cfi).apply()
                        }
                        syncProgressToBookshelf()
                    }
                    "tap-center" -> {
                        if (selectionState.value != null) {
                            js("window.MareaEpub.clearSelection()")
                        } else {
                            chromeState.value = !chromeState.value
                        }
                    }
                    "selection-changed" -> {
                        if (obj.optBoolean("active", false)) {
                            val cfi = obj.optString("cfi")
                            val text = obj.optString("text")
                            val rawText = obj.optString("rawText").ifBlank { text }
                            if (cfi.isNotBlank() && text.isNotBlank()) {
                                chromeState.value = false
                                selectionState.value = EpubSelectionState(
                                    cfi = cfi,
                                    text = text,
                                    rawText = rawText,
                                    x = obj.optDouble("x", 0.5).toFloat(),
                                    y = obj.optDouble("y", 0.5).toFloat(),
                                )
                            }
                        } else {
                            selectionState.value = null
                        }
                    }
                    "annotation-tap" -> {
                        val cfi = obj.optString("cfi")
                        val existing = annotationsState.firstOrNull { it.cfi == cfi }
                        if (existing != null) {
                            chromeState.value = false
                            noteEditState.value = NoteEditRequest(
                                cfi = existing.cfi,
                                quoteText = existing.text,
                                initialNote = existing.note,
                                initialColor = existing.color,
                                initialStyle = existing.style,
                                isExisting = true,
                            )
                        }
                    }
                    "search-results" -> {
                        searchingState.value = false
                        searchResultsState.clear()
                        val arr = obj.optJSONArray("results")
                        if (arr != null) {
                            for (i in 0 until arr.length()) {
                                val it = arr.optJSONObject(i) ?: continue
                                searchResultsState.add(
                                    EpubSearchResult(
                                        cfi = it.optString("cfi"),
                                        label = it.optString("label"),
                                        pre = it.optString("pre"),
                                        match = it.optString("match"),
                                        post = it.optString("post"),
                                    ),
                                )
                            }
                        }
                    }
                    "search-none" -> {
                        searchingState.value = false
                        Toast.makeText(
                            this@EpubReaderActivity, "未找到匹配内容", Toast.LENGTH_SHORT,
                        ).show()
                    }
                    "tts-utterance" -> {
                        val text = obj.optString("text")
                        if (text.isNotBlank() && ttsActiveState.value && ttsPlayingState.value) {
                            speakNow(text)
                        }
                    }
                    "tts-ended" -> {
                        stopTtsInternal()
                        Toast.makeText(this@EpubReaderActivity, "朗读已到达末尾", Toast.LENGTH_SHORT).show()
                    }
                    "tts-boundary" -> {
                        Toast.makeText(this@EpubReaderActivity, "已是本章开头", Toast.LENGTH_SHORT).show()
                    }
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
            .addPathHandler("/fonts/") { path ->
                val cleanName = runCatching { Uri.decode(path.substringBefore('?')) }
                    .getOrDefault(path.substringBefore('?'))
                val fontFile = EpubFontStore.resolveFontFile(context, cleanName)
                if (fontFile != null) {
                    runCatching {
                        WebResourceResponse(
                            EpubFontStore.mimeTypeFor(fontFile.name),
                            null,
                            200,
                            "OK",
                            mapOf("Cache-Control" to "no-cache"),
                            FileInputStream(fontFile),
                        )
                    }.getOrNull()
                } else {
                    null
                } ?: WebResourceResponse(
                    "text/plain", "utf-8", 404, "Not Found",
                    emptyMap(), ByteArrayInputStream(ByteArray(0)),
                )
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
            runCatching { settings.isAlgorithmicDarkeningAllowed = false }
            addJavascriptInterface(Bridge(), "AndroidEpub")
            webChromeClient = object : android.webkit.WebChromeClient() {
                override fun onConsoleMessage(msg: android.webkit.ConsoleMessage): Boolean {
                    Diag.log(
                        "epub-reader console ${msg.messageLevel()}: " +
                            "${msg.message()} @${msg.sourceId()}:${msg.lineNumber()}",
                    )
                    return true
                }
            }
            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(
                    view: WebView,
                    request: WebResourceRequest,
                ): WebResourceResponse? {
                    val scheme = request.url.scheme?.lowercase()
                    if (scheme == "about" || scheme == "blob" || scheme == "data") {
                        return null
                    }
                    assetLoader.shouldInterceptRequest(request.url)?.let { return it }
                    Diag.log("epub-reader blocked url: ${request.url}")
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
    private fun EpubReaderScreen(
        config: EpubReaderConfig,
        visual: EpubResolvedVisual,
        blurMode: Int,
    ) {
        var showNavSheet by remember { mutableStateOf(false) }
        var navInitialTab by remember { mutableIntStateOf(0) }
        var showSearch by remember { mutableStateOf(false) }
        var showSettings by remember { mutableStateOf(false) }
        var showProgressJump by remember { mutableStateOf(false) }
        var searchQuery by remember { mutableStateOf("") }

        val selection = selectionState.value
        val noteEdit = noteEditState.value
        val replaceEdit = replaceEditState.value
        val palette = rememberReaderGlassPalette(
            dark = visual.dark,
            accent = visual.accent,
            blurMode = blurMode,
        )

        // 采样系统状态栏 / 导航栏 / 刘海尺寸，经 CSS inset 传给 foliate-js：
        // WebView 保持全屏铺满（系统栏背景延伸），由排版引擎内部做内容让位。
        val density = LocalDensity.current
        val statusTopDp = with(density) {
            maxOf(
                WindowInsets.statusBars.getTop(density),
                WindowInsets.displayCutout.getTop(density),
            ).toDp().value.roundToInt()
        }
        val navBottomDp = with(density) {
            maxOf(
                WindowInsets.navigationBars.getBottom(density),
                WindowInsets.displayCutout.getBottom(density),
            ).toDp().value.roundToInt()
        }
        val cutoutLeftDp = with(density) {
            WindowInsets.displayCutout.getLeft(density, LayoutDirection.Ltr).toDp().value.roundToInt()
        }
        val cutoutRightDp = with(density) {
            WindowInsets.displayCutout.getRight(density, LayoutDirection.Ltr).toDp().value.roundToInt()
        }
        // 页脚（11sp + 上下 padding）预留 24dp，避免正文贴到页脚或导航栏
        val effectiveBottomInsetDp = navBottomDp + 24

        LaunchedEffect(statusTopDp, effectiveBottomInsetDp, cutoutLeftDp, cutoutRightDp) {
            val changed = insetTopDp != statusTopDp ||
                insetBottomDp != effectiveBottomInsetDp ||
                insetLeftDp != cutoutLeftDp ||
                insetRightDp != cutoutRightDp
            insetTopDp = statusTopDp
            insetBottomDp = effectiveBottomInsetDp
            insetLeftDp = cutoutLeftDp
            insetRightDp = cutoutRightDp
            if (changed && opened) {
                val curCfg = configState.value
                val curVis = curCfg.resolveVisual(legadoBaseStyle)
                js("window.MareaEpub.setStyle(${buildStyleJson(curCfg, curVis)})")
            }
        }

        val anyOverlay = showNavSheet || showSearch || showSettings || showProgressJump ||
            noteEdit != null || replaceEdit != null || selection != null || chromeState.value

        BackHandler(enabled = anyOverlay) {
            when {
                replaceEdit != null -> replaceEditState.value = null
                noteEdit != null -> noteEditState.value = null
                selection != null -> js("window.MareaEpub.clearSelection()")
                showProgressJump -> showProgressJump = false
                showSearch -> showSearch = false
                showSettings -> showSettings = false
                showNavSheet -> showNavSheet = false
                else -> chromeState.value = false
            }
        }

        Box(
            Modifier
                .fillMaxSize()
                .background(visual.background),
        ) {
            // 1. foliate-js WebView 正文层（全屏铺满，系统栏背景自然延伸，内容由 inset 让位）
            AndroidView(
                factory = { ctx ->
                    createWebView(ctx).also {
                        webView = it
                        it.setBackgroundColor(android.graphics.Color.parseColor(visual.backgroundCss))
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )

            // 1b. 滚动模式下在状态栏与底部导航/页脚区叠加同底色柔和渐变遮罩，
            //     既让正文背景完全沉浸延伸到系统栏，又防止滚动文字与系统时间/页脚重叠难辨
            if (config.pageAnim == EpubPageAnim.SCROLL) {
                if (statusTopDp > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .height((statusTopDp + 12).dp)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        visual.background.copy(alpha = 0.94f),
                                        visual.background.copy(alpha = 0.72f),
                                        Color.Transparent,
                                    ),
                                ),
                            ),
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height((navBottomDp + 38).dp)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    visual.background.copy(alpha = 0.78f),
                                    visual.background.copy(alpha = 0.96f),
                                ),
                            ),
                        ),
                )
            }

            // 2. 护眼暖色滤镜（对齐 Legado EyeProtection）
            if (config.eyeProtection) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color(0x24FFC46B)),
                )
            }

            if (loadingState.value) {
                Text(
                    text = "正在打开…",
                    fontSize = 15.sp,
                    color = visual.foreground.copy(alpha = 0.7f),
                    modifier = Modifier.align(Alignment.Center),
                )
            }

            // 3. 浮层/菜单展开时，点击正文空白处收起（不穿透翻页）
            val dismissScrimActive = (chromeState.value || showSearch || showSettings ||
                showProgressJump || noteEdit != null || replaceEdit != null) && !showNavSheet
            if (dismissScrimActive) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            showSearch = false
                            showSettings = false
                            showProgressJump = false
                            noteEditState.value = null
                            replaceEditState.value = null
                            chromeState.value = false
                        },
                )
            }

            // 4. 极简页脚（对齐 Legado 页脚：左下章节 + 右下百分比；浮层展开时避让隐藏）
            val hideFooter = showNavSheet || showSearch || showSettings || showProgressJump ||
                noteEdit != null || replaceEdit != null || selection != null ||
                ttsActiveState.value || chromeState.value
            if (!hideFooter) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = chapterState.value.ifBlank { titleState.value },
                        fontSize = 11.sp,
                        color = visual.foreground.copy(alpha = 0.56f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "${(fractionState.floatValue.coerceIn(0f, 1f) * 100).toInt()}%",
                        fontSize = 11.sp,
                        color = visual.foreground.copy(alpha = 0.56f),
                    )
                }
            }

            // 5. 顶栏（严格去重：只保留返回玻璃圆钮 + 书名/章名胶囊）+ 底部主玻璃面板
            val showMainChrome = chromeState.value && !showNavSheet && !showSearch &&
                !showSettings && !showProgressJump && noteEdit == null && replaceEdit == null
            if (showMainChrome) {
                ReaderTopBar(
                    title = titleState.value,
                    chapter = chapterState.value,
                    palette = palette,
                    onBack = { finish() },
                    modifier = Modifier.align(Alignment.TopCenter),
                )
                ReaderBottomMainPanel(
                    fraction = fractionState.floatValue,
                    chapter = chapterState.value.ifBlank { titleState.value },
                    canGoBack = canGoBackState.value,
                    isBookmarked = isCurrentPageBookmarked(),
                    ttsRunning = ttsActiveState.value,
                    palette = palette,
                    onPrevSection = { js("window.MareaEpub.prevSection()") },
                    onNextSection = { js("window.MareaEpub.nextSection()") },
                    onSeekFraction = { f -> js("window.MareaEpub.goToFraction($f)") },
                    onHistoryBack = { js("window.MareaEpub.historyBack()") },
                    onOpenJump = { showProgressJump = true },
                    onOpenSearch = { showSearch = true },
                    onOpenToc = {
                        navInitialTab = 0
                        showNavSheet = true
                    },
                    onToggleBookmark = { toggleCurrentBookmark() },
                    onToggleTts = {
                        if (ttsActiveState.value) {
                            chromeState.value = false
                        } else {
                            startTts()
                        }
                    },
                    onOpenSettings = { showSettings = true },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }

            // 6. TTS 底部玻璃朗读条（非主菜单/设置展开时驻留底部）
            if (ttsActiveState.value && !showMainChrome && !showNavSheet &&
                !showSearch && !showSettings && !showProgressJump &&
                noteEdit == null && replaceEdit == null
            ) {
                ReaderTtsBar(
                    playing = ttsPlayingState.value,
                    currentText = ttsCurrentTextState.value,
                    rate = config.ttsRate,
                    sleepMinutes = ttsSleepMinutesState.intValue,
                    palette = palette,
                    onPrev = {
                        ttsPlayingState.value = true
                        js("window.MareaEpub.ttsPrev()")
                    },
                    onTogglePlay = { toggleTtsPlayPause() },
                    onNext = {
                        ttsPlayingState.value = true
                        js("window.MareaEpub.ttsNext()")
                    },
                    onCycleRate = { cycleTtsRate() },
                    onCycleSleepTimer = { cycleTtsSleepTimer() },
                    onStop = { stopTtsInternal() },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }

            // 7. 文本选词浮动工具条（高亮 / 划线 / 笔记 / 替换 / 复制）
            if (selection != null && noteEdit == null && replaceEdit == null && !showNavSheet) {
                ReaderSelectionToolbar(
                    palette = palette,
                    onHighlight = { hex, style ->
                        upsertAnnotation(selection.cfi, selection.text, "", hex, style)
                        Toast.makeText(
                            this@EpubReaderActivity,
                            if (style == "underline") "已添加下划线" else "已添加高亮",
                            Toast.LENGTH_SHORT,
                        ).show()
                    },
                    onOpenNote = {
                        noteEditState.value = NoteEditRequest(
                            cfi = selection.cfi,
                            quoteText = selection.text,
                            initialNote = "",
                            initialColor = "#F7C948",
                            initialStyle = "highlight",
                            isExisting = false,
                        )
                    },
                    onOpenReplace = {
                        val selectedRaw = selection.rawText
                        js("window.MareaEpub.clearSelection()")
                        replaceEditState.value = ReplaceQuickEditRequest(initialPattern = selectedRaw)
                    },
                    onCopy = {
                        copyToClipboard(selection.text)
                        js("window.MareaEpub.clearSelection()")
                    },
                    onDismiss = { js("window.MareaEpub.clearSelection()") },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }

            // 7b. 选中文字快速生成替换净化规则面板（直入 Legado 同一规则库并即时净化）
            if (replaceEdit != null) {
                ReaderReplaceRulePanel(
                    bookTitle = titleState.value,
                    initialPattern = replaceEdit.initialPattern,
                    palette = palette,
                    onSave = { name, pattern, replacement, isRegex, onlyThisBook ->
                        saveQuickReplaceRule(name, pattern, replacement, isRegex, onlyThisBook)
                    },
                    onOpenFullEditor = { pattern, onlyThisBook ->
                        replaceEditState.value = null
                        runCatching {
                            startActivity(
                                LegadoReaderHostActivity.replaceEditIntent(
                                    this@EpubReaderActivity,
                                    space,
                                    pattern = pattern,
                                    scope = if (onlyThisBook) titleState.value.trim() else "",
                                ),
                            )
                        }
                    },
                    onClose = { replaceEditState.value = null },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }

            // 8. 笔记编辑玻璃面板
            if (noteEdit != null) {
                ReaderNoteEditorPanel(
                    quoteText = noteEdit.quoteText,
                    initialNote = noteEdit.initialNote,
                    initialColor = noteEdit.initialColor,
                    initialStyle = noteEdit.initialStyle,
                    isExisting = noteEdit.isExisting,
                    palette = palette,
                    onSave = { note, color, style ->
                        upsertAnnotation(noteEdit.cfi, noteEdit.quoteText, note, color, style)
                        noteEditState.value = null
                        Toast.makeText(this@EpubReaderActivity, "笔记已保存", Toast.LENGTH_SHORT).show()
                    },
                    onDelete = if (noteEdit.isExisting) {
                        {
                            deleteAnnotation(noteEdit.cfi)
                            noteEditState.value = null
                            Toast.makeText(this@EpubReaderActivity, "已删除高亮", Toast.LENGTH_SHORT).show()
                        }
                    } else null,
                    onCopyQuote = { copyToClipboard(noteEdit.quoteText) },
                    onClose = { noteEditState.value = null },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }

            // 9. 精准进度跳转玻璃面板
            if (showProgressJump) {
                ReaderProgressJumpPanel(
                    currentFraction = fractionState.floatValue,
                    palette = palette,
                    onJumpFraction = { f ->
                        js("window.MareaEpub.goToFraction($f)")
                        chromeState.value = false
                    },
                    onClose = { showProgressJump = false },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }

            // 10. 全文搜索玻璃面板（多结果列表）
            if (showSearch) {
                ReaderSearchPanel(
                    query = searchQuery,
                    searching = searchingState.value,
                    results = searchResultsState,
                    palette = palette,
                    onQueryChange = { searchQuery = it },
                    onSearch = {
                        if (searchQuery.isNotBlank()) {
                            searchingState.value = true
                            js("window.MareaEpub.search(${JSONObject.quote(searchQuery)})")
                        }
                    },
                    onSelectResult = { res ->
                        showSearch = false
                        chromeState.value = false
                        js("window.MareaEpub.goToCfi(${JSONObject.quote(res.cfi)})")
                    },
                    onClear = {
                        searchResultsState.clear()
                        js("window.MareaEpub.clearSearch()")
                    },
                    onClose = { showSearch = false },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }

            // 11. 阅读设置玻璃面板（对齐 Legado：外观 / 排版 / 更多）
            if (showSettings) {
                ReaderSettingsPanel(
                    config = config,
                    visual = visual,
                    purifyRuleCount = purifyRuleCountState.intValue,
                    localFonts = localFontsState,
                    palette = palette,
                    onUpdateConfig = { updateConfig(it) },
                    onPickCustomFont = {
                        runCatching { fontPickerLauncher.launch(arrayOf("*/*")) }
                    },
                    onSelectLocalFont = { font ->
                        updateConfig(
                            config.copy(
                                fontFamily = EpubFontFamily.CUSTOM,
                                customFontFile = font.fileName,
                                customFontName = font.displayName,
                            ),
                            markFontExplicit = true,
                        )
                    },
                    onDeleteLocalFont = { deleteLocalFont(it) },
                    onOpenReplaceRules = {
                        runCatching {
                            startActivity(
                                LegadoReaderHostActivity.rulesIntent(
                                    this@EpubReaderActivity, space,
                                ),
                            )
                        }
                    },
                    onResetTypography = { resetTypography() },
                    onClose = { showSettings = false },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }

            // 12. 统一导航抽屉（目录 / 书签 / 笔记）
            if (showNavSheet) {
                ReaderNavigationSheet(
                    bookTitle = titleState.value,
                    currentChapter = chapterState.value,
                    toc = tocState,
                    bookmarks = bookmarksState,
                    annotations = annotationsState,
                    initialTab = navInitialTab,
                    palette = palette,
                    onJumpHref = { href ->
                        showNavSheet = false
                        chromeState.value = false
                        js("window.MareaEpub.goToHref(${JSONObject.quote(href)})")
                    },
                    onJumpCfi = { cfi ->
                        showNavSheet = false
                        chromeState.value = false
                        js("window.MareaEpub.goToCfi(${JSONObject.quote(cfi)})")
                    },
                    onAddBookmark = { toggleCurrentBookmark() },
                    onDeleteBookmark = { deleteBookmark(it) },
                    onEditAnnotation = { ann ->
                        showNavSheet = false
                        noteEditState.value = NoteEditRequest(
                            cfi = ann.cfi,
                            quoteText = ann.text,
                            initialNote = ann.note,
                            initialColor = ann.color,
                            initialStyle = ann.style,
                            isExisting = true,
                        )
                    },
                    onDeleteAnnotation = { deleteAnnotation(it.cfi) },
                    onClose = { showNavSheet = false },
                )
            }
        }
    }
}
