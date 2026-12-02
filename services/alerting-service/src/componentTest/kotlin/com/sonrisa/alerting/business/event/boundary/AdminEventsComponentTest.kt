package com.sonrisa.alerting.business.event.boundary

import com.sonrisa.alerting.business.event.control.EventRepository
import com.sonrisa.alerting.business.event.entity.Event
import com.sonrisa.alerting.business.event.entity.EventCategory
import com.sonrisa.alerting.business.event.entity.Severity
import com.sonrisa.alerting.integration.mongodb.event.EventDocument
import com.sonrisa.commons.mongo.test.EmbeddedMongo
import com.sonrisa.commons.web.PageResponse
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import com.sonrisa.alerting.clientAs
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.ApplicationContext
import org.springframework.test.context.ActiveProfiles
import org.springframework.data.mongodb.core.ReactiveMongoOperations
import org.springframework.data.mongodb.core.query.Query
import org.springframework.test.web.reactive.server.WebTestClient
import org.springframework.test.web.reactive.server.expectBody
import reactor.core.publisher.Flux
import java.time.Instant

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@EmbeddedMongo
class AdminEventsComponentTest {

    @Autowired
    lateinit var context: ApplicationContext

    private val client: WebTestClient by lazy { clientAs(context) }

    @Autowired
    lateinit var repository: EventRepository

    @Autowired
    lateinit var mongo: ReactiveMongoOperations

    private val base = Instant.parse("2026-12-01T00:00:00Z")

    @BeforeEach
    fun clean() {
        mongo.remove(Query(), EventDocument::class.java).block()
    }

    @Test
    fun `AC-26_1 lists 120 events newest first 50 per page`() {
        seed((0 until 120).map { event("USGS", "e-$it", EventCategory.EARTHQUAKE, minutes = it.toLong()) })

        val first = get("/api/admin/events")
        first.total shouldBe 120
        first.items.size shouldBe 50
        first.items.first().externalId shouldBe "e-119"
        first.items.zipWithNext().all { (a, b) -> a.occurredAt >= b.occurredAt } shouldBe true

        val last = get("/api/admin/events?page=2")
        last.items.map { it.externalId } shouldContainExactly (19 downTo 0).map { "e-$it" }
    }

    @Test
    fun `AC-26_2 filters by category and source`() {
        seed(
            listOf(
                event("USGS", "q-1", EventCategory.EARTHQUAKE, minutes = 1),
                event("GDACS", "q-2", EventCategory.EARTHQUAKE, minutes = 2),
                event("RSS", "n-1", EventCategory.NEWS, minutes = 3),
            ),
        )

        get("/api/admin/events?category=EARTHQUAKE").items.map { it.externalId } shouldContainExactly
            listOf("q-2", "q-1")
        get("/api/admin/events?category=EARTHQUAKE&source=USGS").items.map { it.externalId } shouldContainExactly
            listOf("q-1")
    }

    @Test
    fun `invalid page size and unknown category are rejected with 400`() {
        client.get().uri("/api/admin/events?size=0").exchange().expectStatus().isBadRequest
        client.get().uri("/api/admin/events?category=VOLCANO").exchange().expectStatus().isBadRequest
    }

    private fun get(uri: String): PageResponse<EventResponse> =
        requireNotNull(
            client.get().uri(uri).exchange()
                .expectStatus().isOk
                .expectBody<PageResponse<EventResponse>>()
                .returnResult().responseBody,
        )

    private fun seed(events: List<Event>) {
        Flux.fromIterable(events).concatMap(repository::insert).blockLast()
    }

    private fun event(source: String, externalId: String, category: EventCategory, minutes: Long) = Event(
        source = source,
        externalId = externalId,
        category = category,
        title = "Event $externalId",
        severity = Severity.MEDIUM,
        occurredAt = base.plusSeconds(minutes * 60),
        fetchedAt = base.plusSeconds(minutes * 60 + 30),
    )
}
