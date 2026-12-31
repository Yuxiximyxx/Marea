package io.legado.app.help

import io.legado.app.data.appDb
import io.legado.app.data.entities.ReplaceRule

/**
 * Marea foliate epub 引擎读/写替换净化规则的桥（v1.13.1+）。
 * app 模块 classpath 上没有 Room，直接碰 appDb 会撞
 * MISSING_DEPENDENCY_SUPERCLASS，故在 legado 侧操作同一份规则库，
 * 读时回传 pattern / replacement / isRegex 三元组；写时直接落库。
 * scope 匹配口径与 ContentProcessor 一致。
 */
object MareaReplaceRules {

    /** 已启用的正文替换规则，按 sortOrder；每项 [pattern, replacement, isRegex]。 */
    fun enabledContentRules(bookName: String, bookOrigin: String): List<List<Any>> =
        appDb.replaceRuleDao.findEnabledByContentScope(bookName, bookOrigin)
            .map { listOf(it.pattern, it.replacement, it.isRegex) }

    /**
     * 快速新增一条正文替换净化规则并写入 Legado 规则库（与 TXT 选词替换共用同一张表）。
     * 若正则语法无效会抛出异常，调用方据此提示。
     */
    fun addQuickReplaceRule(
        name: String,
        pattern: String,
        replacement: String,
        isRegex: Boolean,
        scope: String,
        scopeTitle: Boolean = false,
        scopeContent: Boolean = true,
    ): Long {
        val cleanPattern = pattern.trimEnd('\r')
        require(cleanPattern.isNotEmpty()) { "替换内容不能为空" }
        val nextOrder = runCatching { appDb.replaceRuleDao.maxOrder }.getOrDefault(0) + 1
        val rule = ReplaceRule(
            id = System.currentTimeMillis(),
            name = name.trim().ifBlank { cleanPattern.replace('\n', ' ').take(24) },
            pattern = cleanPattern,
            replacement = replacement,
            scope = scope.trim().ifBlank { null },
            scopeTitle = scopeTitle,
            scopeContent = scopeContent,
            isEnabled = true,
            isRegex = isRegex,
            order = nextOrder,
        )
        rule.checkValid()
        appDb.replaceRuleDao.insert(rule)
        return rule.id
    }
}
