package io.legado.app.help

import io.legado.app.data.appDb

/**
 * Marea foliate epub 引擎读替换净化规则的桥（v1.13.1）。
 * app 模块 classpath 上没有 Room，直接碰 appDb 会撞
 * MISSING_DEPENDENCY_SUPERCLASS，故在 legado 侧读同一份规则库，
 * 只回传 pattern / replacement / isRegex 三元组。
 * scope 匹配口径与 ContentProcessor 一致。
 */
object MareaReplaceRules {

    /** 已启用的正文替换规则，按 sortOrder；每项 [pattern, replacement, isRegex]。 */
    fun enabledContentRules(bookName: String, bookOrigin: String): List<List<Any>> =
        appDb.replaceRuleDao.findEnabledByContentScope(bookName, bookOrigin)
            .map { listOf(it.pattern, it.replacement, it.isRegex) }
}
