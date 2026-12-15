package dev.dsh.miuixbrowser

import android.content.Context

/* AI 配置（Marea 设置「AI 配置」组）：OpenAI 兼容接口地址/Key/模型。
 * Key 只存本机 prefs，不进日志与诊断导出。Legado 目录页 AI 入口读同一 prefs。 */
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
