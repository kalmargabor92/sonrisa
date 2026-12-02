package com.sonrisa.alerting.business.delivery.control

import com.sonrisa.alerting.business.delivery.entity.DeliveryRequest
import reactor.core.publisher.Flux
import reactor.core.publisher.Mono
import java.time.Instant

/** Persistence port for the outbox; implemented in `integration.mongodb.delivery`. */
interface DeliveryRequestRepository {

    /** Saves [request], or completes empty if `(eventId, ruleId, channelConfigId)` already exists (AC-21.1). */
    fun insertIfAbsent(request: DeliveryRequest): Mono<DeliveryRequest>

    /** Not yet published, oldest first. */
    fun findUnpublished(limit: Int): Flux<DeliveryRequest>

    fun markPublished(id: String, at: Instant): Mono<Void>
}
