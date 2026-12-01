package com.sonrisa.alerting.integration.mongodb.event

import com.sonrisa.alerting.business.event.entity.Event
import com.sonrisa.alerting.business.event.entity.EventCategory
import org.springframework.data.annotation.Id
import org.springframework.data.mongodb.core.index.CompoundIndex
import org.springframework.data.mongodb.core.index.CompoundIndexes
import org.springframework.data.mongodb.core.mapping.Document
import java.time.Instant

/** MongoDB mapping of [Event]. Indexes live here, so the entity stays free of persistence annotations. */
@Document("events")
@CompoundIndexes(
    // AC-15.1: the same source item is stored once.
    CompoundIndex(name = "source_externalId", def = "{'source': 1, 'externalId': 1}", unique = true),
    CompoundIndex(name = "category_occurredAt", def = "{'category': 1, 'occurredAt': -1}"),
    CompoundIndex(name = "occurredAt", def = "{'occurredAt': -1}"),
)
data class EventDocument(
    @Id val id: String? = null,
    val source: String,
    val externalId: String,
    val category: EventCategory,
    val title: String,
    val summary: String? = null,
    val url: String? = null,
    val occurredAt: Instant,
    val fetchedAt: Instant,
) {
    fun toEntity() = Event(
        id = id,
        source = source,
        externalId = externalId,
        category = category,
        title = title,
        summary = summary,
        url = url,
        occurredAt = occurredAt,
        fetchedAt = fetchedAt,
    )

    companion object {
        fun from(event: Event) = EventDocument(
            id = event.id,
            source = event.source,
            externalId = event.externalId,
            category = event.category,
            title = event.title,
            summary = event.summary,
            url = event.url,
            occurredAt = event.occurredAt,
            fetchedAt = event.fetchedAt,
        )
    }
}
