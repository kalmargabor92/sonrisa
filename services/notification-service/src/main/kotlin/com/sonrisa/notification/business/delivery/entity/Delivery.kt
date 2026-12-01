package com.sonrisa.notification.business.delivery.entity

import java.time.Instant

enum class DeliveryStatus { PENDING, SENT, FAILED }

/**
 * One delivery of one event to one channel (`03-architecture.md` §4). Walking-skeleton subset: matchId,
 * publishedAt, lockedUntil and attemptLog come with the dispatch slice (ADR-010, D-16).
 */
data class Delivery(
    val id: String? = null,
    val eventId: String,
    val ruleId: String,
    val userId: String,
    val channelConfigId: String,
    val channelType: String,
    val status: DeliveryStatus = DeliveryStatus.PENDING,
    val attempts: Int = 0,
    val lastError: String? = null,
    val createdAt: Instant,
    val sentAt: Instant? = null,
)

data class DeliveryFilter(val status: DeliveryStatus? = null, val channelType: String? = null)
