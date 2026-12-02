package com.sonrisa.notification.business.channel.entity

import java.time.Instant

/**
 * Who gets the message (ADR-008). [settings] are type-specific (`address` for EMAIL). No user is assumed by the
 * contract; the POC only creates per-user recipients (AC-07.6).
 */
data class Recipient(
    val userId: String,
    val channelConfigId: String,
    val type: String,
    val settings: Map<String, String>,
)

/** Channel-neutral content (AC-07.4). Each adapter formats its own payload from it. */
data class Notification(
    val category: String,
    val title: String,
    val summary: String? = null,
    val url: String? = null,
    val severity: String,
    val occurredAt: Instant,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val ruleName: String,
    val unsubscribeUrl: String? = null,
)

data class OutboundMessage(val recipient: Recipient, val notification: Notification)
