package com.sonrisa.notification.integration.mongodb.delivery

import com.sonrisa.notification.business.channel.entity.OutboundMessage
import com.sonrisa.notification.business.delivery.entity.Delivery
import com.sonrisa.notification.business.delivery.entity.DeliveryStatus
import org.springframework.data.annotation.Id
import org.springframework.data.mongodb.core.index.CompoundIndex
import org.springframework.data.mongodb.core.index.CompoundIndexes
import org.springframework.data.mongodb.core.index.Indexed
import org.springframework.data.mongodb.core.mapping.Document
import java.time.Instant

/** MongoDB mapping of [Delivery]. Indexes live here, so the entity stays free of persistence annotations. */
@Document("deliveries")
@CompoundIndexes(
    // AC-21.1: at most one delivery per (event, rule, channel), enforced by the database.
    CompoundIndex(name = "event_rule_channel", def = "{'eventId': 1, 'ruleId': 1, 'channelConfigId': 1}", unique = true),
    CompoundIndex(name = "status_createdAt", def = "{'status': 1, 'createdAt': -1}"),
    CompoundIndex(name = "createdAt", def = "{'createdAt': -1}"),
)
data class DeliveryDocument(
    @Id val id: String? = null,
    val eventId: String,
    val ruleId: String,
    val userId: String,
    val channelConfigId: String,
    @Indexed val channelType: String,
    // Plain nested data classes, mapped without type hints. Settings hold the recipient address (D-16).
    val message: OutboundMessage,
    val status: DeliveryStatus,
    val attempts: Int,
    val lastError: String? = null,
    val createdAt: Instant,
    val sentAt: Instant? = null,
) {
    fun toEntity() = Delivery(
        id = id,
        eventId = eventId,
        ruleId = ruleId,
        userId = userId,
        channelConfigId = channelConfigId,
        channelType = channelType,
        message = message,
        status = status,
        attempts = attempts,
        lastError = lastError,
        createdAt = createdAt,
        sentAt = sentAt,
    )

    companion object {
        fun from(delivery: Delivery) = DeliveryDocument(
            id = delivery.id,
            eventId = delivery.eventId,
            ruleId = delivery.ruleId,
            userId = delivery.userId,
            channelConfigId = delivery.channelConfigId,
            channelType = delivery.channelType,
            message = delivery.message,
            status = delivery.status,
            attempts = delivery.attempts,
            lastError = delivery.lastError,
            createdAt = delivery.createdAt,
            sentAt = delivery.sentAt,
        )
    }
}
