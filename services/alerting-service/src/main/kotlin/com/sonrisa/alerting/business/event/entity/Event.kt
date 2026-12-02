package com.sonrisa.alerting.business.event.entity

import java.time.Instant

enum class EventCategory { EARTHQUAKE, MARKET, NEWS }

/** Common scale across sources, mapped per source (I-1). Declared from lowest to highest, so `>=` compares importance. */
enum class Severity { LOW, MEDIUM, HIGH, CRITICAL }

/** Pipeline state between ingest and matching (`03-architecture.md` §2, stages 3→4). */
enum class MatchState { PENDING, DONE }

data class GeoPoint(val latitude: Double, val longitude: Double)

/** Normalized, category-specific values the matcher reads (`attributes` in `03-architecture.md` §4). */
data class EventAttributes(
    val magnitude: Double? = null,
    val symbol: String? = null,
    val windowMinutes: Int? = null,
    val changePct: Double? = null,
)

/**
 * A normalized event from a source (`03-architecture.md` §4). Not yet modelled: raw payload and content hash
 * (ingest slice).
 */
data class Event(
    val id: String? = null,
    val source: String,
    val externalId: String,
    val category: EventCategory,
    val title: String,
    val summary: String? = null,
    val url: String? = null,
    val severity: Severity,
    val location: GeoPoint? = null,
    val attributes: EventAttributes = EventAttributes(),
    val occurredAt: Instant,
    val fetchedAt: Instant,
    val matchState: MatchState = MatchState.PENDING,
)

data class EventFilter(val category: EventCategory? = null, val source: String? = null)
