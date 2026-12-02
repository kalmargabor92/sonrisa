package com.sonrisa.alerting.business.match.control

import com.sonrisa.alerting.business.match.entity.Match
import com.sonrisa.alerting.business.match.entity.MatchStatus
import reactor.core.publisher.Flux
import reactor.core.publisher.Mono

/** Persistence port for matches; implemented in `integration.mongodb.match`. */
interface MatchRepository {

    /** Saves [match], or completes empty if `(eventId, ruleId)` already exists (AC-15.3, AC-21.1). */
    fun insertIfAbsent(match: Match): Mono<Match>

    fun updateStatus(id: String, status: MatchStatus): Mono<Void>

    fun findByEventId(eventId: String): Flux<Match>
}
