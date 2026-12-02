package com.sonrisa.alerting.business.rule.entity

import com.sonrisa.alerting.business.event.entity.EventCategory
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.Instant

class AlertRuleTest {

    @Test
    fun `AC-10_3 default cooldown is 30 min for MARKET and 0 for the other categories`() {
        rule(MarketCondition("BTC", 5.0, 60)).cooldown shouldBe Duration.ofMinutes(30)
        rule(EarthquakeCondition(6.0)).cooldown shouldBe Duration.ZERO
        rule(NewsCondition(listOf("ECB"))).cooldown shouldBe Duration.ZERO
    }

    @Test
    fun `category follows from the condition`() {
        rule(NewsCondition(listOf("ECB"))).category shouldBe EventCategory.NEWS
    }

    private fun rule(condition: RuleCondition) =
        AlertRule(userId = "u-1", name = "r", condition = condition, channelIds = listOf("c-1"), createdAt = Instant.EPOCH)
}
