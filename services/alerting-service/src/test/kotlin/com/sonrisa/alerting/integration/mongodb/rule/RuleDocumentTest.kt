package com.sonrisa.alerting.integration.mongodb.rule

import com.sonrisa.alerting.business.event.entity.GeoPoint
import com.sonrisa.alerting.business.event.entity.Severity
import com.sonrisa.alerting.business.rule.entity.AlertRule
import com.sonrisa.alerting.business.rule.entity.EarthquakeCondition
import com.sonrisa.alerting.business.rule.entity.GeoArea
import com.sonrisa.alerting.business.rule.entity.MarketCondition
import com.sonrisa.alerting.business.rule.entity.NewsCondition
import com.sonrisa.alerting.business.rule.entity.RuleCondition
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.Instant

class RuleDocumentTest {

    @Test
    fun `every condition type survives the round trip through the flat document`() {
        listOf<RuleCondition>(
            EarthquakeCondition(6.0),
            EarthquakeCondition(6.0, GeoArea(GeoPoint(47.50, 19.04), 500.0)),
            MarketCondition("BTC", 5.0, 60),
            NewsCondition(listOf("ECB", "rate")),
        ).forEach { condition ->
            val rule = AlertRule(
                id = "r-1",
                userId = "u-1",
                name = "r",
                condition = condition,
                minSeverity = Severity.HIGH,
                channelIds = listOf("c-1", "c-2"),
                cooldown = Duration.ofMinutes(15),
                createdAt = Instant.parse("2026-12-01T09:00:00Z"),
                lastFiredAt = Instant.parse("2026-12-01T10:00:00Z"),
            )
            RuleDocument.from(rule).toEntity() shouldBe rule
        }
    }
}
