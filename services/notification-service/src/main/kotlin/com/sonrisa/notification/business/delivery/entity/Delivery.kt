package com.sonrisa.notification.business.delivery.entity

import com.sonrisa.notification.business.channel.entity.OutboundMessage
import java.time.Instant

enum class DeliveryStatus { PENDING, SENT, FAILED }

/**
 * One delivery of one event to one channel (`03-architecture.md` §4). [message] is the full request received from
 * alerting-service (D-16, full message), so a manual resend (US-29) needs no call back to alerting-service.
 * Not modelled (reliability slice): matchId, lockedUntil, attemptLog, nextAttemptAt.
 */
data class Delivery(
    val id: String? = null,
    val eventId: String,
    val ruleId: String,
    val userId: String,
    val channelConfigId: String,
    val channelType: String,
    val message: OutboundMessage,
    val status: DeliveryStatus = DeliveryStatus.PENDING,
    val attempts: Int = 0,
    val lastError: String? = null,
    val createdAt: Instant,
    val sentAt: Instant? = null,
) {
    val eventTitle: String get() = message.notification.title
}

data class DeliveryFilter(val status: DeliveryStatus? = null, val channelType: String? = null)
