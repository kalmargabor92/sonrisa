package com.sonrisa.notification.business.delivery.boundary

import com.sonrisa.notification.business.delivery.entity.Delivery
import com.sonrisa.notification.business.delivery.entity.DeliveryStatus
import java.time.Instant

/** No channel settings: they hold the recipient address (US-31). The event title comes from the stored request (D-16). */
data class DeliveryResponse(
    val id: String,
    val eventId: String,
    val eventTitle: String,
    val ruleId: String,
    val ruleName: String,
    val userId: String,
    val channelType: String,
    val status: DeliveryStatus,
    val attempts: Int,
    val lastError: String?,
    val createdAt: Instant,
    val sentAt: Instant?,
) {
    companion object {
        fun from(delivery: Delivery) = DeliveryResponse(
            id = requireNotNull(delivery.id),
            eventId = delivery.eventId,
            eventTitle = delivery.eventTitle,
            ruleId = delivery.ruleId,
            ruleName = delivery.message.notification.ruleName,
            userId = delivery.userId,
            channelType = delivery.channelType,
            status = delivery.status,
            attempts = delivery.attempts,
            lastError = delivery.lastError,
            createdAt = delivery.createdAt,
            sentAt = delivery.sentAt,
        )
    }
}
