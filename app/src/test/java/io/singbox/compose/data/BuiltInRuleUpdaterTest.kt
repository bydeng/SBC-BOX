package io.singbox.compose.data

import org.junit.Assert.assertEquals
import org.junit.Test

class BuiltInRuleUpdaterTest {
    @Test
    fun selectsOnlyBuiltInRulesWhoseSevenDayIntervalHasElapsed() {
        val now = 2_000_000_000_000L
        val builtIn = BuiltInRuleCatalog.definitions.first()
        val secondBuiltIn = BuiltInRuleCatalog.definitions[1]
        val rules = listOf(
            CustomRouteRule(
                id = builtIn.id,
                name = builtIn.name,
                sourceUrl = builtIn.sourceUrl,
                localPath = "files/${builtIn.id}.srs",
                format = RuleSetFormat.BINARY,
                updatedAt = now - BuiltInRuleUpdater.UPDATE_INTERVAL_MS,
            ),
            CustomRouteRule(
                id = secondBuiltIn.id,
                name = secondBuiltIn.name,
                sourceUrl = secondBuiltIn.sourceUrl,
                localPath = "files/${secondBuiltIn.id}.srs",
                format = RuleSetFormat.BINARY,
                updatedAt = now - BuiltInRuleUpdater.UPDATE_INTERVAL_MS + 1,
            ),
            CustomRouteRule(
                id = "user-rule",
                name = "用户规则",
                sourceUrl = "https://rules.example/custom.srs",
                localPath = "files/user-rule.srs",
                format = RuleSetFormat.BINARY,
                updatedAt = 0,
            ),
        )

        val due = BuiltInRuleUpdater.dueRules(rules, now)

        assertEquals(listOf(builtIn.id), due.map { it.id })
    }

    @Test
    fun keepsUpdateTimestampAcrossPersistence() {
        val updatedAt = 1_900_000_000_000L
        val rule = CustomRouteRule(
            id = "builtin-google",
            name = "Google",
            sourceUrl = RuleSources.google,
            localPath = "files/builtin-google.srs",
            format = RuleSetFormat.BINARY,
            addedAt = 1_800_000_000_000L,
            updatedAt = updatedAt,
        )

        assertEquals(updatedAt, CustomRouteRule.fromJson(rule.toJson()).updatedAt)
    }
}
