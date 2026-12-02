package com.sonrisa.alerting.integration.mongodb.delivery

import com.sonrisa.alerting.business.delivery.entity.DeliveryRequest
import com.sonrisa.alerting.business.delivery.entity.NotificationContent
import org.springframework.data.annotation.Id
import org.springframework.data.mongodb.core.index.CompoundIndex
import org.springframework.data.mongodb.core.index.CompoundIndexes
import org.springframework.data.mongodb.core.mapping.Document
import java.time.Instant

/** Outbox (ADR-010). `NotificationContent` is a plain nested data class, mapped without type hints. */
@Document("delivery_requests")
@CompoundIndexes(
    // AC-21.1: one request per (event, rule, channel), also if matching runs again.
    CompoundIndex(name = "event_rule_channel", def = "{'eventId': 1, 'ruleId': 1, 'channelConfigId': 1}", unique = true),
    CompoundIndex(name = "publishedAt_createdAt", def = "{'publishedAt': 1, 'createdAt': 1}"),
)
data class DeliveryRequestDocument(
    @Id val id: String? = null,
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
) {
    fun toEntity() = DeliveryRequest(
        id = id,
        matchId = matchId,
        eventId = eventId,
        ruleId = ruleId,
        ruleName = ruleName,
        userId = userId,
        channelConfigId = channelConfigId,
        channelType = channelType,
        settings = settings,
        unsubscribeUrl = unsubscribeUrl,
        content = content,
        createdAt = createdAt,
        publishedAt = publishedAt,
    )

    companion object {
        fun from(request: DeliveryRequest) = DeliveryRequestDocument(
            id = request.id,
            matchId = request.matchId,
            eventId = request.eventId,
            ruleId = request.ruleId,
            ruleName = request.ruleName,
            userId = request.userId,
            channelConfigId = request.channelConfigId,
            channelType = request.channelType,
            settings = request.settings,
            unsubscribeUrl = request.unsubscribeUrl,
            content = request.content,
            createdAt = request.createdAt,
            publishedAt = request.publishedAt,
        )
    }
}
