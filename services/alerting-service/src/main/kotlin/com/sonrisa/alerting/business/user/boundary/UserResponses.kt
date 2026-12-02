package com.sonrisa.alerting.business.user.boundary

import com.sonrisa.alerting.business.channel.entity.ChannelConfig
import com.sonrisa.alerting.business.event.entity.EventCategory
import com.sonrisa.alerting.business.event.entity.Severity
import com.sonrisa.alerting.business.rule.entity.AlertRule
import com.sonrisa.alerting.business.rule.entity.RuleCondition
import com.sonrisa.alerting.business.user.control.UserDetail
import com.sonrisa.alerting.business.user.control.UserSummary
import com.sonrisa.alerting.business.user.entity.Role
import com.sonrisa.alerting.business.user.entity.User
import java.time.Instant

/** Unknown JSON fields such as `role` are ignored by Jackson, which is how AC-03.3 is enforced at the boundary. */
data class RegisterRequest(val email: String? = null, val password: String? = null)

/** Never contains the password hash. */
data class UserResponse(val id: String, val email: String, val role: Role, val createdAt: Instant) {
    companion object {
        fun from(user: User) = UserResponse(requireNotNull(user.id), user.email, user.role, user.createdAt)
    }
}

/** AC-28.1 list row. */
data class UserSummaryResponse(
    val id: String,
    val email: String,
    val role: Role,
    val createdAt: Instant,
    val ruleCount: Long,
    val channelCount: Long,
) {
    companion object {
        fun from(summary: UserSummary) = UserSummaryResponse(
            id = requireNotNull(summary.user.id),
            email = summary.user.email,
            role = summary.user.role,
            createdAt = summary.user.createdAt,
            ruleCount = summary.ruleCount,
            channelCount = summary.channelCount,
        )
    }
}

/** AC-28.2 user detail, read-only. */
data class UserDetailResponse(
    val id: String,
    val email: String,
    val role: Role,
    val createdAt: Instant,
    val rules: List<RuleResponse>,
    val channels: List<ChannelSummaryResponse>,
) {
    companion object {
        fun from(detail: UserDetail) = UserDetailResponse(
            id = requireNotNull(detail.user.id),
            email = detail.user.email,
            role = detail.user.role,
            createdAt = detail.user.createdAt,
            rules = detail.rules.map(RuleResponse::from),
            channels = detail.channels.map(ChannelSummaryResponse::from),
        )
    }
}

data class RuleResponse(
    val id: String,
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

/** No `settings`: they can hold secrets such as Slack webhook URLs, and masking (US-31) comes with the channel slice. */
data class ChannelSummaryResponse(val id: String, val type: String, val name: String, val enabled: Boolean) {
    companion object {
        fun from(channel: ChannelConfig) = ChannelSummaryResponse(requireNotNull(channel.id), channel.type, channel.name, channel.enabled)
    }
}
