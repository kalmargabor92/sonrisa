package com.sonrisa.alerting.business.event.boundary

import com.sonrisa.alerting.business.event.control.EventQueryService
import com.sonrisa.alerting.business.event.entity.EventCategory
import com.sonrisa.alerting.business.event.entity.EventFilter
import com.sonrisa.commons.web.PageQuery
import com.sonrisa.commons.web.PageResponse
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import reactor.core.publisher.Mono

/** US-26. Not secured yet: ADMIN-only access comes with the auth slice (ADR-005). */
@RestController
@RequestMapping("/api/admin/events")
class AdminEventController(private val events: EventQueryService) {

    @GetMapping
    fun list(
        @RequestParam category: EventCategory?,
        @RequestParam source: String?,
        @RequestParam page: Int?,
        @RequestParam size: Int?,
    ): Mono<PageResponse<EventResponse>> =
        events.list(EventFilter(category, source), PageQuery.of(page, size))
            .map { result -> result.map(EventResponse::from) }
}
