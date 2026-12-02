package com.sonrisa.alerting.business.source.control

import com.sonrisa.alerting.business.event.control.EventRepository
import com.sonrisa.alerting.business.source.entity.SourceState
import org.springframework.stereotype.Service
import reactor.core.publisher.Flux
import java.time.Duration
import java.time.Instant

data class SourceHealth(val state: SourceState, val eventsLast24h: Long)

@Service
class SourceHealthService(
    private val sources: SourceStateRepository,
    private val events: EventRepository,
) {

    /** AC-25.1: every known source with its state and the number of events fetched in the last 24 h. */
    fun list(now: Instant): Flux<SourceHealth> =
        sources.findAll()
            .sort(compareBy<SourceState> { it.name })
            .concatMap { state -> events.countBySourceSince(state.name, now.minus(LAST_DAY)).map { SourceHealth(state, it) } }

    private companion object {
        val LAST_DAY: Duration = Duration.ofHours(24)
    }
}
