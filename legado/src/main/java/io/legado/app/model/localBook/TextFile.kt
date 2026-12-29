package io.legado.app.model.localBook

import io.legado.app.constant.AppLog
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookChapter
import io.legado.app.data.entities.TxtTocRule
import io.legado.app.domain.gateway.ReadSettingsGateway
import io.legado.app.exception.EmptyFileException
import io.legado.app.help.DefaultData
import io.legado.app.help.book.isLocalModified
import io.legado.app.help.book.upKind
import io.legado.app.utils.EncodingDetect
import io.legado.app.utils.MD5Utils
import io.legado.app.utils.StringUtils
import io.legado.app.utils.Utf8BomUtils
import io.legado.app.utils.FileDoc
import io.legado.app.utils.parseToUri
import org.koin.core.context.GlobalContext
import java.io.BufferedInputStream
import java.io.FileNotFoundException
import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.nio.charset.CharsetEncoder
import java.nio.charset.Charset
import java.util.regex.PatternSyntaxException
import kotlin.math.min

class TextFile(private var book: Book) {

    private val readSettingsGateway get() = GlobalContext.get().get<ReadSettingsGateway>()

    @Suppress("ConstPropertyName")
    companion object {
        private val padRegex = "^[\\n\\s]+".toRegex()
        private const val txtBufferSize = 4 * 1024 * 1024
        private const val SAMPLE_BYTES = 512 * 1024
        private var textFile: TextFile? = null

        @Synchronized
        private fun getTextFile(book: Book): TextFile {
            if (textFile == null || textFile?.book?.bookUrl != book.bookUrl || book.isLocalModified()) {
                textFile = TextFile(book)
                return textFile!!
            }
            textFile?.book = book
            return textFile!!
        }

        @Throws(FileNotFoundException::class)
        fun getChapterList(book: Book): ArrayList<BookChapter> {
            return getTextFile(book).getChapterList()
        }

        @Synchronized
        @Throws(FileNotFoundException::class)
        fun getContent(book: Book, bookChapter: BookChapter): String {
            return getTextFile(book).getContent(bookChapter)
        }

        fun clear() {
            textFile = null
        }

    }

    private val blank: Byte = 0x0a

    //默认从文件中获取数据的长度
    private val bufferSize = 2 * 1024 * 1024

    //使用正则划分目录，每个章节的最大允许长度
    private val maxLengthWithToc = 102400

    private var charset: Charset = book.fileCharset()

    private var txtBuffer: ByteArray? = null
    private var bufferStart = -1L
    private var bufferEnd = -1L

    private fun refreshCharset() {
        charset = book.fileCharset()
    }

    /**
     * 获取目录
     */
    @Throws(FileNotFoundException::class, SecurityException::class, EmptyFileException::class)
    fun getChapterList(): ArrayList<BookChapter> {
        refreshCharset()
        val modified = book.isLocalModified()
        if (book.charset == null || book.tocUrl.isBlank() || modified) {
            LocalBook.getBookInputStream(book).use { bis ->
                val buffer = ByteArray(bufferSize)
                val length = bis.read(buffer)
                if (length == -1) throw EmptyFileException("Unexpected Empty Txt File")
                if (book.charset.isNullOrBlank() || modified) {
                    // 编码探测/规则匹配只看开头样本，不必拷贝+解码整块 2MB
                    book.charset = EncodingDetect.getEncode(
                        buffer.copyOf(min(length, SAMPLE_BYTES))
                    )
                }
                charset = book.fileCharset()
                if (book.tocUrl.isBlank() || modified) {
                    val blockContent = String(buffer, 0, min(length, SAMPLE_BYTES), charset)
                    book.tocUrl = getTocRule(blockContent)?.chapterRule ?: ""
                }
            }
        }
        val volumePattern = getVolumePattern(book.tocUrl)
        var (toc, wordCount) = analyze(Regex(book.tocUrl, RegexOption.MULTILINE), volumePattern)
        if (toc.isEmpty() || (book.tocUrl.isBlank() && toc.size <= 1)) {
            // 无目录规则匹配：整本一章（章名=书名），不再按字数拆分
            val fileSize = runCatching { FileDoc.fromUri(book.bookUrl.parseToUri(), false).size }
                .getOrDefault(0L)
            val totalWords = wordCount
            toc = arrayListOf(
                BookChapter().apply {
                    title = book.name
                    start = 0L
                    end = fileSize
                    this.wordCount = StringUtils.wordCountFormat(totalWords)
                },
            )
        }
        book.wordCount = StringUtils.wordCountFormat(wordCount)
        book.upKind()
        toc.forEachIndexed { index, bookChapter ->
            bookChapter.index = index
            bookChapter.bookUrl = book.bookUrl
            bookChapter.url = MD5Utils.md5Encode16(book.originName + index + bookChapter.title)
        }
        var tocLevel = 0
        toc.forEach { chapter ->
            if (chapter.isVolume) tocLevel = 0
            chapter.tocLevel = tocLevel
            if (chapter.isVolume) tocLevel = 1
        }
        return toc
    }

    fun getContent(chapter: BookChapter): String {
        refreshCharset()
        val start = chapter.start!!
        val end = chapter.end!!
        if (txtBuffer == null || start > bufferEnd || end < bufferStart) {
            LocalBook.getBookInputStream(book).use { bis ->
                bufferStart = txtBufferSize * (start / txtBufferSize)
                txtBuffer = ByteArray(min(txtBufferSize, bis.available() - bufferStart.toInt()))
                bufferEnd = bufferStart + txtBuffer!!.size
                bis.skip(bufferStart)
                bis.read(txtBuffer)
            }
        }

        val count = (end - start).toInt()
        // 无规则整本一章时 count 可达整本书大小，避免再拷贝一份 ByteArray：
        // 缓冲区内直接按偏移解码，交界/超缓冲时流式读入唯一一份。
        val raw = if (start >= bufferStart && end <= bufferEnd) {
            String(txtBuffer!!, (start - bufferStart).toInt(), count, charset)
        } else {
            val buffer = ByteArray(count)
            LocalBook.getBookInputStream(book).use { bis ->
                bis.skip(start)
                var read = 0
                while (read < count) {
                    val n = bis.read(buffer, read, count - read)
                    if (n <= 0) break
                    read += n
                }
            }
            String(buffer, charset)
        }

        return raw
            .substringAfter(chapter.title)
            .replace(padRegex, "　　")
    }

    /**
     * 按规则解析目录
     */
    private fun analyze(pattern: Regex?, volumePattern: Regex? = null): Pair<ArrayList<BookChapter>, Int> {
        if (pattern == null || pattern.pattern.isEmpty()) {
            return analyze()
        }
        val toc = arrayListOf<BookChapter>()
        var bookWordCount = 0
        val splitLongChapter = book.getSplitLongChapter()
        val encoder = charset.newEncoder()
        val encodeBuffer = ByteBuffer.allocate(64 * 1024)
        BufferedInputStream(LocalBook.getBookInputStream(book), 256 * 1024).use { bis ->
            var blockContent: String
            //加载章节
            var curOffset: Long = 0
            //读取的长度
            var length: Int
            var lastChapterWordCount = 0
            val buffer = ByteArray(bufferSize)
            var bufferStart = 3
            bis.read(buffer, 0, 3)
            if (Utf8BomUtils.hasBom(buffer)) {
                bufferStart = 0
                curOffset = 3
            }
            //获取文件中的数据到buffer，直到没有数据为止
            while (bis.read(
                    buffer, bufferStart, bufferSize - bufferStart
                ).also { length = it } > 0
            ) {
                var end = bufferStart + length
                if (end == bufferSize) {
                    for (i in bufferStart + length - 1 downTo 0) {
                        if (buffer[i] == blank) {
                            end = i
                            break
                        }
                    }
                }
                //将数据转换成String, 不能超过length
                blockContent = String(buffer, 0, end, charset)
                buffer.copyInto(buffer, 0, end, bufferStart + length)
                bufferStart = bufferStart + length - end
                length = end
                //当前Block下使过的String的指针
                var seekPos = 0
                //进行正则匹配
                for (m in pattern.findAll(blockContent)) { //获取匹配到的字符在字符串中的起始位置
                    val chapterStart = m.range.first
                    // 章节内容只用区间 [seekPos, chapterStart) 表示：此前逐章
                    // substring 拷贝整章再 toByteArray 编码一遍数长度，大书等于
                    // 把全书额外拷贝+编码一轮，GC 压力翻倍。
                    val chapterCharLength = chapterStart - seekPos
                    val chapterLength = encodedByteLength(
                        blockContent, seekPos, chapterStart, encoder, encodeBuffer
                    ).toLong()
                    val lastStart = toc.lastOrNull()?.start ?: curOffset
                    if (splitLongChapter && curOffset + chapterLength - lastStart > maxLengthWithToc) {
                        // 章节太长：整段（含标题行）交给子章，并把原章从目录里去掉。
                        // 不能保留 end == start 的空壳原章——读它既拿不到正文（会被当成“无内容”），
                        // 又把标题行排除在所有子章之外；整本书只识别出一章时，这个空壳正好是第 0 章，
                        // 打开书就直接读不出内容。
                        val lastTitle = toc.lastOrNull()?.title
                        if (toc.isNotEmpty()) {
                            toc.removeAt(toc.lastIndex)
                        }
                        val (chapters, wordCount) = analyze(lastStart, curOffset + chapterLength)
                        lastTitle?.let { title ->
                            chapters.forEachIndexed { index, bookChapter ->
                                bookChapter.title = "$title(${index + 1})"
                            }
                        }
                        toc.addAll(chapters)
                        bookWordCount += wordCount
                        //创建当前章节
                        val curChapter = BookChapter()
                        curChapter.title = m.value
                        curChapter.start = curOffset + chapterLength
                        curChapter.end = curChapter.start
                        toc.add(curChapter)
                        lastChapterWordCount = 0
                    } else if (seekPos == 0 && chapterStart != 0) {
                        /**
                         * 如果 seekPos == 0 && chapterStart != 0 表示当前block处前面有一段内容
                         * 第一种情况一定是序章 第二种情况是上一个章节的内容
                         */
                        if (toc.isEmpty()) { //如果当前没有章节，那么就是序章
                            //加入简介
                            if (!isBlankRange(blockContent, seekPos, chapterStart)) {
                                val qyChapter = BookChapter()
                                qyChapter.title = "前言"
                                qyChapter.start = curOffset
                                qyChapter.end = curOffset + chapterLength
                                qyChapter.wordCount =
                                    StringUtils.wordCountFormat(chapterCharLength)
                                toc.add(qyChapter)
                                book.intro = blockContent.substring(
                                    seekPos, min(chapterStart, seekPos + 500)
                                )
                            }
                            //创建当前章节
                            val curChapter = BookChapter()
                            curChapter.title = m.value
                            curChapter.start = curOffset + chapterLength
                            curChapter.end = curChapter.start
                            toc.add(curChapter)
                        } else { //否则就block分割之后，上一个章节的剩余内容
                            //获取上一章节
                            val lastChapter = toc.last()
                            if (volumePattern == null) {
                                lastChapter.isVolume =
                                    isBlankAfterTitle(blockContent, seekPos, chapterStart, lastChapter.title)
                            } else {
                                lastChapter.isVolume = volumePattern.containsMatchIn(lastChapter.title)
                            }
                            //将当前段落添加上一章去
                            lastChapter.end = lastChapter.end!! + chapterLength
                            lastChapterWordCount += chapterCharLength
                            lastChapter.wordCount =
                                StringUtils.wordCountFormat(lastChapterWordCount)
                            //创建当前章节
                            val curChapter = BookChapter()
                            curChapter.title = m.value
                            curChapter.start = lastChapter.end
                            curChapter.end = curChapter.start
                            toc.add(curChapter)
                        }
                        bookWordCount += chapterCharLength
                        lastChapterWordCount = 0
                    } else {
                        if (toc.isNotEmpty()) { //获取章节内容
                            //获取上一章节
                            val lastChapter = toc.last()
                            if (volumePattern == null) {
                                lastChapter.isVolume =
                                    isBlankAfterTitle(blockContent, seekPos, chapterStart, lastChapter.title)
                            } else {
                                lastChapter.isVolume = volumePattern.containsMatchIn(lastChapter.title)
                            }
                            lastChapter.end =
                                lastChapter.start!! + chapterLength
                            lastChapter.wordCount =
                                StringUtils.wordCountFormat(chapterCharLength)
                            //创建当前章节
                            val curChapter = BookChapter()
                            curChapter.title = m.value
                            curChapter.start = lastChapter.end
                            curChapter.end = curChapter.start
                            toc.add(curChapter)
                        } else { //如果章节不存在则创建章节
                            val curChapter = BookChapter()
                            curChapter.title = m.value
                            curChapter.start = curOffset
                            curChapter.end = curOffset
                            curChapter.wordCount =
                                StringUtils.wordCountFormat(chapterCharLength)
                            toc.add(curChapter)
                        }
                        bookWordCount += chapterCharLength
                        lastChapterWordCount = 0
                    }
                    //设置指针偏移
                    seekPos += chapterCharLength
                }
                val wordCount = blockContent.length - seekPos
                bookWordCount += wordCount
                lastChapterWordCount += wordCount
                //block的偏移点
                curOffset += length.toLong()
                //设置上一章的结尾
                toc.lastOrNull()?.let {
                    it.end = curOffset
                    it.wordCount = StringUtils.wordCountFormat(lastChapterWordCount)
                }
            }
            // 检查最后一章是否为分卷（循环中无法检测到最后一章），并处理长章节拆分
            toc.lastOrNull()?.let { chapter ->
                if (volumePattern != null) {
                    chapter.isVolume = volumePattern.containsMatchIn(chapter.title)
                }
                //章节字数太多进行拆分
                if (splitLongChapter && chapter.end!! - chapter.start!! > maxLengthWithToc) {
                    // 同上：整段（含标题行）交给子章，不留零长度空壳原章
                    val start = chapter.start!!
                    val end = chapter.end!!
                    val lastTitle = chapter.title
                    if (toc.isNotEmpty()) {
                        toc.removeAt(toc.lastIndex)
                    }
                    val (chapters, _) = analyze(start, end)
                    chapters.forEachIndexed { index, bookChapter ->
                        bookChapter.title = "$lastTitle(${index + 1})"
                    }
                    toc.addAll(chapters)
                }
            }
        }
        return toc to bookWordCount
    }

    /**
     * 无规则拆分目录
     */
    private fun analyze(
        fileStart: Long = 0L, fileEnd: Long = Long.MAX_VALUE
    ): Pair<ArrayList<BookChapter>, Int> {
        val toc = arrayListOf<BookChapter>()
        var bookWordCount = 0
        val maxByteLengthWithNoToc = maxLengthWithNoTocBytes(
            charset, readSettingsGateway.currentSettings.maxLengthWithNoToc
        )
        BufferedInputStream(LocalBook.getBookInputStream(book), 256 * 1024).use { bis ->
            //block的个数
            var blockPos = 0
            //加载章节
            var curOffset: Long = 0
            var chapterPos = 0
            //读取的长度
            var length = 0
            var lastChapterWordCount = 0
            val buffer = ByteArray(bufferSize)
            var bufferStart = 3
            if (fileStart == 0L) {
                bis.read(buffer, 0, 3)
                if (Utf8BomUtils.hasBom(buffer)) {
                    bufferStart = 0
                    curOffset = 3
                }
            } else {
                bis.skip(fileStart)
                curOffset = fileStart
                bufferStart = 0
            }
            //获取文件中的数据到buffer，直到没有数据为止
            while (fileEnd - curOffset - bufferStart > 0 && bis.read(
                    buffer, bufferStart, min(
                        (bufferSize - bufferStart).toLong(), fileEnd - curOffset - bufferStart
                    ).toInt()
                ).also { length = it } > 0
            ) {
                blockPos++
                //章节在buffer的偏移量
                var chapterOffset = 0
                //当前剩余可分配的长度
                length += bufferStart
                var strLength = length
                //分章的位置
                chapterPos = 0
                while (strLength > 0) {
                    chapterPos++
                    //是否长度超过一章
                    if (strLength > maxByteLengthWithNoToc) { //在buffer中一章的终止点
                        var end = length
                        //寻找换行符作为终止点
                        for (i in chapterOffset + maxByteLengthWithNoToc until length) {
                            if (buffer[i] == blank) {
                                end = i
                                break
                            }
                        }
                        val content = String(buffer, chapterOffset, end - chapterOffset, charset)
                        bookWordCount += content.length
                        lastChapterWordCount = content.length
                        val chapter = BookChapter()
                        chapter.title = "第${blockPos}章($chapterPos)"
                        chapter.start = toc.lastOrNull()?.end ?: curOffset
                        chapter.end = chapter.start!! + end - chapterOffset
                        chapter.wordCount = StringUtils.wordCountFormat(content.length)
                        toc.add(chapter)
                        //减去已经被分配的长度
                        strLength -= (end - chapterOffset)
                        //设置偏移的位置
                        chapterOffset = end
                    } else {
                        buffer.copyInto(buffer, 0, length - strLength, length)
                        length -= strLength
                        bufferStart = strLength
                        strLength = 0
                    }
                }
                //block的偏移点
                curOffset += length.toLong()
            }
            //设置结尾章节
            val content = String(buffer, 0, bufferStart, charset)
            bookWordCount += content.length
            if (bufferStart > 100 || toc.isEmpty()) {
                val chapter = BookChapter()
                chapter.title = "第${blockPos}章(${chapterPos})"
                chapter.start = toc.lastOrNull()?.end ?: curOffset
                chapter.end = chapter.start!! + bufferStart
                chapter.wordCount = StringUtils.wordCountFormat(content.length)
                toc.add(chapter)
            } else {
                val wordCount = lastChapterWordCount + content.length
                toc.lastOrNull()?.let {
                    it.end = it.end!! + bufferStart
                    it.wordCount = StringUtils.wordCountFormat(wordCount)
                }
            }
        }
        return toc to bookWordCount
    }

    /**
     * 把无目录时章节的"字数"上限换算成 buffer 的字节长度上限。
     * 不同编码单个汉字占用的字节数不同：UTF-8 为 3 字节、GBK/GB18030 为 2 字节、
     * UTF-16 基本平面为 2 字节（代理对按 2 字节估算），其余单字节编码按 1 字节处理。
     */
    private fun maxLengthWithNoTocBytes(charset: Charset, chars: Int): Int {
        val name = charset.name().uppercase()
        val bytesPerChar = when {
            name.contains("UTF-8") -> 3
            name.startsWith("GB") -> 2
            name.contains("UTF-16") -> 2
            else -> 1
        }
        return chars * bytesPerChar
    }

    /** 章节内容去掉标题后是否全空白（区间版，不做 substring 拷贝，大书逐章调用）。 */
    private fun isBlankAfterTitle(content: String, from: Int, to: Int, title: String): Boolean {
        val idx = content.indexOf(title, from)
        val start = if (idx >= 0 && idx + title.length <= to) idx + title.length else from
        for (i in start until to) {
            if (!content[i].isWhitespace()) return false
        }
        return true
    }

    private fun isBlankRange(content: String, from: Int, to: Int): Boolean {
        for (i in from until to) {
            if (!content[i].isWhitespace()) return false
        }
        return true
    }

    /**
     * 区间 [from, to) 按 [charset] 编码后的字节数，不分配整章拷贝。
     * 与 String.toByteArray(charset).size 等价（非法序列同样按替换符计）。
     */
    private fun encodedByteLength(
        content: String,
        from: Int,
        to: Int,
        encoder: CharsetEncoder,
        buffer: ByteBuffer,
    ): Int {
        if (from >= to) return 0
        if (charset.name().equals("UTF-8", ignoreCase = true)) {
            var bytes = 0
            var i = from
            while (i < to) {
                val c = content[i]
                bytes += when {
                    c.code < 0x80 -> 1
                    c.code < 0x800 -> 2
                    c.isHighSurrogate() && i + 1 < to && content[i + 1].isLowSurrogate() -> {
                        i++
                        4
                    }
                    else -> 3
                }
                i++
            }
            return bytes
        }
        encoder.reset()
        val input = CharBuffer.wrap(content, from, to)
        var bytes = 0
        while (true) {
            buffer.clear()
            val result = encoder.encode(input, buffer, true)
            bytes += buffer.position()
            if (result.isUnderflow) break
        }
        while (true) {
            buffer.clear()
            val result = encoder.flush(buffer)
            bytes += buffer.position()
            if (result.isUnderflow) break
        }
        return bytes
    }

    /**
     * 获取合适的目录规则
     */
    private fun getTocRule(content: String): TxtTocRule? {
        return selectTxtTocRule(
            rules = getTocRules(),
            sample = content,
            onInvalidPattern = { tocRule, error ->
                AppLog.put("TXT目录规则正则语法错误:${tocRule.name}\n$error", error)
            },
        )
    }

    /**
     * 根据章节正则查找对应的分卷正则（搜索全部规则，含已禁用的）
     */
    private fun getVolumePattern(chapterPattern: String): Regex? {
        if (chapterPattern.isBlank()) return null
        val rule = appDb.txtTocRuleDao.all.find { it.chapterRule == chapterPattern }
        val volumeRule = rule?.volumeRule
        if (volumeRule.isNullOrBlank()) return null
        return try {
            Regex(volumeRule, RegexOption.MULTILINE)
        } catch (e: PatternSyntaxException) {
            AppLog.put("TXT分卷规则正则语法错误:${rule.name}\n$e", e)
            null
        }
    }

    /**
     * 获取启用的目录规则
     */
    private fun getTocRules(): List<TxtTocRule> {
        var rules = appDb.txtTocRuleDao.enabled
        if (appDb.txtTocRuleDao.count == 0) {
            rules = DefaultData.txtTocRules.apply {
                appDb.txtTocRuleDao.insert(*this.toTypedArray())
            }.filter {
                it.enable
            }
        }
        return rules
    }

}
