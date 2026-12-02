package com.sonrisa.alerting.business.channel.entity

import java.time.Instant

enum class DisabledReason { USER, UNSUBSCRIBED, INVALID }

/**
 * A user's notification target (`channel_configs`, `03-architecture.md` §4); *Channel* in `02-requirements.md`.
 * `type` is a string, not an enum, so a new channel type doesn't edit shared code (ADR-008).
 * POC: model and persistence only, no channel API yet (`04-implementation-status.md`, POC scope cuts).
 */
data class ChannelConfig(
    val id: String? = null,
    val userId: String,
    val type: String,
    val name: String,
    val settings: Map<String, String>,
    val enabled: Boolean = true,
    val disabledReason: DisabledReason? = null,
    val unsubscribeToken: String,
    val createdAt: Instant,
)
