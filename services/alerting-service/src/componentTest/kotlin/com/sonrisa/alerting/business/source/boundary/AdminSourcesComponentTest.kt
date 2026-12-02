package com.sonrisa.alerting.business.source.boundary

import com.sonrisa.alerting.T0
import com.sonrisa.alerting.business.event.control.EventRepository
import com.sonrisa.alerting.business.source.control.SourceStateRepository
import com.sonrisa.alerting.clientAs
import com.sonrisa.alerting.integration.mongodb.event.EventDocument
import com.sonrisa.alerting.integration.mongodb.source.SourceStateDocument
import com.sonrisa.alerting.quake
import com.sonrisa.commons.mongo.test.EmbeddedMongo
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.ApplicationContext
import org.springframework.data.mongodb.core.ReactiveMongoOperations
import org.springframework.data.mongodb.core.query.Query
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.reactive.server.WebTestClient
import org.springframework.test.web.reactive.server.expectBodyList
import java.time.Duration
import java.time.Instant
import java.time.temporal.ChronoUnit

/**
 * US-25 with the sources named in the ACs (USGS, MARKET). Their pollers are cut from the POC, so the states are
 * written through the repository the pollers would use.
 */
@SpringBootTest
@ActiveProfiles("test")
@EmbeddedMongo
class AdminSourcesComponentTest {

    @Autowired
    lateinit var context: ApplicationContext

    @Autowired
    lateinit var sources: SourceStateRepository

    @Autowired
    lateinit var events: EventRepository

    @Autowired
    lateinit var mongo: ReactiveMongoOperations

    private val client: WebTestClient by lazy { clientAs(context) }

    @BeforeEach
    fun clean() {
        listOf(EventDocument::class.java, SourceStateDocument::class.java).forEach { mongo.remove(Query(), it).block() }
    }

    @Test
    fun `AC-25_1 each source shows state, last success, last error, error count and events of the last 24h`() {
        val now = Instant.now().truncatedTo(ChronoUnit.MILLIS)
        sources.recordSuccess("USGS", now.minusSeconds(60)).block()
        sources.recordSuccess("MARKET", now.minusSeconds(120)).block()
        sources.recordFailure("MARKET", now.minusSeconds(30), "HTTP 503").block()
        events.insert(quake("q-1", 6.1).copy(fetchedAt = now.minusSeconds(60))).block()
        events.insert(quake("q-2", 6.2).copy(fetchedAt = now.minus(Duration.ofHours(25)))).block()

        val rows = list()

        rows.map { it.name } shouldBe listOf("MARKET", "USGS")
        rows.first { it.name == "USGS" }.let {
            it.enabled shouldBe true
            it.lastSuccessAt shouldBe now.minusSeconds(60)
            it.consecutiveErrors shouldBe 0
            it.eventsLast24h shouldBe 1
            it.healthy shouldBe true
        }
        rows.first { it.name == "MARKET" }.let {
            it.lastError shouldBe "HTTP 503"
            it.consecutiveErrors shouldBe 1
            it.eventsLast24h shouldBe 0
        }
    }

    @Test
    fun `AC-25_2 three failed polls in a row flag the source as unhealthy, a success resets it`() {
        repeat(3) { sources.recordFailure("USGS", T0.plusSeconds(it * 60L), "timeout").block() }

        list().single().let {
            it.consecutiveErrors shouldBe 3
            it.healthy shouldBe false
        }

        sources.recordSuccess("USGS", T0.plusSeconds(600)).block()
        list().single().healthy shouldBe true
    }

    private fun list() = client.get().uri("/api/admin/sources").exchange()
        .expectStatus().isOk
        .expectBodyList<SourceHealthResponse>().returnResult().responseBody.orEmpty()
}
