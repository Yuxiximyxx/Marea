package dev.dsh.miuixbrowser

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.net.HttpURLConnection
import java.net.URL

/* AI 目录规则（OpenAI 兼容接口）：未配置零网络；只发开头样本行，不发整本。
 * API Key 只存本机 prefs，不进日志与诊断导出（Diag 只打包运行日志与崩溃堆栈）。 */

object AiConfig {
    private const val PREFS = "mafari_settings"
    fun baseUrl(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("ai_base_url", "").orEmpty()
    fun apiKey(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("ai_api_key", "").orEmpty()
    fun model(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("ai_model", "").orEmpty()
    fun save(context: Context, baseUrl: String, apiKey: String, model: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("ai_base_url", baseUrl.trim())
            .putString("ai_api_key", apiKey.trim())
            .putString("ai_model", model.trim())
            .apply()
    }
    fun configured(context: Context): Boolean =
        baseUrl(context).isNotBlank() && apiKey(context).isNotBlank() && model(context).isNotBlank()
}

object AiTocRule {
    /** 抽开头样本：前 400 段里的短行（疑似标题）+ 少量正文行，总长封顶 6000 字。 */
    fun sampleOf(paragraphs: List<String>): String {
        val out = StringBuilder()
        var lines = 0
        for (p in paragraphs.take(400)) {
            if (lines >= 120 || out.length >= 6000) break
            val line = p.trim()
            if (line.isEmpty()) continue
            // 短行全留（标题候选），长行只留前几条作正文对照并截断
            val keep = when {
                line.length <= 60 -> line
                lines < 10 -> line.take(60) + "…"
                else -> continue
            }
            out.append(keep).append('\n')
            lines++
        }
        return out.toString()
    }

    private fun prompt(sample: String, feedback: String?): String = buildString {
        appendLine("下面是一本 TXT 小说开头的样本行（每行一段）。请归纳出能匹配全部章节标题行的正则表达式。")
        appendLine("要求：")
        appendLine("1. 只返回一条正则，不要解释、不要代码块。")
        appendLine("2. 兼容 Java/Kotlin Regex，按行匹配（MULTILINE），用 ^ 与 $ 锚定整行。")
        appendLine("3. 避免灾难性回溯：不用嵌套量词，不用无界 .* 跨长文本，量词给出上限。")
        appendLine("4. 只匹配标题行，不要匹配正文行。")
        if (feedback != null) appendLine("上一条正则的问题：$feedback 请修正后只返回新正则。")
        appendLine("样本：")
        append(sample)
    }

    private fun extractPattern(raw: String): String {
        var text = raw.trim()
        // 容忍代码块包裹与前后闲话：取第一个代码块或首个非空行
        val fence = Regex("```(?:regex|regexp)?\\s*\\n?([\\s\\S]*?)```").find(text)
        if (fence != null) text = fence.groupValues[1].trim()
        return text.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() }.orEmpty()
            .removeSurrounding("`").removeSurrounding("\"")
    }

    private fun chat(context: Context, userPrompt: String): String {
        val base = AiConfig.baseUrl(context).trimEnd('/')
        val url = if (base.endsWith("/chat/completions")) base else "$base/chat/completions"
        val body = JSONObject()
            .put("model", AiConfig.model(context))
            .put("temperature", 0)
            .put(
                "messages",
                JSONArray()
                    .put(JSONObject().put("role", "system").put("content", "你是正则表达式专家，只输出正则本身。"))
                    .put(JSONObject().put("role", "user").put("content", userPrompt)),
            )
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 60_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Authorization", "Bearer " + AiConfig.apiKey(context))
        }
        try {
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) error("接口返回 $code")
            val content = JSONObject(text)
                .getJSONArray("choices").getJSONObject(0)
                .getJSONObject("message").getString("content")
            return extractPattern(content)
        } finally {
            conn.disconnect()
        }
    }

    data class Result(val pattern: String, val chapters: List<TxtChapter>)

    /** 调接口归纳正则并本地试切；匹配 0 或异常多自动回喂一轮。耗时熔断 10 秒。 */
    suspend fun recognize(context: Context, paragraphs: List<String>): Result {
        val sample = sampleOf(paragraphs)
        var feedback: String? = null
        var lastError: String? = null
        repeat(2) {
            val pattern = withContext(Dispatchers.IO) { chat(context, prompt(sample, feedback)) }
            if (!TxtTocRules.isValidPattern(pattern)) {
                feedback = "正则无法编译：$pattern"
                lastError = feedback
                return@repeat
            }
            val chapters = withTimeoutOrNull(10_000) {
                withContext(Dispatchers.Default) {
                    TxtChapters.split(
                        paragraphs,
                        listOf(TxtTocRule(id = -1, name = "AI", pattern = pattern, enabled = true)),
                    )
                }
            }
            if (chapters == null) {
                feedback = "匹配耗时过长（疑似灾难性回溯）：$pattern"
                lastError = feedback
                return@repeat
            }
            val abnormal = chapters.isEmpty() || chapters.size > paragraphs.size / 5
            if (!abnormal) return Result(pattern, chapters)
            feedback = if (chapters.isEmpty()) {
                "匹配到 0 章：$pattern"
            } else {
                "匹配到 ${chapters.size} 章，异常多（正文行被误匹配）：$pattern"
            }
            lastError = feedback
        }
        error(lastError ?: "AI 识别失败")
    }
}

/** 本书目录规则页的「AI 识别目录规则」入口卡。 */
@Composable
internal fun AiTocRuleCard(book: TxtBook, onAddRule: (TxtTocRule) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showConfirm by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<AiTocRule.Result?>(null) }

    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = !busy) {
                if (!AiConfig.configured(context)) {
                    Toast.makeText(context, "先在设置 → AI 配置里填接口地址、Key 与模型", Toast.LENGTH_LONG).show()
                } else {
                    showConfirm = true
                }
            },
        insideMargin = androidx.compose.foundation.layout.PaddingValues(14.dp),
    ) {
        Column {
            Text(
                text = if (busy) "AI 识别中…" else "✨ AI 识别目录规则",
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = MiuixTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "抽取本书开头样本行发给你配置的接口，归纳正则后本地试切预览",
                fontSize = 12.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }

    AppGlassDialog(
        show = showConfirm,
        title = "AI 识别目录规则",
        backdrop = null,
        onDismissRequest = { showConfirm = false },
    ) {
        Column(Modifier.fillMaxWidth()) {
            Text(
                text = "将把本书开头样本行（最多 120 行、6000 字，只含短行与少量正文开头）发送到你配置的接口：\n" +
                    AiConfig.baseUrl(context) + "\n模型：" + AiConfig.model(context) +
                    "\n不会发送整本书。确认发送？",
                fontSize = 14.sp,
                color = MiuixTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth()) {
                AppDialogButton(onClick = { showConfirm = false }, modifier = Modifier.weight(1f)) {
                    Text(text = "取消", style = MiuixTheme.textStyles.button)
                }
                Spacer(Modifier.padding(horizontal = 6.dp))
                AppDialogButton(
                    onClick = {
                        showConfirm = false
                        busy = true
                        scope.launch {
                            runCatching { AiTocRule.recognize(context, book.paragraphs) }
                                .onSuccess { result = it }
                                .onFailure {
                                    Toast.makeText(
                                        context,
                                        "AI 识别失败：" + (it.message ?: "未知错误"),
                                        Toast.LENGTH_LONG,
                                    ).show()
                                }
                            busy = false
                        }
                    },
                    modifier = Modifier.weight(1f),
                    role = top.yukonga.miuix.kmp.glass.GlassDialogButtonRole.Primary,
                ) {
                    Text(text = "发送样本", style = MiuixTheme.textStyles.button)
                }
            }
        }
    }

    result?.let { r ->
        AppGlassDialog(
            show = true,
            title = "试切预览",
            backdrop = null,
            onDismissRequest = { result = null },
        ) {
            Column(Modifier.fillMaxWidth()) {
                Text(
                    text = "切出 ${r.chapters.size} 章，前几章：",
                    fontSize = 14.sp,
                    color = MiuixTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(6.dp))
                r.chapters.take(5).forEach { chapter ->
                    Text(
                        text = chapter.title,
                        fontSize = 13.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = r.pattern,
                    fontSize = 12.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.height(16.dp))
                Row(Modifier.fillMaxWidth()) {
                    AppDialogButton(onClick = { result = null }, modifier = Modifier.weight(1f)) {
                        Text(text = "放弃", style = MiuixTheme.textStyles.button)
                    }
                    Spacer(Modifier.padding(horizontal = 6.dp))
                    AppDialogButton(
                        onClick = {
                            onAddRule(
                                TxtTocRule(
                                    id = System.currentTimeMillis(),
                                    name = "AI 识别",
                                    pattern = r.pattern,
                                    enabled = true,
                                ),
                            )
                            result = null
                            Toast.makeText(context, "已存为本书目录规则并应用", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.weight(1f),
                        role = top.yukonga.miuix.kmp.glass.GlassDialogButtonRole.Primary,
                    ) {
                        Text(text = "存为本书规则", style = MiuixTheme.textStyles.button)
                    }
                }
            }
        }
    }
}
