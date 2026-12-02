package com.sonrisa.alerting.business.delivery.entity

import com.sonrisa.alerting.business.event.entity.EventCategory
import com.sonrisa.alerting.business.event.entity.GeoPoint
import com.sonrisa.alerting.business.event.entity.Severity
import java.time.Instant

/** Event content copied into the request, so notification-service never reads the alerting database (D-16). */
data class NotificationContent(
    val category: EventCategory,
    val title: String,
    val summary: String?,
    val url: String?,
    val severity: Severity,
    val occurredAt: Instant,
    val location: GeoPoint?,
)

/**
 * Outbox entry (ADR-010): one per `(event, rule, channel)` of a `NOTIFIED` match. Written next to the match, published
 * to RabbitMQ by `OutboxRelay`. `publishedAt == null` means "not on the broker yet".
 * Carries the channel settings (recipient address) because of the "full message" decision (D-16).
 */
data class DeliveryRequest(
    val id: String? = null,
    val matchId: String,
    val eventId: String,
    val ruleId: String,
    val ruleName: String,
    val userId: String,
    val channelConfigId: String,
    val channelType: String,
    val settings: Map<String, String>,
    val unsubscribeUrl: String,
    val content: NotificationContent,
    val createdAt: Instant,
    val publishedAt: Instant? = null,
)
