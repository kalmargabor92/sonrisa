package com.sonrisa.alerting.integration.mongodb.rule

import com.sonrisa.alerting.business.event.entity.EventCategory
import com.sonrisa.alerting.business.event.entity.GeoPoint
import com.sonrisa.alerting.business.event.entity.Severity
import com.sonrisa.alerting.business.rule.entity.AlertRule
import com.sonrisa.alerting.business.rule.entity.EarthquakeCondition
import com.sonrisa.alerting.business.rule.entity.GeoArea
import com.sonrisa.alerting.business.rule.entity.MarketCondition
import com.sonrisa.alerting.business.rule.entity.NewsCondition
import com.sonrisa.alerting.business.rule.entity.RuleCondition
import org.springframework.data.annotation.Id
import org.springframework.data.mongodb.core.index.CompoundIndex
import org.springframework.data.mongodb.core.index.Indexed
import org.springframework.data.mongodb.core.mapping.Document
import java.time.Duration
import java.time.Instant

/**
 * MongoDB mapping of [AlertRule]. The condition is stored as one flat subdocument; `category` says which fields are set.
 * This avoids `_class` type hints, so a renamed Kotlin class can't break stored rules.
 */
@Document("alert_rules")
@CompoundIndex(name = "category_enabled", def = "{'category': 1, 'enabled': 1}")
data class RuleDocument(
    @Id val id: String? = null,
    @Indexed val userId: String,
    val name: String,
    val category: EventCategory,
    val condition: ConditionDocument,
    val minSeverity: Severity? = null,
    val channelIds: List<String>,
    val cooldownSeconds: Long,
    val enabled: Boolean,
    val createdAt: Instant,
    val lastFiredAt: Instant? = null,
) {
    fun toEntity() = AlertRule(
        id = id,
        userId = userId,
        name = name,
        condition = condition.toEntity(category),
        minSeverity = minSeverity,
        channelIds = channelIds,
        cooldown = Duration.ofSeconds(cooldownSeconds),
        enabled = enabled,
        createdAt = createdAt,
        lastFiredAt = lastFiredAt,
    )

    companion object {
        fun from(rule: AlertRule) = RuleDocument(
            id = rule.id,
            userId = rule.userId,
            name = rule.name,
            category = rule.category,
            condition = ConditionDocument.from(rule.condition),
            minSeverity = rule.minSeverity,
            channelIds = rule.channelIds,
            cooldownSeconds = rule.cooldown.seconds,
            enabled = rule.enabled,
            createdAt = rule.createdAt,
            lastFiredAt = rule.lastFiredAt,
        )
    }
}

data class ConditionDocument(
    val minMagnitude: Double? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val radiusKm: Double? = null,
    val symbol: String? = null,
    val percentChange: Double? = null,
    val windowMinutes: Int? = null,
    val keywords: List<String>? = null,
) {
    fun toEntity(category: EventCategory): RuleCondition = when (category) {
        EventCategory.EARTHQUAKE -> EarthquakeCondition(
            minMagnitude = required(minMagnitude, "minMagnitude"),
            area = radiusKm?.let { GeoArea(GeoPoint(required(latitude, "latitude"), required(longitude, "longitude")), it) },
        )
        EventCategory.MARKET -> MarketCondition(
            symbol = required(symbol, "symbol"),
            percentChange = required(percentChange, "percentChange"),
            windowMinutes = required(windowMinutes, "windowMinutes"),
        )
        EventCategory.NEWS -> NewsCondition(keywords.orEmpty())
    }

    private fun <T : Any> required(value: T?, field: String): T =
        requireNotNull(value) { "stored rule condition is missing $field" }

    companion object {
        fun from(condition: RuleCondition) = when (condition) {
            is EarthquakeCondition -> ConditionDocument(
                minMagnitude = condition.minMagnitude,
                latitude = condition.area?.center?.latitude,
                longitude = condition.area?.center?.longitude,
                radiusKm = condition.area?.radiusKm,
            )
            is MarketCondition -> ConditionDocument(
                symbol = condition.symbol,
                percentChange = condition.percentChange,
                windowMinutes = condition.windowMinutes,
            )
            is NewsCondition -> ConditionDocument(keywords = condition.keywords)
        }
    }
}
