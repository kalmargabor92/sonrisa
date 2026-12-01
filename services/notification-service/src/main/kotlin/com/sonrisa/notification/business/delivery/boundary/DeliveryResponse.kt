package com.sonrisa.notification.business.delivery.boundary

import com.sonrisa.notification.business.delivery.entity.Delivery
import com.sonrisa.notification.business.delivery.entity.DeliveryStatus
import java.time.Instant

/** Event title (AC-27.1) lives in alerting-service; how it reaches this view is open (D-16). */
data class DeliveryResponse(
    val id: String,
    val eventId: String,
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
