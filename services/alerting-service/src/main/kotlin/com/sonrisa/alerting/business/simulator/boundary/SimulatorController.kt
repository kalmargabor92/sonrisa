package com.sonrisa.alerting.business.simulator.boundary

import com.sonrisa.alerting.business.event.boundary.EventResponse
import com.sonrisa.alerting.business.event.entity.Event
import com.sonrisa.alerting.business.event.entity.EventAttributes
import com.sonrisa.alerting.business.event.entity.EventCategory
import com.sonrisa.alerting.business.event.entity.GeoPoint
import com.sonrisa.alerting.business.event.entity.Severity
import com.sonrisa.alerting.business.simulator.control.SimulatorService
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.server.ResponseStatusException
import reactor.core.publisher.Mono
import java.time.Clock
import java.time.Instant

/** `severity` defaults to MEDIUM and `occurredAt` to now (I-12 in `02-requirements.md`). */
data class SimulatedEventRequest(
    val category: EventCategory? = null,
    val title: String? = null,
    val summary: String? = null,
    val url: String? = null,
    val severity: Severity? = null,
    val magnitude: Double? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val symbol: String? = null,
    val windowMinutes: Int? = null,
    val changePct: Double? = null,
    val occurredAt: Instant? = null,
)

/** US-14 event injection, ADMIN only (AC-14.3 via `/api/admin/**`). */
@RestController
@RequestMapping("/api/admin/simulator")
class SimulatorController(private val simulator: SimulatorService, private val clock: Clock) {

    @PostMapping("/events")
    @ResponseStatus(HttpStatus.CREATED)
    fun inject(@RequestBody request: SimulatedEventRequest): Mono<EventResponse> =
        simulator.inject(toEvent(request)).map(EventResponse::from)

    private fun toEvent(request: SimulatedEventRequest): Event {
        validationError(request)?.let { throw ResponseStatusException(HttpStatus.BAD_REQUEST, it) }
        val now = clock.instant()
        return Event(
            source = SimulatorService.SOURCE,
            externalId = "",
            category = requireNotNull(request.category),
            title = requireNotNull(request.title),
            summary = request.summary,
            url = request.url,
            severity = request.severity ?: Severity.MEDIUM,
            location = request.latitude?.let { GeoPoint(it, requireNotNull(request.longitude)) },
            attributes = EventAttributes(request.magnitude, request.symbol, request.windowMinutes, request.changePct),
            occurredAt = request.occurredAt ?: now,
            fetchedAt = now,
        )
    }

    private fun validationError(request: SimulatedEventRequest): String? = when {
        request.category == null -> "category is required"
        request.title.isNullOrBlank() -> "title is required"
        (request.latitude == null) != (request.longitude == null) -> "latitude and longitude go together"
        else -> null
    }
}
