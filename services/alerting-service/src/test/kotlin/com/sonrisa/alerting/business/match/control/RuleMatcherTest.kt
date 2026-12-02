package com.sonrisa.alerting.business.match.control

import com.sonrisa.alerting.business.event.entity.Event
import com.sonrisa.alerting.business.event.entity.EventAttributes
import com.sonrisa.alerting.business.event.entity.EventCategory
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
import java.time.Instant

class RuleMatcherTest {

    private val ruleCreated = Instant.parse("2026-12-01T09:00:00Z")
    private val budapest = GeoPoint(47.50, 19.04)

    // ---------- EARTHQUAKE ----------

    @Test
    fun `AC-20_1 M6_4 matches minMagnitude 6_0`() {
        RuleMatcher.matches(rule(EarthquakeCondition(6.0)), quake(6.4)) shouldBe true
    }

    @Test
    fun `AC-20_2 M5_9 does not match minMagnitude 6_0`() {
        RuleMatcher.matches(rule(EarthquakeCondition(6.0)), quake(5.9)) shouldBe false
    }

    @Test
    fun `magnitude equal to the minimum matches`() {
        RuleMatcher.matches(rule(EarthquakeCondition(6.0)), quake(6.0)) shouldBe true
    }

    @Test
    fun `AC-20_3 epicentre 300 km from Budapest is inside a 500 km radius`() {
        val rule = rule(EarthquakeCondition(6.0, GeoArea(budapest, 500.0)))
        RuleMatcher.matches(rule, quake(6.1, GeoPoint(50.20, 19.04))) shouldBe true
    }

    @Test
    fun `AC-20_3 epicentre 800 km from Budapest is outside a 500 km radius`() {
        val rule = rule(EarthquakeCondition(6.0, GeoArea(budapest, 500.0)))
        RuleMatcher.matches(rule, quake(6.1, GeoPoint(54.70, 19.04))) shouldBe false
    }

    @Test
    fun `area rule does not match an event without a location`() {
        RuleMatcher.matches(rule(EarthquakeCondition(6.0, GeoArea(budapest, 500.0))), quake(7.0)) shouldBe false
    }

    @Test
    fun `earthquake event without magnitude does not match`() {
        RuleMatcher.matches(rule(EarthquakeCondition(0.0)), quake(null)) shouldBe false
    }

    // ---------- common checks ----------

    @Test
    fun `AC-08_7 event that occurred before the rule was created does not match`() {
        RuleMatcher.matches(rule(EarthquakeCondition(6.0)), quake(6.4, occurredAt = ruleCreated.minusSeconds(1))) shouldBe false
    }

    @Test
    fun `AC-08_7 event that occurred at the rule's creation time matches`() {
        RuleMatcher.matches(rule(EarthquakeCondition(6.0)), quake(6.4, occurredAt = ruleCreated)) shouldBe true
    }

    @Test
    fun `AC-09_2 disabled rule does not match`() {
        RuleMatcher.matches(rule(EarthquakeCondition(6.0)).copy(enabled = false), quake(6.4)) shouldBe false
    }

    @Test
    fun `rule of another category does not match`() {
        RuleMatcher.matches(rule(NewsCondition(listOf("earthquake"))), quake(6.4)) shouldBe false
    }

    @Test
    fun `AC-11_1 minSeverity HIGH rejects a MEDIUM event`() {
        val rule = rule(EarthquakeCondition(6.0)).copy(minSeverity = Severity.HIGH)
        RuleMatcher.matches(rule, quake(6.4, severity = Severity.MEDIUM)) shouldBe false
    }

    @Test
    fun `AC-11_2 minSeverity HIGH accepts a CRITICAL event`() {
        val rule = rule(EarthquakeCondition(6.0)).copy(minSeverity = Severity.HIGH)
        RuleMatcher.matches(rule, quake(6.4, severity = Severity.CRITICAL)) shouldBe true
    }

    // ---------- MARKET ----------

    @Test
    fun `AC-17_1 plus 6 percent matches percentChange 5`() {
        RuleMatcher.matches(rule(btc()), market("BTC", 60, 6.0)) shouldBe true
    }

    @Test
    fun `AC-17_2 minus 5 percent matches percentChange 5`() {
        RuleMatcher.matches(rule(btc()), market("BTC", 60, -5.0)) shouldBe true
    }

    @Test
    fun `AC-17_3 minus 4 percent does not match percentChange 5`() {
        RuleMatcher.matches(rule(btc()), market("BTC", 60, -4.0)) shouldBe false
    }

    @Test
    fun `market event for another window or symbol does not match`() {
        RuleMatcher.matches(rule(btc()), market("BTC", 15, 9.0)) shouldBe false
        RuleMatcher.matches(rule(btc()), market("ETH", 60, 9.0)) shouldBe false
    }

    @Test
    fun `market symbol is compared case-insensitively`() {
        RuleMatcher.matches(rule(btc()), market("btc", 60, 6.0)) shouldBe true
    }

    // ---------- NEWS ----------

    @Test
    fun `AC-18_1 all keywords in the title match case-insensitively`() {
        RuleMatcher.matches(rule(NewsCondition(listOf("ECB", "rate"))), news("ECB raises interest RATE")) shouldBe true
    }

    @Test
    fun `keywords may be split between title and summary`() {
        RuleMatcher.matches(rule(NewsCondition(listOf("ECB", "rate"))), news("ECB decision", "Rate up by 25bp")) shouldBe true
    }

    @Test
    fun `a missing keyword does not match`() {
        RuleMatcher.matches(rule(NewsCondition(listOf("ECB", "inflation"))), news("ECB raises interest rate")) shouldBe false
    }

    @Test
    fun `empty keyword list never matches`() {
        RuleMatcher.matches(rule(NewsCondition(emptyList())), news("anything")) shouldBe false
    }

    private fun btc() = MarketCondition("BTC", percentChange = 5.0, windowMinutes = 60)

    private fun rule(condition: RuleCondition) = AlertRule(
        id = "r-1",
        userId = "u-1",
        name = "test rule",
        condition = condition,
        channelIds = listOf("c-1"),
        createdAt = ruleCreated,
    )

    private fun quake(
        magnitude: Double?,
        location: GeoPoint? = null,
        occurredAt: Instant = ruleCreated.plusSeconds(3600),
        severity: Severity = Severity.HIGH,
    ) = event(EventCategory.EARTHQUAKE, "M $magnitude", occurredAt, severity, EventAttributes(magnitude = magnitude), location)

    private fun market(symbol: String, windowMinutes: Int, changePct: Double) = event(
        EventCategory.MARKET,
        "$symbol $changePct%",
        attributes = EventAttributes(symbol = symbol, windowMinutes = windowMinutes, changePct = changePct),
    )

    private fun news(title: String, summary: String? = null) = event(EventCategory.NEWS, title, summary = summary)

    @Suppress("LongParameterList")
    private fun event(
        category: EventCategory,
        title: String,
        occurredAt: Instant = ruleCreated.plusSeconds(3600),
        severity: Severity = Severity.HIGH,
        attributes: EventAttributes = EventAttributes(),
        location: GeoPoint? = null,
        summary: String? = null,
    ) = Event(
        id = "e-1",
        source = "TEST",
        externalId = "x-1",
        category = category,
        title = title,
        summary = summary,
        severity = severity,
        location = location,
        attributes = attributes,
        occurredAt = occurredAt,
        fetchedAt = occurredAt,
    )
}
