package com.sonrisa.alerting.business.rule.boundary

import com.sonrisa.alerting.business.event.entity.EventCategory
import com.sonrisa.alerting.business.event.entity.Severity
import com.sonrisa.alerting.business.rule.entity.AlertRule
import com.sonrisa.alerting.business.rule.entity.RuleCondition
import java.time.Instant

data class RuleResponse(
    val id: String,
    val userId: String,
    val name: String,
    val category: EventCategory,
    val condition: RuleCondition,
    val minSeverity: Severity?,
    val channelIds: List<String>,
    val cooldownSeconds: Long,
    val enabled: Boolean,
    val createdAt: Instant,
    val lastFiredAt: Instant?,
) {
    companion object {
        fun from(rule: AlertRule) = RuleResponse(
            id = requireNotNull(rule.id),
            userId = rule.userId,
            name = rule.name,
            category = rule.category,
            condition = rule.condition,
            minSeverity = rule.minSeverity,
            channelIds = rule.channelIds,
            cooldownSeconds = rule.cooldown.seconds,
            enabled = rule.enabled,
            createdAt = rule.createdAt,
            lastFiredAt = rule.lastFiredAt,
        )
    }
}
