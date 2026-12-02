package com.sonrisa.alerting.business.simulator.control

import com.sonrisa.alerting.business.event.control.EventRepository
import com.sonrisa.alerting.business.event.entity.Event
import com.sonrisa.alerting.business.source.control.SourceStateRepository
import org.springframework.stereotype.Service
import reactor.core.publisher.Mono
import java.time.Clock
import java.util.UUID

/**
 * US-14: the only event source in the POC (USGS, RSS and market ingest are cut for time and money).
 * Injected events are stored as `PENDING`, so the normal matcher and outbox pick them up (AC-14.1).
 */
@Service
class SimulatorService(
    private val events: EventRepository,
    private val sources: SourceStateRepository,
    private val clock: Clock,
) {

    /** [draft] without `source`, `externalId` and `fetchedAt`; they are set here (AC-14.2). */
    fun inject(draft: Event): Mono<Event> {
        val now = clock.instant()
        val event = draft.copy(id = null, source = SOURCE, externalId = UUID.randomUUID().toString(), fetchedAt = now)
        return events.insert(event).flatMap { saved -> sources.recordSuccess(SOURCE, now).thenReturn(saved) }
    }

    companion object {
        const val SOURCE = "SIMULATOR"
    }
}
