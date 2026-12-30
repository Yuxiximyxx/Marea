package dev.dsh.miuixbrowser

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/* AI 配置（Marea 设置「AI 配置」组）：常用服务商选择 + API Key + 模型选择。
 * 接口地址由服务商预设，选「自定义」才手填 baseURL；填完 Key 自动调 /models 获取模型列表，
 * 获取失败可手填模型名兜底。Key 只存本机 prefs，不进日志与诊断导出。
 * Legado 目录页 AI 入口读同一 prefs（ai_base_url 始终同步为生效地址）。 */
object AiConfig {
    private const val PREFS = "mafari_settings"
    const val CUSTOM_ID = "custom"

    data class Provider(val id: String, val name: String, val baseUrl: String)

    val PROVIDERS = listOf(
        Provider("tokenhub", "腾讯 TokenHub", "https://tokenhub.tencentmaas.com/v1"),
        Provider("deepseek", "DeepSeek", "https://api.deepseek.com/v1"),
        Provider("openai", "OpenAI", "https://api.openai.com/v1"),
        Provider("qwen", "通义千问", "https://dashscope.aliyuncs.com/compatible-mode/v1"),
        Provider("kimi", "Kimi", "https://api.moonshot.cn/v1"),
        Provider("zhipu", "智谱", "https://open.bigmodel.cn/api/paas/v4"),
        Provider("siliconflow", "硅基流动", "https://api.siliconflow.cn/v1"),
        Provider("openrouter", "OpenRouter", "https://openrouter.ai/api/v1"),
    )

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun normalize(url: String): String = url.trim().trimEnd('/').lowercase()

    /** 旧配置迁移：已存服务商直接用；否则按旧 baseURL 匹配已知服务商，
     * 匹配不上落自定义（保留原值）；从未填过默认 DeepSeek。 */
    fun providerId(context: Context): String {
        val stored = prefs(context).getString("ai_provider", "").orEmpty()
        if (stored == CUSTOM_ID || PROVIDERS.any { it.id == stored }) return stored
        val old = normalize(prefs(context).getString("ai_base_url", "").orEmpty())
        if (old.isEmpty()) return PROVIDERS.first().id
        return PROVIDERS.firstOrNull { provider ->
            val preset = normalize(provider.baseUrl)
            old == preset || old == preset.removeSuffix("/v1") ||
                old == "$preset/chat/completions"
        }?.id ?: CUSTOM_ID
    }

    fun provider(context: Context): Provider? =
        PROVIDERS.firstOrNull { it.id == providerId(context) }

    fun customBaseUrl(context: Context): String {
        val stored = prefs(context).getString("ai_custom_base_url", "").orEmpty()
        if (stored.isNotBlank()) return stored
        // 迁移：旧 baseURL 不属于已知服务商时即自定义原值
        return if (providerId(context) == CUSTOM_ID) {
            prefs(context).getString("ai_base_url", "").orEmpty()
        } else {
            ""
        }
    }

    /** 生效接口地址：已知服务商取预设，自定义取手填值。 */
    fun baseUrl(context: Context): String =
        provider(context)?.baseUrl ?: customBaseUrl(context)

    fun apiKey(context: Context): String =
        prefs(context).getString("ai_api_key", "").orEmpty()

    fun model(context: Context): String =
        prefs(context).getString("ai_model", "").orEmpty()

    fun save(
        context: Context,
        providerId: String,
        customBaseUrl: String,
        apiKey: String,
        model: String,
    ) {
        val effective = PROVIDERS.firstOrNull { it.id == providerId }?.baseUrl
            ?: customBaseUrl.trim()
        prefs(context).edit()
            .putString("ai_provider", providerId)
            .putString("ai_custom_base_url", customBaseUrl.trim())
            .putString("ai_base_url", effective)
            .putString("ai_api_key", apiKey.trim())
            .putString("ai_model", model.trim())
            .apply()
    }

    fun configured(context: Context): Boolean =
        baseUrl(context).isNotBlank() && apiKey(context).isNotBlank() && model(context).isNotBlank()

    /** 调 OpenAI 兼容 /models 获取模型 id 列表。失败抛异常（信息不含 Key）。 */
    suspend fun fetchModels(baseUrl: String, apiKey: String): List<String> =
        withContext(Dispatchers.IO) {
            var base = baseUrl.trim().trimEnd('/')
            if (base.endsWith("/chat/completions")) {
                base = base.removeSuffix("/chat/completions")
            }
            if (base.isBlank()) error("接口地址为空")
            if (apiKey.isBlank()) error("未填写 API Key")
            val conn = (URL("$base/models").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("Authorization", "Bearer " + apiKey.trim())
                setRequestProperty("Accept", "application/json")
            }
            try {
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (code !in 200..299) {
                    error(
                        when (code) {
                            401, 403 -> "获取模型失败：Key 无效或无权限（$code）"
                            404 -> "获取模型失败：接口不支持 /models（404）"
                            else -> "获取模型失败：接口返回 $code"
                        },
                    )
                }
                val root = JSONObject(text)
                val array = root.optJSONArray("data") ?: root.optJSONArray("models")
                    ?: error("获取模型失败：返回格式不认识")
                val models = ArrayList<String>()
                for (i in 0 until array.length()) {
                    val item = array.opt(i)
                    val id = when (item) {
                        is JSONObject -> item.optString("id").ifBlank { item.optString("name") }
                        is String -> item
                        else -> ""
                    }.trim()
                    if (id.isNotEmpty() && id !in models) models += id
                }
                if (models.isEmpty()) error("获取模型失败：模型列表为空")
                models
            } finally {
                conn.disconnect()
            }
        }
}
