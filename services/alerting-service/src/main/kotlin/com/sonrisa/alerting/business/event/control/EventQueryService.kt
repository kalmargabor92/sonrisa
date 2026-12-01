package com.sonrisa.alerting.business.event.control

import com.sonrisa.alerting.business.event.entity.Event
import com.sonrisa.alerting.business.event.entity.EventFilter
import com.sonrisa.commons.web.PageQuery
import com.sonrisa.commons.web.PageResponse
import org.springframework.stereotype.Service
import reactor.core.publisher.Mono

@Service
class EventQueryService(private val events: EventRepository) {

    /** Admin event list, newest first (US-26). */
    fun list(filter: EventFilter, page: PageQuery): Mono<PageResponse<Event>> = events.findPage(filter, page)
}
