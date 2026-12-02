package com.sonrisa.alerting.business.simulator.boundary

import com.sonrisa.alerting.business.channel.control.ChannelConfigRepository
import com.sonrisa.alerting.business.event.boundary.EventResponse
import com.sonrisa.alerting.business.event.entity.MatchState
import com.sonrisa.alerting.business.match.control.MatchService
import com.sonrisa.alerting.business.rule.control.RuleRepository
import com.sonrisa.alerting.clientAs
import com.sonrisa.alerting.emailChannel
import com.sonrisa.alerting.integration.mongodb.channel.ChannelConfigDocument
import com.sonrisa.alerting.integration.mongodb.delivery.DeliveryRequestDocument
import com.sonrisa.alerting.integration.mongodb.event.EventDocument
import com.sonrisa.alerting.integration.mongodb.match.MatchDocument
import com.sonrisa.alerting.integration.mongodb.rule.RuleDocument
import com.sonrisa.alerting.integration.mongodb.source.SourceStateDocument
import com.sonrisa.alerting.quakeRule
import com.sonrisa.commons.mongo.test.EmbeddedMongo
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.ApplicationContext
import org.springframework.data.mongodb.core.ReactiveMongoOperations
import org.springframework.data.mongodb.core.query.Query
import org.springframework.http.MediaType
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.reactive.server.WebTestClient
import org.springframework.test.web.reactive.server.expectBody
import java.time.Instant

@SpringBootTest
@ActiveProfiles("test")
@EmbeddedMongo
class SimulatorComponentTest {

    @Autowired
    lateinit var context: ApplicationContext

    @Autowired
    lateinit var matching: MatchService

    @Autowired
    lateinit var rules: RuleRepository

    @Autowired
    lateinit var channels: ChannelConfigRepository

    @Autowired
    lateinit var mongo: ReactiveMongoOperations

    private val client: WebTestClient by lazy { clientAs(context) }

    @BeforeEach
    fun clean() {
        listOf(
            EventDocument::class.java,
            RuleDocument::class.java,
            MatchDocument::class.java,
            ChannelConfigDocument::class.java,
            DeliveryRequestDocument::class.java,
            SourceStateDocument::class.java,
        ).forEach { mongo.remove(Query(), it).block() }
    }

    @Test
    fun `AC-14_1 injected M7_1 earthquake goes through matching to a delivery request`() {
        val channel = requireNotNull(channels.insert(emailChannel("u-1", "t-1")).block()?.id)
        rules.insert(quakeRule("u-1", listOf(channel))).block()

        inject(
            """{"category": "EARTHQUAKE", "title": "M 7.1 - Simulated", "severity": "CRITICAL", "magnitude": 7.1,
               "latitude": -33.45, "longitude": -70.66}""",
        ).expectStatus().isCreated

        matching.matchPending(Instant.now(), batchSize = 10).block() shouldBe 1
        mongo.findAll(EventDocument::class.java).blockFirst()?.matchState shouldBe MatchState.DONE
        val request = requireNotNull(mongo.findAll(DeliveryRequestDocument::class.java).blockFirst())
        request.channelConfigId shouldBe channel
        request.content.title shouldBe "M 7.1 - Simulated"
    }

    @Test
    fun `AC-14_2 injected event is listed with source SIMULATOR and counted in source health`() {
        val created = inject("""{"category": "EARTHQUAKE", "title": "M 7.1 - Simulated", "magnitude": 7.1}""")
            .expectStatus().isCreated
            .expectBody<EventResponse>().returnResult().responseBody

        created?.source shouldBe "SIMULATOR"
        client.get().uri("/api/admin/events?source=SIMULATOR").exchange()
            .expectStatus().isOk
            .expectBody().jsonPath("$.total").isEqualTo(1).jsonPath("$.items[0].source").isEqualTo("SIMULATOR")
        client.get().uri("/api/admin/sources").exchange()
            .expectStatus().isOk
            .expectBody().jsonPath("$[0].name").isEqualTo("SIMULATOR").jsonPath("$[0].eventsLast24h").isEqualTo(1)
    }

    @Test
    fun `missing category or title gives 400`() {
        inject("""{"title": "no category"}""").expectStatus().isBadRequest
        inject("""{"category": "NEWS"}""").expectStatus().isBadRequest
    }

    private fun inject(json: String) =
        client.post().uri("/api/admin/simulator/events").contentType(MediaType.APPLICATION_JSON).bodyValue(json).exchange()
}
