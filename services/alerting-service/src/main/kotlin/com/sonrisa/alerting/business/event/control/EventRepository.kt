package com.sonrisa.alerting.business.event.control

import com.sonrisa.alerting.business.event.entity.Event
import com.sonrisa.alerting.business.event.entity.EventFilter
import com.sonrisa.commons.web.PageQuery
import com.sonrisa.commons.web.PageResponse
import reactor.core.publisher.Flux
import reactor.core.publisher.Mono

/** Persistence port for events; implemented in `integration.mongodb.event`. */
interface EventRepository {

    /** Fails with `DuplicateKeyException` if `(source, externalId)` already exists (AC-15.1). */
    fun insert(event: Event): Mono<Event>

    /** Newest first by `occurredAt`. */
    fun findPage(filter: EventFilter, page: PageQuery): Mono<PageResponse<Event>>

    /** Events waiting for the matcher, oldest first. */
    fun findPendingMatch(limit: Int): Flux<Event>

    fun markMatched(id: String): Mono<Void>
}
