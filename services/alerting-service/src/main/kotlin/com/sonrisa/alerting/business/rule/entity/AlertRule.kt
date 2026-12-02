package com.sonrisa.alerting.business.rule.entity

import com.sonrisa.alerting.business.event.entity.EventCategory
import com.sonrisa.alerting.business.event.entity.GeoPoint
import com.sonrisa.alerting.business.event.entity.Severity
import java.time.Duration
import java.time.Instant

/** The category-specific part of a rule (US-08, I-3). The category follows from the condition type. */
sealed interface RuleCondition {
    val category: EventCategory
}

/** Optional area for an earthquake rule: the epicentre must be within [radiusKm] of [center] (AC-20.3). */
data class GeoArea(val center: GeoPoint, val radiusKm: Double)

data class EarthquakeCondition(val minMagnitude: Double, val area: GeoArea? = null) : RuleCondition {
    override val category get() = EventCategory.EARTHQUAKE
}

/** Matches when the absolute % change within the fixed window is at least [percentChange] (ADR-009, AC-17.1–17.3). */
data class MarketCondition(val symbol: String, val percentChange: Double, val windowMinutes: Int) : RuleCondition {
    override val category get() = EventCategory.MARKET
}

/** Every keyword must appear in the title or summary, case-insensitive (US-08). */
data class NewsCondition(val keywords: List<String>) : RuleCondition {
    override val category get() = EventCategory.NEWS
}

/**
 * `alert_rules` in `03-architecture.md` §4.
 * POC: no rule API (US-08/US-09 endpoints and their validation AC-08.2–08.6 are cut); rules are inserted through
 * [com.sonrisa.alerting.business.rule.control.RuleRepository] (tests, seed data). See `04-implementation-status.md`.
 */
data class AlertRule(
    val id: String? = null,
    val userId: String,
    val name: String,
    val condition: RuleCondition,
    val minSeverity: Severity? = null,
    val channelIds: List<String>,
    val cooldown: Duration = defaultCooldown(condition.category),
    val enabled: Boolean = true,
    val createdAt: Instant,
    val lastFiredAt: Instant? = null,
) {
    val category: EventCategory get() = condition.category

    companion object {
        private val MARKET_COOLDOWN: Duration = Duration.ofMinutes(30)

        /** AC-10.3 / I-5: 30 min for MARKET, 0 for the other categories. */
        fun defaultCooldown(category: EventCategory): Duration =
            if (category == EventCategory.MARKET) MARKET_COOLDOWN else Duration.ZERO
    }
}
