package io.legado.app.model.localBook

import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookChapter
import java.util.zip.ZipInputStream

/**
 * doc/docx 在 Legado 侧的兜底解析：正常打开走 Marea DocReaderActivity
 * （docx-preview 渲染），这里只给书架目录/私密书 Legado 阅读提供
 * 单章 + 纯文本正文，避免 TextFile 把二进制当 txt 解出乱码。
 */
object DocFile {

    fun getChapterList(book: Book): ArrayList<BookChapter> {
        return arrayListOf(
            BookChapter(
                url = book.bookUrl,
                title = book.name.ifBlank { book.originName.substringBeforeLast('.') },
                bookUrl = book.bookUrl,
                index = 0,
            )
        )
    }

    fun getContent(book: Book): String? {
        val bytes = runCatching {
            LocalBook.getBookInputStream(book).use { it.readBytes() }
        }.getOrNull() ?: return null
        val isZip = bytes.size > 4 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()
        val text = if (isZip) extractDocxText(bytes) else extractDocText(bytes)
        return text.ifBlank { null }
    }

    private fun extractDocxText(bytes: ByteArray): String {
        val xml = runCatching {
            ZipInputStream(bytes.inputStream()).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (entry.name == "word/document.xml") {
                        return@use zip.readBytes().toString(Charsets.UTF_8)
                    }
                    entry = zip.nextEntry
                }
                ""
            }
        }.getOrDefault("")
        if (xml.isEmpty()) return ""
        return xml
            .replace(Regex("</w:p>"), "\n\n")
            .replace(Regex("<w:br[^>]*/>"), "\n")
            .replace(Regex("<[^>]+>"), "")
            .replace("&lt;", "<").replace("&gt;", ">")
            .replace("&quot;", "\"").replace("&apos;", "'")
            .replace("&amp;", "&")
            .lines().map { it.trim() }.filter { it.isNotEmpty() }
            .joinToString("\n\n")
    }

    private fun extractDocText(bytes: ByteArray): String {
        val out = mutableListOf<String>()
        val run = StringBuilder()
        fun flush() {
            val s = run.toString().trim()
            if (s.length >= 2) out.add(s)
            run.clear()
        }
        var i = 0
        while (i + 1 < bytes.size) {
            val code = (bytes[i].toInt() and 0xFF) or ((bytes[i + 1].toInt() and 0xFF) shl 8)
            val ok = code == 0x0D || code == 0x0A || code == 0x09 ||
                (code in 0x20 until 0xD800) || (code in 0xE000 until 0xFFFE)
            if (ok) {
                run.append(if (code == 0x0D || code == 0x0A) '\n' else code.toChar())
            } else {
                flush()
            }
            i += 2
        }
        flush()
        return out.filter { s -> s.any { it in '\u4e00'..'\u9fff' || it.isLetter() } }
            .joinToString("\n\n")
    }
}
