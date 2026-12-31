package dev.dsh.miuixbrowser

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.ui.graphics.Color
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * foliate epub 阅读页数据模型、预设配色与本地存储。
 * 配色预设直接对齐 Legado defaultData/readConfig.json，同时提供日/夜双态与纯暗夜预设。
 */

data class EpubThemePreset(
    val id: String,
    val name: String,
    val dayBg: String,
    val dayFg: String,
    val dayAccent: String,
    val nightBg: String,
    val nightFg: String,
    val nightAccent: String,
    val forceDark: Boolean = false,
)

val EPUB_THEME_PRESETS: List<EpubThemePreset> = listOf(
    EpubThemePreset(
        id = "legado",
        name = "跟随阅读",
        dayBg = "#EEEEEE",
        dayFg = "#3E3D3B",
        dayAccent = "#834E00",
        nightBg = "#000000",
        nightFg = "#ADADAD",
        nightAccent = "#8AB4F8",
    ),
    EpubThemePreset(
        id = "white",
        name = "纯白",
        dayBg = "#FFFFFF",
        dayFg = "#1A1A1A",
        dayAccent = "#834E00",
        nightBg = "#000000",
        nightFg = "#D8D8DC",
        nightAccent = "#8AB4F8",
    ),
    EpubThemePreset(
        id = "wechat_green",
        name = "护眼绿",
        dayBg = "#C0EDC6",
        dayFg = "#0B0B0B",
        dayAccent = "#1F6F3D",
        nightBg = "#111A13",
        nightFg = "#A7C8AD",
        nightAccent = "#6FD694",
    ),
    EpubThemePreset(
        id = "parchment",
        name = "羊皮纸",
        dayBg = "#DDC090",
        dayFg = "#3E3422",
        dayAccent = "#834E00",
        nightBg = "#27221B",
        nightFg = "#D5C7B0",
        nightAccent = "#E2AE67",
    ),
    EpubThemePreset(
        id = "grass",
        name = "青草",
        dayBg = "#C2D8AA",
        dayFg = "#2F3D22",
        dayAccent = "#3F6B28",
        nightBg = "#192218",
        nightFg = "#9FC98E",
        nightAccent = "#88C16F",
    ),
    EpubThemePreset(
        id = "sky_blue",
        name = "浅蓝",
        dayBg = "#ABCEE0",
        dayFg = "#24343D",
        dayAccent = "#1B5E8A",
        nightBg = "#151E26",
        nightFg = "#9AC0E5",
        nightAccent = "#7AB5F5",
    ),
    EpubThemePreset(
        id = "oled_black",
        name = "深邃黑",
        dayBg = "#000000",
        dayFg = "#ADADAD",
        dayAccent = "#8AB4F8",
        nightBg = "#000000",
        nightFg = "#ADADAD",
        nightAccent = "#8AB4F8",
        forceDark = true,
    ),
    EpubThemePreset(
        id = "dark_slate",
        name = "柔灰夜",
        dayBg = "#1C1C1E",
        dayFg = "#C9C9D0",
        dayAccent = "#8AB4F8",
        nightBg = "#1C1C1E",
        nightFg = "#C9C9D0",
        nightAccent = "#8AB4F8",
        forceDark = true,
    ),
)

enum class EpubPageAnim(val key: String, val label: String) {
    SIMULATION("simulation", "仿真"),
    COVER("cover", "覆盖"),
    SLIDE("slide", "滑动"),
    SCROLL("scroll", "滚动"),
    FADE("fade", "渐变"),
    NONE("none", "无动画"),
    ;

    companion object {
        fun fromKey(key: String?): EpubPageAnim = entries.firstOrNull { it.key == key } ?: SLIDE
    }
}

enum class EpubFontFamily(val key: String, val label: String) {
    SYSTEM("system", "跟随系统"),
    ORIGINAL("original", "原书字体"),
    SANS("sans", "无衬线"),
    SERIF("serif", "衬线体"),
    MONO("mono", "等宽体"),
    CUSTOM("custom", "自定义"),
    ;

    companion object {
        fun fromKey(key: String?): EpubFontFamily = entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

data class EpubLocalFontInfo(
    val fileName: String,
    val displayName: String,
    val file: File,
)

enum class EpubColumnMode(val key: String, val label: String) {
    AUTO("auto", "自动"),
    SINGLE("single", "单栏"),
    DOUBLE("double", "双栏"),
    ;

    companion object {
        fun fromKey(key: String?): EpubColumnMode = entries.firstOrNull { it.key == key } ?: AUTO
    }
}

data class EpubHighlightColor(val hex: String, val label: String, val color: Color)

val EPUB_HIGHLIGHT_COLORS: List<EpubHighlightColor> = listOf(
    EpubHighlightColor("#F7C948", "暖黄", Color(0xFFF7C948)),
    EpubHighlightColor("#5AC878", "翠绿", Color(0xFF5AC878)),
    EpubHighlightColor("#5AA9FA", "天蓝", Color(0xFF5AA9FA)),
    EpubHighlightColor("#F4789B", "桃粉", Color(0xFFF4789B)),
)

data class EpubBaseStyle(
    val dark: Boolean,
    val backgroundCss: String,
    val foregroundCss: String,
    val fontSize: Int,
    val lineHeight: Double,
)

data class EpubResolvedVisual(
    val dark: Boolean,
    val background: Color,
    val foreground: Color,
    val accent: Color,
    val backgroundCss: String,
    val foregroundCss: String,
    val accentCss: String,
)

data class EpubReaderConfig(
    val presetId: String = "legado",
    val darkMode: Boolean = false,
    val fontSize: Int = 20,
    val lineHeight: Float = 1.6f,
    val paragraphSpacing: Float = 0.4f,
    val imageSpacing: Int = 12,
    val marginV: Int = 32,
    val marginH: Int = 6,
    val fontFamily: EpubFontFamily = EpubFontFamily.SYSTEM,
    val customFontFile: String = "",
    val customFontName: String = "",
    val fontWeight: Int = 400,
    val textAlign: String = "justify",
    val pageAnim: EpubPageAnim = EpubPageAnim.SLIDE,
    val columns: EpubColumnMode = EpubColumnMode.AUTO,
    val brightnessAuto: Boolean = true,
    val brightness: Int = 65,
    val eyeProtection: Boolean = false,
    val keepScreenOn: Boolean = true,
    val purifyEnabled: Boolean = true,
    val ttsRate: Float = 1.0f,
) {
    fun resolveVisual(legadoBase: EpubBaseStyle): EpubResolvedVisual {
        val preset = EPUB_THEME_PRESETS.firstOrNull { it.id == presetId }
            ?: EPUB_THEME_PRESETS.first()
        val effectiveDark = preset.forceDark || darkMode
        val bgCss: String
        val fgCss: String
        val accentCss: String
        if (preset.id == "legado") {
            if (effectiveDark == legadoBase.dark) {
                bgCss = legadoBase.backgroundCss
                fgCss = legadoBase.foregroundCss
                accentCss = if (effectiveDark) "#8AB4F8" else "#834E00"
            } else if (effectiveDark) {
                bgCss = preset.nightBg
                fgCss = preset.nightFg
                accentCss = preset.nightAccent
            } else {
                bgCss = preset.dayBg
                fgCss = preset.dayFg
                accentCss = preset.dayAccent
            }
        } else if (effectiveDark) {
            bgCss = preset.nightBg
            fgCss = preset.nightFg
            accentCss = preset.nightAccent
        } else {
            bgCss = preset.dayBg
            fgCss = preset.dayFg
            accentCss = preset.dayAccent
        }
        return EpubResolvedVisual(
            dark = effectiveDark,
            background = parseHexColor(bgCss, if (effectiveDark) Color.Black else Color(0xFFEEEEEE)),
            foreground = parseHexColor(fgCss, if (effectiveDark) Color(0xFFADADAD) else Color(0xFF3E3D3B)),
            accent = parseHexColor(accentCss, if (effectiveDark) Color(0xFF8AB4F8) else Color(0xFF834E00)),
            backgroundCss = bgCss,
            foregroundCss = fgCss,
            accentCss = accentCss,
        )
    }

    fun toJsStyleJson(
        visual: EpubResolvedVisual,
        insetTop: Int = 0,
        insetBottom: Int = 0,
        insetLeft: Int = 0,
        insetRight: Int = 0,
        customFontUrl: String = "",
    ): String = JSONObject()
        .put("dark", visual.dark)
        .put("background", visual.backgroundCss)
        .put("foreground", visual.foregroundCss)
        .put("accent", visual.accentCss)
        .put("fontSize", fontSize)
        .put("lineHeight", lineHeight.toDouble())
        .put("paragraphSpacing", paragraphSpacing.toDouble())
        .put("imageSpacing", imageSpacing)
        .put("marginV", marginV)
        .put("marginH", marginH)
        .put("fontFamily", fontFamily.key)
        .put("customFontUrl", customFontUrl)
        .put("customFontName", customFontName)
        .put("fontWeight", fontWeight)
        .put("textAlign", textAlign)
        .put("pageAnim", pageAnim.key)
        .put("columns", columns.key)
        .put("insetTop", insetTop)
        .put("insetBottom", insetBottom)
        .put("insetLeft", insetLeft)
        .put("insetRight", insetRight)
        .toString()

    companion object {
        private const val PREFS = "mafari_settings"

        fun load(context: Context, legadoBase: EpubBaseStyle): EpubReaderConfig {
            val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val savedFont = p.getInt("epub_font_size", -1)
            val savedLh = p.getFloat("epub_line_height", -1f)
            val savedDark = if (p.contains("epub_dark_mode")) {
                p.getBoolean("epub_dark_mode", legadoBase.dark)
            } else {
                legadoBase.dark
            }
            // 默认跟随系统字体；若旧版仅因修改字号等隐式落盘了 "original"，首次升级自动迁到跟随系统。
            val fontExplicit = p.getBoolean("epub_font_explicit", false)
            val rawFamily = p.getString("epub_font_family", null)
            val resolvedFamily = when {
                rawFamily == null -> EpubFontFamily.SYSTEM
                !fontExplicit && rawFamily == "original" -> EpubFontFamily.SYSTEM
                else -> EpubFontFamily.fromKey(rawFamily)
            }
            val customFile = p.getString("epub_custom_font_file", "").orEmpty()
            val customName = p.getString("epub_custom_font_name", "").orEmpty()
            val effectiveFamily = if (resolvedFamily == EpubFontFamily.CUSTOM &&
                (customFile.isBlank() || EpubFontStore.resolveFontFile(context, customFile) == null)
            ) {
                EpubFontFamily.SYSTEM
            } else {
                resolvedFamily
            }
            return EpubReaderConfig(
                presetId = p.getString("epub_preset_id", "legado") ?: "legado",
                darkMode = savedDark,
                fontSize = (if (savedFont > 0) savedFont else legadoBase.fontSize).coerceIn(13, 34),
                lineHeight = (if (savedLh > 0f) savedLh else legadoBase.lineHeight.toFloat())
                    .coerceIn(1.2f, 2.4f),
                paragraphSpacing = p.getFloat("epub_para_spacing", 0.4f).coerceIn(0.2f, 1.4f),
                imageSpacing = p.getInt("epub_image_spacing", 12).coerceIn(0, 48),
                marginV = p.getInt("epub_margin_v", 32).coerceIn(16, 64),
                marginH = p.getInt("epub_margin_h", 6).coerceIn(2, 14),
                fontFamily = effectiveFamily,
                customFontFile = customFile,
                customFontName = customName,
                fontWeight = p.getInt("epub_font_weight", 400).coerceIn(300, 700),
                textAlign = p.getString("epub_text_align", "justify") ?: "justify",
                pageAnim = EpubPageAnim.fromKey(p.getString("epub_page_anim", "slide")),
                columns = EpubColumnMode.fromKey(p.getString("epub_columns", "auto")),
                brightnessAuto = p.getBoolean("epub_brightness_auto", true),
                brightness = p.getInt("epub_brightness", 65).coerceIn(5, 100),
                eyeProtection = p.getBoolean("epub_eye_protection", false),
                keepScreenOn = p.getBoolean("epub_keep_screen_on", true),
                purifyEnabled = p.getBoolean("epub_purify", true),
                ttsRate = p.getFloat("epub_tts_rate", 1.0f).coerceIn(0.75f, 2.0f),
            )
        }

        fun save(context: Context, cfg: EpubReaderConfig, markFontExplicit: Boolean = false) {
            val ed = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString("epub_preset_id", cfg.presetId)
                .putBoolean("epub_dark_mode", cfg.darkMode)
                .putInt("epub_font_size", cfg.fontSize)
                .putFloat("epub_line_height", cfg.lineHeight)
                .putFloat("epub_para_spacing", cfg.paragraphSpacing)
                .putInt("epub_image_spacing", cfg.imageSpacing)
                .putInt("epub_margin_v", cfg.marginV)
                .putInt("epub_margin_h", cfg.marginH)
                .putString("epub_font_family", cfg.fontFamily.key)
                .putString("epub_custom_font_file", cfg.customFontFile)
                .putString("epub_custom_font_name", cfg.customFontName)
                .putInt("epub_font_weight", cfg.fontWeight)
                .putString("epub_text_align", cfg.textAlign)
                .putString("epub_page_anim", cfg.pageAnim.key)
                .putString("epub_columns", cfg.columns.key)
                .putBoolean("epub_brightness_auto", cfg.brightnessAuto)
                .putInt("epub_brightness", cfg.brightness)
                .putBoolean("epub_eye_protection", cfg.eyeProtection)
                .putBoolean("epub_keep_screen_on", cfg.keepScreenOn)
                .putBoolean("epub_purify", cfg.purifyEnabled)
                .putFloat("epub_tts_rate", cfg.ttsRate)
            if (markFontExplicit) ed.putBoolean("epub_font_explicit", true)
            ed.apply()
        }
    }
}

data class EpubTocEntry(val label: String, val href: String, val depth: Int)

data class EpubBookmark(
    val cfi: String,
    val chapter: String,
    val snippet: String,
    val fraction: Float,
    val createdAt: Long,
)

data class EpubAnnotation(
    val cfi: String,
    val text: String,
    val note: String,
    val color: String,
    val style: String, // "highlight" | "underline"
    val chapter: String,
    val createdAt: Long,
) {
    fun toJsObject(): JSONObject = JSONObject()
        .put("value", cfi)
        .put("color", color)
        .put("style", style)
        .put("note", note)
        .put("text", text)
        .put("chapter", chapter)
}

data class EpubSearchResult(
    val cfi: String,
    val label: String,
    val pre: String,
    val match: String,
    val post: String,
)

data class EpubSelectionState(
    val cfi: String,
    val text: String,
    val rawText: String = text,
    val x: Float,
    val y: Float,
)

/**
 * 本地自定义字体存储：与 Legado 复用同一私有目录 `Android/data/{pkg}/files/font`，
 * 导入一次同时在 TXT 与 foliate 阅读页可见，且无需持久化外部存储权限。
 */
object EpubFontStore {
    private val SUPPORTED_EXTS = setOf("ttf", "otf", "woff", "woff2", "ttc")

    fun fontDir(context: Context): File =
        (context.getExternalFilesDir(null)?.let { File(it, "font") }
            ?: File(context.filesDir, "font")).also {
            if (!it.exists()) it.mkdirs()
        }

    fun isSupportedFontName(name: String): Boolean {
        val ext = name.substringAfterLast('.', "").lowercase()
        return ext in SUPPORTED_EXTS
    }

    fun mimeTypeFor(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
        "otf" -> "font/otf"
        "woff" -> "font/woff"
        "woff2" -> "font/woff2"
        else -> "font/ttf"
    }

    fun listFonts(context: Context): List<EpubLocalFontInfo> {
        val dir = fontDir(context)
        val files = dir.listFiles()?.filter { it.isFile && isSupportedFontName(it.name) }.orEmpty()
        return files.sortedBy { it.name.lowercase() }.map { f ->
            EpubLocalFontInfo(
                fileName = f.name,
                displayName = f.name.substringBeforeLast('.'),
                file = f,
            )
        }
    }

    fun resolveFontFile(context: Context, fileName: String): File? {
        val safeName = File(fileName).name
        if (safeName.isBlank() || safeName != fileName || !isSupportedFontName(safeName)) return null
        val f = File(fontDir(context), safeName)
        return f.takeIf { it.isFile && it.canRead() }
    }

    fun importFont(context: Context, uri: Uri): EpubLocalFontInfo? {
        val displayName = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
        }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
            ?: return null
        val safeName = File(displayName).name
        if (!isSupportedFontName(safeName)) return null
        val target = File(fontDir(context), safeName)
        val ok = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            } != null
        }.getOrDefault(false)
        if (!ok || !target.isFile || target.length() <= 0L) {
            runCatching { target.delete() }
            return null
        }
        return EpubLocalFontInfo(
            fileName = safeName,
            displayName = safeName.substringBeforeLast('.'),
            file = target,
        )
    }

    fun deleteFont(context: Context, fileName: String): Boolean {
        val f = resolveFontFile(context, fileName) ?: return false
        return runCatching { f.delete() }.getOrDefault(false)
    }
}

/** 空间隔离的书签与高亮笔记存储（普通 / 隐私空间分开落盘）。 */
object EpubBookDataStore {
    private fun bookmarkPrefs(context: Context, space: Int): SharedPreferences =
        context.getSharedPreferences(
            if (space == 1) "epub_bookmarks_private" else "epub_bookmarks",
            Context.MODE_PRIVATE,
        )

    private fun annotationPrefs(context: Context, space: Int): SharedPreferences =
        context.getSharedPreferences(
            if (space == 1) "epub_annotations_private" else "epub_annotations",
            Context.MODE_PRIVATE,
        )

    fun loadBookmarks(context: Context, space: Int, bookKey: String): List<EpubBookmark> {
        val raw = bookmarkPrefs(context, space).getString(bookKey, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val cfi = o.optString("cfi")
                    if (cfi.isBlank()) continue
                    add(
                        EpubBookmark(
                            cfi = cfi,
                            chapter = o.optString("chapter"),
                            snippet = o.optString("snippet"),
                            fraction = o.optDouble("fraction", 0.0).toFloat(),
                            createdAt = o.optLong("createdAt", 0L),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveBookmarks(
        context: Context,
        space: Int,
        bookKey: String,
        items: List<EpubBookmark>,
    ) {
        val arr = JSONArray()
        items.forEach { b ->
            arr.put(
                JSONObject()
                    .put("cfi", b.cfi)
                    .put("chapter", b.chapter)
                    .put("snippet", b.snippet)
                    .put("fraction", b.fraction.toDouble())
                    .put("createdAt", b.createdAt),
            )
        }
        bookmarkPrefs(context, space).edit().putString(bookKey, arr.toString()).apply()
    }

    fun loadAnnotations(context: Context, space: Int, bookKey: String): List<EpubAnnotation> {
        val raw = annotationPrefs(context, space).getString(bookKey, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val cfi = o.optString("cfi")
                    if (cfi.isBlank()) continue
                    add(
                        EpubAnnotation(
                            cfi = cfi,
                            text = o.optString("text"),
                            note = o.optString("note"),
                            color = o.optString("color", "#F7C948"),
                            style = o.optString("style", "highlight"),
                            chapter = o.optString("chapter"),
                            createdAt = o.optLong("createdAt", 0L),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveAnnotations(
        context: Context,
        space: Int,
        bookKey: String,
        items: List<EpubAnnotation>,
    ) {
        val arr = JSONArray()
        items.forEach { a ->
            arr.put(
                JSONObject()
                    .put("cfi", a.cfi)
                    .put("text", a.text)
                    .put("note", a.note)
                    .put("color", a.color)
                    .put("style", a.style)
                    .put("chapter", a.chapter)
                    .put("createdAt", a.createdAt),
            )
        }
        annotationPrefs(context, space).edit().putString(bookKey, arr.toString()).apply()
    }
}

fun parseHexColor(hex: String, fallback: Color): Color = runCatching {
    Color(android.graphics.Color.parseColor(hex))
}.getOrDefault(fallback)
