package com.sonrisa.alerting.business.event.entity

import java.time.Instant

enum class EventCategory { EARTHQUAKE, MARKET, NEWS }

/**
 * A normalized event from a source (`03-architecture.md` §4). Walking-skeleton subset: severity, location,
 * attributes, raw payload, content hash and match state come with the ingest slice.
 */
data class Event(
    val id: String? = null,
    val source: String,
    val externalId: String,
    val category: EventCategory,
    val title: String,
    val summary: String? = null,
    val url: String? = null,
    val occurredAt: Instant,
    val fetchedAt: Instant,
)

data class EventFilter(val category: EventCategory? = null, val source: String? = null)
