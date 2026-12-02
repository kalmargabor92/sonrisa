package com.sonrisa.alerting.business.event.boundary

import com.sonrisa.alerting.business.event.entity.Event
import com.sonrisa.alerting.business.event.entity.EventCategory
import com.sonrisa.alerting.business.event.entity.Severity
import java.time.Instant

data class EventResponse(
    val id: String,
    val source: String,
    val externalId: String,
    val category: EventCategory,
    val title: String,
    val summary: String?,
    val url: String?,
    val severity: Severity,
    val occurredAt: Instant,
) {
    companion object {
        fun from(event: Event) = EventResponse(
            id = requireNotNull(event.id),
            source = event.source,
            externalId = event.externalId,
            category = event.category,
            title = event.title,
            summary = event.summary,
            url = event.url,
            severity = event.severity,
            occurredAt = event.occurredAt,
        )
    }
}
