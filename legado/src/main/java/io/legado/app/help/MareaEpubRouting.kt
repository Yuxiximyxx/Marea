package io.legado.app.help

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.util.Log
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.help.book.getLocalUri
import io.legado.app.help.book.isLocal
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Marea foliate epub 引擎的书架路由桥（v1.13.2）。
 *
 * 小乐习惯从书架「添加本地」导入 epub，这条路径原先全走 Legado 阅读器，
 * 没进 v1.13.0 的 foliate 新引擎（净化开关也在那边）。这里在 Legado 侧
 * 统一判定：本地 epub 按 Marea 设置「epub 引擎」路由（foliate 默认），
 * MOBI/AZW3/FB2/CBZ 只有 foliate 能开恒走 foliate；txt 与网文不动。
 *
 * legado 模块不能反向依赖 app 模块，故按类名拉起 EpubReaderActivity，
 * extra 键与 app 侧 EpubReaderActivity companion 保持一致。
 *
 * 私密书（单本标记 ∪ 私密分组）不拦截：继续走 Legado 阅读器路由，
 * 由 PrivateReadGate 闸门判定，绝不借 foliate 绕过本地密码。
 */
object MareaEpubRouting {

    private const val TAG = "MareaEpubRouting"
    private const val EPUB_READER_CLASS = "dev.dsh.miuixbrowser.EpubReaderActivity"
    private const val DOC_READER_CLASS = "dev.dsh.miuixbrowser.DocReaderActivity"

    // 与 app 侧 EpubReaderActivity 的 extra 键一致
    const val EXTRA_URI = "epub_reader_uri"
    const val EXTRA_NAME = "epub_reader_name"
    const val EXTRA_SPACE = "epub_reader_space"
    const val EXTRA_BOOK_URL = "epub_reader_book_url"
    const val EXTRA_TITLE = "epub_reader_title"
    const val EXTRA_INITIAL_FRACTION = "epub_reader_initial_fraction"

    private val EBOOK_EXTS = listOf(".epub", ".mobi", ".azw", ".azw3", ".fb2", ".fbz", ".cbz", ".doc", ".docx")

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var lastLaunchKey: String = ""

    @Volatile
    private var lastLaunchAt: Long = 0L

    /** Marea 设置「epub 引擎」：0 foliate（默认）/ 1 Legado 兜底，读同一份 prefs。 */
    private fun epubEngineIsFoliate(context: Context): Boolean =
        runCatching {
            context.getSharedPreferences("mafari_settings", Context.MODE_PRIVATE)
                .getInt("epub_engine", 0) == 0
        }.getOrDefault(true)

    private fun shouldRoute(context: Context, book: Book): Boolean {
        if (!book.isLocal) return false
        val name = book.originName.lowercase()
        val ext = EBOOK_EXTS.firstOrNull { name.endsWith(it) } ?: return false
        // epub 尊重引擎设置；其余格式 Legado 开不了，恒 foliate
        if (ext == ".epub" && !epubEngineIsFoliate(context)) return false
        // 私密书不拦截，留给 Legado 私密闸门
        val isPrivate = runCatching {
            appDb.bookDao.privateFacts(book.bookUrl).isPrivate
        }.getOrDefault(true)
        if (isPrivate) return false
        return true
    }

    /**
     * 尝试用 foliate 打开这本书。返回 true 表示已接管（调用方不要再走
     * Legado 阅读器）；false 表示不归 foliate 管，按原路径走。
     */
    fun tryOpen(context: Context, book: Book): Boolean {
        if (!shouldRoute(context, book)) return false
        val now = System.currentTimeMillis()
        if (book.bookUrl == lastLaunchKey && now - lastLaunchAt < 1500L) return true
        lastLaunchKey = book.bookUrl
        lastLaunchAt = now
        val initialFraction = if (book.totalChapterNum > 1 && book.durChapterIndex > 0) {
            (book.durChapterIndex.toFloat() / book.totalChapterNum).coerceIn(0f, 1f)
        } else {
            -1f
        }
        scope.launch {
            val uri = runCatching { book.getLocalUri() }
                .onFailure { Log.w(TAG, "getLocalUri failed: ${book.bookUrl}", it) }
                .getOrNull() ?: return@launch
            val intent = Intent().apply {
                setClassName(
                    context.packageName,
                    if (book.originName.endsWith(".doc", true) ||
                        book.originName.endsWith(".docx", true)
                    ) DOC_READER_CLASS else EPUB_READER_CLASS,
                )
                putExtra(EXTRA_URI, uri.toString())
                putExtra(EXTRA_NAME, book.originName)
                putExtra(EXTRA_SPACE, book.space)
                putExtra(EXTRA_BOOK_URL, book.bookUrl)
                putExtra(EXTRA_TITLE, book.name)
                putExtra(EXTRA_INITIAL_FRACTION, initialFraction)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            mainHandler.post {
                runCatching { context.startActivity(intent) }
                    .onFailure { Log.w(TAG, "start EpubReaderActivity failed", it) }
            }
        }
        return true
    }

    /** 只有 bookUrl 的入口（书架点击、详情页阅读）用这个，先查库再判定。 */
    fun tryOpenByUrl(context: Context, bookUrl: String?): Boolean {
        if (bookUrl.isNullOrBlank()) return false
        val book = runCatching { appDb.bookDao.getBook(bookUrl) }.getOrNull() ?: return false
        return tryOpen(context, book)
    }

    /**
     * foliate 阅读进度回写书架（app 侧在 IO 线程调用）：
     * durChapterTime 更新让书架排序/最近阅读跟上；章节索引按全书比例
     * 近似映射，切回 Legado 引擎时落在相近章节，不与原进度打架。
     */
    fun syncProgress(bookUrl: String, fraction: Double, chapterTitle: String?) {
        if (bookUrl.isBlank() || fraction.isNaN()) return
        runCatching {
            val book = appDb.bookDao.getBook(bookUrl) ?: return
            val f = fraction.coerceIn(0.0, 1.0)
            book.durChapterTime = System.currentTimeMillis()
            if (!chapterTitle.isNullOrBlank()) book.durChapterTitle = chapterTitle
            if (book.totalChapterNum > 1) {
                val index = (f * (book.totalChapterNum - 1)).roundToInt()
                    .coerceIn(0, book.totalChapterNum - 1)
                if (index != book.durChapterIndex) {
                    book.durChapterIndex = index
                    book.durChapterPos = 0
                }
            }
            appDb.bookDao.update(book)
        }.onFailure { Log.w(TAG, "syncProgress failed: $bookUrl", it) }
    }
}
