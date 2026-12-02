package com.sonrisa.alerting.business.source.control

import com.sonrisa.alerting.business.source.entity.SourceState
import reactor.core.publisher.Flux
import reactor.core.publisher.Mono
import java.time.Instant

/** Persistence port for source health; implemented in `integration.mongodb.source`. Both writes create the state if missing. */
interface SourceStateRepository {

    /** Sets `lastSuccessAt` and resets `consecutiveErrors`. */
    fun recordSuccess(name: String, at: Instant): Mono<Void>

    /** Sets `lastErrorAt` / `lastError` and increments `consecutiveErrors`. */
    fun recordFailure(name: String, at: Instant, error: String): Mono<Void>

    fun findAll(): Flux<SourceState>
}
