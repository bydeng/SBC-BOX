package io.singbox.compose.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object BuiltInRuleUpdater {
    const val UPDATE_INTERVAL_MS = 7L * 24L * 60L * 60L * 1000L

    private val builtInIds = BuiltInRuleCatalog.definitions.mapTo(mutableSetOf()) { it.id }

    fun dueRules(
        rules: List<CustomRouteRule>,
        now: Long = System.currentTimeMillis(),
    ): List<CustomRouteRule> = rules.filter { rule ->
        rule.id in builtInIds && now - rule.updatedAt >= UPDATE_INTERVAL_MS
    }

    suspend fun updateDue(
        context: Context,
        rules: List<CustomRouteRule>,
        now: Long = System.currentTimeMillis(),
    ): List<CustomRouteRule> = withContext(Dispatchers.IO) {
        val updated = mutableListOf<CustomRouteRule>()
        for (rule in dueRules(rules, now)) {
            runCatching {
                RuleDownloader.update(context.applicationContext, rule)
            }.onSuccess(updated::add)
        }
        updated
    }
}
