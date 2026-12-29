package io.legado.app.ui.book.toc.rule.preview

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.legado.app.R
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.TxtTocRule
import io.legado.app.data.repository.BookRepository
import io.legado.app.data.repository.TxtTocRuleRepository
import io.legado.app.help.DefaultData
import io.legado.app.model.localBook.DeadlineCharSequence
import io.legado.app.model.localBook.LocalBook
import io.legado.app.model.localBook.RegexTimeoutException
import io.legado.app.utils.FileDoc
import io.legado.app.utils.parseToUri
import java.io.BufferedInputStream
import io.legado.app.utils.Utf8BomUtils
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.regex.PatternSyntaxException
import kotlin.coroutines.coroutineContext

class TxtTocRulePreviewViewModel(
    private val app: Application,
    private val bookRepository: BookRepository,
    private val repository: TxtTocRuleRepository,
) : ViewModel() {

    private val context get() = app.applicationContext

    private val _uiState = MutableStateFlow(TxtTocRulePreviewUiState())
    val uiState = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<TxtTocRulePreviewEffect>(extraBufferCapacity = 16)
    val effects = _effects.asSharedFlow()

    private var book: Book? = null
    private var lazyComputeJob: Job? = null

    fun init(bookUrl: String, currentTocRegex: String?) {
        viewModelScope.launch(Dispatchers.IO) {
            loadRules(bookUrl, currentTocRegex)
        }
    }

    fun onIntent(intent: TxtTocRulePreviewIntent) {
        when (intent) {
            is TxtTocRulePreviewIntent.SelectRule -> {
                _uiState.update { it.copy(selectedRule = intent.rule) }
            }
            is TxtTocRulePreviewIntent.ShowChapterList -> {
                _uiState.update { it.copy(activeSheet = TxtTocRulePreviewSheet.ChapterList(intent.item)) }
                // 样本估算的规则点开时才全扫这一条，校准为精确章节数/列表
                val currentBook = book
                if (intent.item.isEstimate && currentBook != null) {
                    viewModelScope.launch(Dispatchers.IO) {
                        val exact = computePreview(currentBook, intent.item.rule)
                        _uiState.update { state ->
                            state.copy(
                                rules = state.rules.map { existing ->
                                    if (existing.rule.id == exact.rule.id) exact else existing
                                }.toImmutableList(),
                                activeSheet = (state.activeSheet as? TxtTocRulePreviewSheet.ChapterList)
                                    ?.takeIf { it.item.rule.id == exact.rule.id }
                                    ?.let { TxtTocRulePreviewSheet.ChapterList(exact) }
                                    ?: state.activeSheet,
                            )
                        }
                    }
                }
            }
            is TxtTocRulePreviewIntent.DismissSheet -> {
                _uiState.update { it.copy(activeSheet = null) }
            }
            is TxtTocRulePreviewIntent.ToggleLayout -> {
                _uiState.update { it.copy(isGridLayout = !it.isGridLayout) }
            }
            is TxtTocRulePreviewIntent.OpenManagePage -> {
                _effects.tryEmit(TxtTocRulePreviewEffect.OpenManagePage)
            }
            is TxtTocRulePreviewIntent.EditRule -> {
                _uiState.update { it.copy(activeSheet = null, editingRule = intent.rule) }
            }
            is TxtTocRulePreviewIntent.DismissEditDialog -> {
                _uiState.update { it.copy(editingRule = null) }
            }
            is TxtTocRulePreviewIntent.SaveRule -> {
                viewModelScope.launch(Dispatchers.IO) {
                    saveRuleAndRefresh(intent.rule)
                }
            }
            is TxtTocRulePreviewIntent.ToggleSearch -> {
                _uiState.update {
                    it.copy(
                        showSearch = !it.showSearch,
                        searchQuery = if (it.showSearch) "" else it.searchQuery,
                    )
                }
            }
            is TxtTocRulePreviewIntent.UpdateSearchQuery -> {
                _uiState.update { it.copy(searchQuery = intent.query) }
            }
            is TxtTocRulePreviewIntent.ApplyRule -> {
                val selectedRule = _uiState.value.selectedRule
                if (selectedRule.isNotEmpty()) {
                    _effects.tryEmit(TxtTocRulePreviewEffect.ApplyRule(selectedRule))
                }
            }
        }
    }

    private suspend fun loadRules(bookUrl: String, currentTocRegex: String?) {
        _uiState.update { it.copy(loading = true) }

        val book = runCatching { bookRepository.getBook(bookUrl) }.getOrNull()
        this.book = book
        val currentRule = currentTocRegex ?: book?.tocUrl ?: ""

        val allRules = getAllRules()

        // Placeholders: totalCount = -1 means not computed yet, 0 means no book / computed empty
        val previewItems = allRules.map { tocRule ->
            TocRulePreviewItem(rule = tocRule, totalCount = if (book != null) -1 else 0)
        }.toMutableList()

        _uiState.update {
            it.copy(
                loading = false,
                rules = previewItems.toImmutableList(),
                currentRule = currentRule,
                selectedRule = currentRule,
                book = book,
            )
        }

        // Lazy compute chapter counts in background
        if (book != null) {
            computeChaptersLazy(book, allRules)
        }
    }

    private fun computeChaptersLazy(book: Book, rules: List<TxtTocRule>) {
        lazyComputeJob?.cancel()
        lazyComputeJob = viewModelScope.launch(Dispatchers.IO) {
            // 只读一次样本（文件开头一块）给全部规则估算章节数：此前每条规则都
            // 重读+重解码+全扫整本，27 条规则 × 大书 = 数十秒起步（病态规则单条
            // 就能扫十几秒），页面长时间转圈且 IO 线程被占满。精确数在用户点开
            // 某条规则的章节列表时才全扫那一条（见 ShowChapterList）。
            val sample = readSample(book)
            for (tocRule in rules) {
                ensureActive()
                val item = if (sample == null) {
                    TocRulePreviewItem(rule = tocRule, totalCount = 0)
                } else {
                    estimatePreview(tocRule, sample)
                }
                _uiState.update { state ->
                    state.copy(
                        rules = state.rules.map { existing ->
                            if (existing.rule.id == item.rule.id) item else existing
                        }.toImmutableList()
                    )
                }
            }
        }
    }

    private class BookSample(
        val text: String,
        /** 样本覆盖的字节数（估算分母）。 */
        val sampleBytes: Long,
        /** 文件总字节数；<= sampleBytes 时样本即整本，计数精确。 */
        val fileBytes: Long,
    )

    private fun readSample(book: Book): BookSample? {
        val charset = book.fileCharset()
        return runCatching {
            val fileBytes = runCatching {
                FileDoc.fromUri(book.bookUrl.parseToUri(), false).size
            }.getOrDefault(0L)
            LocalBook.getBookInputStream(book).use { raw ->
                val bis = BufferedInputStream(raw, 256 * 1024)
                val buffer = ByteArray(SAMPLE_BYTES)
                var read = 0
                while (read < SAMPLE_BYTES) {
                    val n = bis.read(buffer, read, SAMPLE_BYTES - read)
                    if (n <= 0) break
                    read += n
                }
                if (read <= 0) return@use null
                // 截到最后一个换行，避免样本尾部半行/半字影响匹配
                var end = read
                if (read == SAMPLE_BYTES) {
                    for (i in read - 1 downTo (read - 4096).coerceAtLeast(0)) {
                        if (buffer[i] == 0x0a.toByte()) {
                            end = i
                            break
                        }
                    }
                }
                BookSample(
                    text = String(buffer, 0, end, charset),
                    sampleBytes = end.toLong(),
                    fileBytes = if (fileBytes > 0) fileBytes else end.toLong(),
                )
            }
        }.getOrNull()
    }

    private fun estimatePreview(tocRule: TxtTocRule, sample: BookSample): TocRulePreviewItem {
        val pattern = try {
            Regex(tocRule.chapterRule, RegexOption.MULTILINE)
        } catch (e: PatternSyntaxException) {
            return TocRulePreviewItem(rule = tocRule, totalCount = 0)
        }
        val chapters = mutableListOf<String>()
        var count = 0
        val guarded = DeadlineCharSequence(
            sample.text, System.currentTimeMillis() + SAMPLE_RULE_DEADLINE_MS,
        )
        try {
            for (m in pattern.findAll(guarded)) {
                count++
                if (chapters.size < 500) chapters.add(m.value)
            }
        } catch (e: RegexTimeoutException) {
            // 病态规则熔断：用已数到的部分估算，不让它拖住整个页面
        }
        val isEstimate = sample.fileBytes > sample.sampleBytes
        val total = if (isEstimate && sample.sampleBytes > 0) {
            (count.toDouble() * sample.fileBytes / sample.sampleBytes).toInt()
        } else {
            count
        }
        return TocRulePreviewItem(
            rule = tocRule,
            chapterCount = chapters.size,
            totalCount = total,
            isEstimate = isEstimate,
            chapters = chapters.toImmutableList(),
        )
    }

    private suspend fun computePreview(book: Book?, tocRule: TxtTocRule): TocRulePreviewItem {
        if (book == null) return TocRulePreviewItem(rule = tocRule)
        return try {
            val pattern = try {
                Regex(tocRule.chapterRule, RegexOption.MULTILINE)
            } catch (e: PatternSyntaxException) {
                return TocRulePreviewItem(rule = tocRule, totalCount = 0)
            }
            val (chapters, total) = analyzeWithPattern(book, pattern)
            TocRulePreviewItem(
                rule = tocRule,
                chapterCount = chapters.size,
                totalCount = total,
                chapters = chapters.take(500).toImmutableList(),
            )
        } catch (e: Exception) {
            TocRulePreviewItem(rule = tocRule, totalCount = 0)
        }
    }

    private suspend fun saveRuleAndRefresh(updatedRule: TxtTocRule) {
        // Validate
        if (updatedRule.name.isBlank() || updatedRule.chapterRule.isBlank()) {
            _effects.tryEmit(TxtTocRulePreviewEffect.ShowToast(context.getString(R.string.cannot_empty)))
            _uiState.update { it.copy(editingRule = null) }
            return
        }
        if (runCatching { Regex(updatedRule.chapterRule, RegexOption.MULTILINE) }.isFailure) {
            _effects.tryEmit(TxtTocRulePreviewEffect.ShowToast(context.getString(R.string.invalid_format)))
            _uiState.update { it.copy(editingRule = null) }
            return
        }

        // Save to DB
        val existing = runCatching { repository.findById(updatedRule.id) }.getOrNull()
        if (existing != null) {
            repository.update(updatedRule)
        } else {
            repository.insert(updatedRule)
        }

        // Cancel pending lazy compute to avoid race condition
        lazyComputeJob?.cancel()

        // Refresh the specific rule preview
        val currentRules = _uiState.value.rules.toMutableList()
        val index = currentRules.indexOfFirst { it.rule.id == updatedRule.id }
        val book = this.book
        if (index >= 0 && book != null) {
            val refreshed = readSample(book)?.let { estimatePreview(updatedRule, it) }
                ?: TocRulePreviewItem(rule = updatedRule, totalCount = 0)
            currentRules[index] = refreshed
            _uiState.update {
                it.copy(
                    rules = currentRules.toImmutableList(),
                    selectedRule = if (it.selectedRule == existing?.chapterRule) {
                        updatedRule.chapterRule
                    } else {
                        it.selectedRule
                    },
                    activeSheet = TxtTocRulePreviewSheet.ChapterList(refreshed),
                    editingRule = null,
                )
            }
        } else {
            _uiState.update { it.copy(editingRule = null) }
        }

        // Restart lazy compute for remaining rules
        if (book != null) {
            val remainingRules = currentRules.filter { it.totalCount < 0 }.map { it.rule }
            if (remainingRules.isNotEmpty()) {
                computeChaptersLazy(book, remainingRules)
            }
        }
    }

    private suspend fun getAllRules(): List<TxtTocRule> {
        var rules = repository.all()
        if (repository.count() == 0) {
            val defaultRules = DefaultData.txtTocRules
            repository.insert(*defaultRules.toTypedArray())
            rules = repository.all()
        }
        return rules.filter { it.chapterRule.isNotBlank() }.sortedBy { it.serialNumber }
    }

    private companion object {
        /** 规则预览样本大小：足够估算章节密度，又不让 27 条规则全扫大书。 */
        const val SAMPLE_BYTES = 512 * 1024
        /** 单条规则在样本上的匹配熔断（病态规则直接放弃精确计数）。 */
        const val SAMPLE_RULE_DEADLINE_MS = 600L
    }

    private suspend fun analyzeWithPattern(book: Book, pattern: Regex): Pair<List<String>, Int> {
        val chapters = mutableListOf<String>()
        var totalCount = 0
        val charset = book.fileCharset()
        val blank = 0x0a.toByte()
        val bufferSize = 512000

        runCatching {
            BufferedInputStream(LocalBook.getBookInputStream(book), 256 * 1024).use { bis ->
                val buffer = ByteArray(bufferSize)
                var bufferStart = 3
                bis.read(buffer, 0, 3)
                if (Utf8BomUtils.hasBom(buffer)) {
                    bufferStart = 0
                }
                var length: Int
                while (bis.read(buffer, bufferStart, bufferSize - bufferStart).also { length = it } > 0) {
                    coroutineContext.ensureActive()
                    var end = bufferStart + length
                    if (end == bufferSize) {
                        for (i in bufferStart + length - 1 downTo (bufferStart + length - 4096).coerceAtLeast(0)) {
                            if (buffer[i] == blank) {
                                end = i
                                break
                            }
                        }
                    }
                    val blockContent = String(buffer, 0, end, charset)
                    buffer.copyInto(buffer, 0, end, bufferStart + length)
                    bufferStart = bufferStart + length - end

                    for (m in pattern.findAll(blockContent)) {
                        totalCount++
                        if (chapters.size < 500) {
                            chapters.add(m.value)
                        }
                    }
                }
            }
        }
        return chapters to totalCount
    }
}
