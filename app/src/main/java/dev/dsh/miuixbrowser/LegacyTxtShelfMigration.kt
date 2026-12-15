package dev.dsh.miuixbrowser

import android.content.Context
import android.net.Uri
import io.legado.app.help.MareaSpace
import io.legado.app.model.localBook.LocalBook
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONArray

/* v1.9.1 删 Marea 自有 TXT 阅读器/书架前的一次性数据迁移：
 * 自有书架记录（marea_txt_bookshelf[_private] 的 books：uri/name/key）逐本
 * 经 Legado LocalBook.importFile 入 Legado 书架（按原空间落架）；
 * 阅读进度（marea_txt_reader[_private] 的 p_<key>：paragraph|offset|charOffset|encoding|total）
 * 按段落比例近似映射到 Legado 章节序号。原 prefs 不删除、留作备份；
 * 迁移标记落 mafari_settings，成功后不再重复；单本失败不阻断其余、标记不落下次重试。 */
object LegacyTxtShelfMigration {

    @Volatile
    private var running = false

    fun runIfNeeded(context: Context, scope: CoroutineScope) {
        val appContext = context.applicationContext
        val flagPrefs = appContext.getSharedPreferences("mafari_settings", Context.MODE_PRIVATE)
        if (flagPrefs.getBoolean("legacy_txt_shelf_migrated", false) || running) return
        running = true
        scope.launch(Dispatchers.IO) {
            try {
                var allOk = true
                var migrated = 0
                val previousSpace = MareaSpace.currentSpace
                for (space in listOf(0, 1)) {
                    val shelfPrefs = appContext.getSharedPreferences(
                        if (space == 1) "marea_txt_bookshelf_private" else "marea_txt_bookshelf",
                        Context.MODE_PRIVATE,
                    )
                    val raw = shelfPrefs.getString("books", null) ?: continue
                    val array = runCatching { JSONArray(raw) }.getOrNull() ?: continue
                    if (array.length() == 0) continue
                    val progressPrefs = appContext.getSharedPreferences(
                        if (space == 1) "marea_txt_reader_private" else "marea_txt_reader",
                        Context.MODE_PRIVATE,
                    )
                    MareaSpace.applySpace(space)
                    for (i in 0 until array.length()) {
                        val entry = array.optJSONObject(i) ?: continue
                        val uriText = entry.optString("uri")
                        val key = entry.optString("key")
                        if (uriText.isBlank()) continue
                        runCatching {
                            val book = LocalBook.importFile(Uri.parse(uriText))
                            // 进度近似映射：段落比例 → 章节序号（仅当 Legado 侧尚无进度时）
                            val progressRaw = if (key.isNotBlank()) {
                                progressPrefs.getString("p_$key", null)
                            } else {
                                null
                            }
                            val parts = progressRaw?.split('|').orEmpty()
                            val paragraph = parts.getOrNull(0)?.toIntOrNull() ?: 0
                            val total = parts.getOrNull(4)?.toIntOrNull() ?: 0
                            if (paragraph > 0 && total > 0 && book.durChapterIndex <= 0) {
                                val chapters = LocalBook.getChapterList(book)
                                if (chapters.isNotEmpty()) {
                                    val ratio = paragraph.toDouble() / total.toDouble()
                                    book.durChapterIndex =
                                        (ratio * chapters.size).toInt()
                                            .coerceIn(0, chapters.size - 1)
                                    book.durChapterTitle =
                                        chapters[book.durChapterIndex].title
                                    book.totalChapterNum = chapters.size
                                    book.save()
                                }
                            }
                            migrated++
                        }.onFailure {
                            allOk = false
                            Diag.log(
                                "legacy-txt-migration: space=$space uri=$uriText failed\n" +
                                    it.stackTraceToString(),
                            )
                        }
                    }
                }
                MareaSpace.applySpace(previousSpace)
                if (allOk) {
                    flagPrefs.edit().putBoolean("legacy_txt_shelf_migrated", true).apply()
                }
                Diag.log("legacy-txt-migration: done migrated=$migrated allOk=$allOk")
            } finally {
                running = false
            }
        }
    }
}
