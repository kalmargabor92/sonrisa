package com.sonrisa.notification.business.delivery.control

import com.sonrisa.commons.web.PageQuery
import com.sonrisa.commons.web.PageResponse
import com.sonrisa.notification.business.delivery.entity.Delivery
import com.sonrisa.notification.business.delivery.entity.DeliveryFilter
import reactor.core.publisher.Mono

/** Persistence port for deliveries; implemented in `integration.mongodb.delivery`. */
interface DeliveryRepository {

    /** Fails with `DuplicateKeyException` if `(eventId, ruleId, channelConfigId)` already exists (AC-21.1). */
    fun insert(delivery: Delivery): Mono<Delivery>

    /** Saves [delivery], or completes empty if `(eventId, ruleId, channelConfigId)` already exists (AC-21.1). */
    fun insertIfAbsent(delivery: Delivery): Mono<Delivery>

    fun findById(id: String): Mono<Delivery>

    fun findByKey(eventId: String, ruleId: String, channelConfigId: String): Mono<Delivery>

    /** Replaces status, attempts, lastError and sentAt. */
    fun update(delivery: Delivery): Mono<Delivery>

    /** Atomically moves a `FAILED` delivery back to `PENDING`; empty if it isn't `FAILED` (US-29, no double send). */
    fun claimFailed(id: String): Mono<Delivery>

    /** Newest first by `createdAt`. */
    fun findPage(filter: DeliveryFilter, page: PageQuery): Mono<PageResponse<Delivery>>
}
