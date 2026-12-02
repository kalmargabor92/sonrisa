package com.sonrisa.alerting.business.match.control

import com.sonrisa.alerting.business.event.entity.Event
import com.sonrisa.alerting.business.rule.entity.AlertRule
import com.sonrisa.alerting.business.rule.entity.EarthquakeCondition
import com.sonrisa.alerting.business.rule.entity.MarketCondition
import com.sonrisa.alerting.business.rule.entity.NewsCondition
import kotlin.math.abs

/**
 * Decides whether one event triggers one rule (US-08 table, US-11, I-4). Pure and side-effect free;
 * cooldown (US-10) needs state and is handled by [MatchService].
 * A missing event attribute never matches, so an incomplete event can't fire a rule.
 */
object RuleMatcher {

    fun matches(rule: AlertRule, event: Event): Boolean =
        rule.enabled &&
            rule.category == event.category &&
            !event.occurredAt.isBefore(rule.createdAt) &&
            (rule.minSeverity == null || event.severity >= rule.minSeverity) &&
            conditionMatches(rule, event)

    private fun conditionMatches(rule: AlertRule, event: Event): Boolean =
        when (val condition = rule.condition) {
            is EarthquakeCondition -> earthquake(condition, event)
            is MarketCondition -> market(condition, event)
            is NewsCondition -> news(condition, event)
        }

    private fun earthquake(condition: EarthquakeCondition, event: Event): Boolean {
        val magnitude = event.attributes.magnitude
        val area = condition.area
        val location = event.location
        return magnitude != null && magnitude >= condition.minMagnitude &&
            (area == null || location != null && GeoDistance.km(area.center, location) <= area.radiusKm)
    }

    private fun market(condition: MarketCondition, event: Event): Boolean {
        val attributes = event.attributes
        val changePct = attributes.changePct ?: return false
        return condition.symbol.equals(attributes.symbol, ignoreCase = true) &&
            condition.windowMinutes == attributes.windowMinutes &&
            abs(changePct) >= condition.percentChange
    }

    private fun news(condition: NewsCondition, event: Event): Boolean {
        val text = listOfNotNull(event.title, event.summary).joinToString(" ")
        return condition.keywords.isNotEmpty() && condition.keywords.all { text.contains(it, ignoreCase = true) }
    }
}
