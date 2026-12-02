package com.sonrisa.alerting.business.delivery.control

import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import reactor.core.publisher.Mono
import java.time.Instant

/**
 * Publishes unpublished outbox entries in order (ADR-010). A request is marked published only after the broker
 * confirmed it; if the process dies in between, it's published again and notification-service drops the duplicate
 * (unique `(event, rule, channel)`, AC-21.1). The first failure stops the batch; the next run starts there again.
 */
@Service
class OutboxRelay(
    private val requests: DeliveryRequestRepository,
    private val publisher: DeliveryRequestPublisher,
) {

    /** Emits how many requests were published. */
    fun relay(now: Instant, batchSize: Int): Mono<Long> =
        requests.findUnpublished(batchSize)
            .concatMap { request ->
                publisher.publish(request)
                    .then(requests.markPublished(requireNotNull(request.id), now))
                    .thenReturn(request)
            }
            .count()
            .onErrorResume { error ->
                log.warn("Outbox relay stopped, retrying on the next run: {}", error.message)
                Mono.just(0L)
            }

    private companion object {
        val log = LoggerFactory.getLogger(OutboxRelay::class.java)
    }
}
