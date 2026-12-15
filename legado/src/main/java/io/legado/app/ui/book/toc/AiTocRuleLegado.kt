package io.legado.app.ui.book.toc

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.legado.app.data.entities.Book
import io.legado.app.model.localBook.LocalBook
import io.legado.app.ui.widget.components.alert.AppAlertDialog
import io.legado.app.ui.widget.components.text.AppText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

/* AI 目录规则（Legado 入口，v1.9.1 自 Marea 自有 TxtReader 迁入）：
 * OpenAI 兼容接口，配置读 Marea 设置「AI 配置」组同 prefs（mafari_settings）；
 * 未配置零网络，只发开头样本行不发整本，Key 不进日志。 */

internal object MareaAiConfig {
    private const val PREFS = "mafari_settings"
    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    // 服务商预设与 Marea 设置 AiConfig.PROVIDERS 保持一致；ai_base_url 已同步生效地址，此处兜底解析
    private val providerBaseUrls = mapOf(
        "deepseek" to "https://api.deepseek.com/v1",
        "openai" to "https://api.openai.com/v1",
        "qwen" to "https://dashscope.aliyuncs.com/compatible-mode/v1",
        "kimi" to "https://api.moonshot.cn/v1",
        "zhipu" to "https://open.bigmodel.cn/api/paas/v4",
        "siliconflow" to "https://api.siliconflow.cn/v1",
        "openrouter" to "https://openrouter.ai/api/v1",
    )
    fun baseUrl(context: Context): String =
        providerBaseUrls[prefs(context).getString("ai_provider", "").orEmpty()]
            ?: prefs(context).getString("ai_base_url", "").orEmpty()
    fun apiKey(context: Context): String = prefs(context).getString("ai_api_key", "").orEmpty()
    fun model(context: Context): String = prefs(context).getString("ai_model", "").orEmpty()
    fun configured(context: Context): Boolean =
        baseUrl(context).isNotBlank() && apiKey(context).isNotBlank() && model(context).isNotBlank()
}

internal object AiTocRuleLegado {
    data class Result(val pattern: String, val chapterCount: Int, val firstTitles: List<String>)

    /** 流式读本地 txt：抽开头样本行 + 全文行数（试切分母），不整本进内存。 */
    private fun readSampleAndCount(book: Book): Pair<String, Int> {
        val out = StringBuilder()
        var sampleLines = 0
        var totalLines = 0
        var seen = 0
        LocalBook.getBookInputStream(book).use { input ->
            BufferedReader(InputStreamReader(input, book.fileCharset())).use { reader ->
                while (true) {
                    val raw = reader.readLine() ?: break
                    totalLines++
                    if (seen >= 400 || sampleLines >= 120 || out.length >= 6000) continue
                    seen++
                    val line = raw.trim()
                    if (line.isEmpty()) continue
                    val keep = when {
                        line.length <= 60 -> line
                        sampleLines < 10 -> line.take(60) + "…"
                        else -> continue
                    }
                    out.append(keep).append('\n')
                    sampleLines++
                }
            }
        }
        return out.toString() to totalLines
    }

    /** 本地试切：流式逐行匹配，10 秒熔断，收集章数与前 5 章标题。 */
    private fun trialSplit(book: Book, pattern: String): Pair<Int, List<String>>? {
        val regex = runCatching { Regex(pattern, RegexOption.MULTILINE) }.getOrNull() ?: return null
        var count = 0
        val titles = ArrayList<String>()
        val deadline = System.currentTimeMillis() + 10_000
        LocalBook.getBookInputStream(book).use { input ->
            BufferedReader(InputStreamReader(input, book.fileCharset())).use { reader ->
                while (true) {
                    val raw = reader.readLine() ?: break
                    if (count % 2000 == 0 && System.currentTimeMillis() > deadline) return null
                    val line = raw.trim()
                    if (line.isEmpty() || line.length > 200) continue
                    if (regex.containsMatchIn(line)) {
                        count++
                        if (titles.size < 5) titles += line
                    }
                }
            }
        }
        return count to titles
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
        val fence = Regex("```(?:regex|regexp)?\\s*\\n?([\\s\\S]*?)```").find(text)
        if (fence != null) text = fence.groupValues[1].trim()
        return text.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() }.orEmpty()
            .removeSurrounding("`").removeSurrounding("\"")
    }

    private fun chat(context: Context, userPrompt: String): String {
        val base = MareaAiConfig.baseUrl(context).trimEnd('/')
        val url = if (base.endsWith("/chat/completions")) base else "$base/chat/completions"
        val body = JSONObject()
            .put("model", MareaAiConfig.model(context))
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
            setRequestProperty("Authorization", "Bearer " + MareaAiConfig.apiKey(context))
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

    suspend fun recognize(context: Context, book: Book): Result {
        val (sample, totalLines) = withContext(Dispatchers.IO) { readSampleAndCount(book) }
        var feedback: String? = null
        var lastError: String? = null
        repeat(2) {
            val pattern = withContext(Dispatchers.IO) { chat(context, prompt(sample, feedback)) }
            if (runCatching { Regex(pattern) }.isFailure) {
                feedback = "正则无法编译：$pattern"
                lastError = feedback
                return@repeat
            }
            val trial = withContext(Dispatchers.IO) { trialSplit(book, pattern) }
            if (trial == null) {
                feedback = "匹配耗时过长（疑似灾难性回溯）：$pattern"
                lastError = feedback
                return@repeat
            }
            val (count, titles) = trial
            val abnormal = count == 0 || (totalLines > 0 && count > totalLines / 5)
            if (!abnormal) return Result(pattern, count, titles)
            feedback = if (count == 0) {
                "匹配到 0 章：$pattern"
            } else {
                "匹配到 $count 章，异常多（正文行被误匹配）：$pattern"
            }
            lastError = feedback
        }
        error(lastError ?: "AI 识别失败")
    }
}

/** Legado 目录页「AI 识别目录规则」弹窗流：确认发送样本 → 试切预览 → 存为本书规则。 */
@Composable
internal fun AiTocRuleDialogs(
    book: Book,
    showConfirm: Boolean,
    onDismissConfirm: () -> Unit,
    onApplyRule: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<AiTocRuleLegado.Result?>(null) }

    AppAlertDialog(
        show = showConfirm,
        onDismissRequest = onDismissConfirm,
        title = "AI 识别目录规则",
        text = "将把本书开头样本行（最多 120 行、6000 字，只含短行与少量正文开头）发送到你配置的接口：\n" +
            MareaAiConfig.baseUrl(context) + "\n模型：" + MareaAiConfig.model(context) +
            "\n不会发送整本书。确认发送？",
        confirmText = if (busy) "识别中…" else "发送样本",
        confirmEnabled = !busy,
        onConfirm = {
            busy = true
            scope.launch {
                runCatching { AiTocRuleLegado.recognize(context, book) }
                    .onSuccess { result = it; onDismissConfirm() }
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
        dismissText = "取消",
        onDismiss = onDismissConfirm,
    )

    result?.let { r ->
        AppAlertDialog(
            show = true,
            onDismissRequest = { result = null },
            title = "试切预览",
            content = {
                Column {
                    AppText("切出 ${r.chapterCount} 章，前几章：")
                    Spacer(Modifier.height(6.dp))
                    r.firstTitles.forEach { AppText(it) }
                    Spacer(Modifier.height(10.dp))
                    AppText(r.pattern)
                }
            },
            confirmText = "存为本书规则",
            onConfirm = {
                onApplyRule(r.pattern)
                result = null
            },
            dismissText = "放弃",
            onDismiss = { result = null },
        )
    }
}
