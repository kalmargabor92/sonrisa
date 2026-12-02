package com.sonrisa.commons.rabbit

import java.time.Instant

/**
 * Message contract between alerting-service (producer) and notification-service (consumer), D-16.
 * Self-contained ("full message", user decision 2026-12-02): it carries the notification text and the recipient
 * settings, because notification-service can't read the alerting database. This deviates from ADR-010's claim check,
 * so channel settings (email address, later webhook URLs) travel through the broker.
 */
data class DeliveryRequestMessage(
    /** Outbox id in alerting-service; stable across re-publishing. */
    val requestId: String,
    val eventId: String,
    val ruleId: String,
    val ruleName: String,
    val userId: String,
    val channelConfigId: String,
    val channelType: String,
    val settings: Map<String, String>,
    val unsubscribeUrl: String?,
    val notification: NotificationPayload,
)

/** Channel-neutral content (AC-07.4); each adapter formats its own payload. */
data class NotificationPayload(
    val category: String,
    val title: String,
    val summary: String?,
    val url: String?,
    val severity: String,
    val occurredAt: Instant,
    val latitude: Double?,
    val longitude: Double?,
)
