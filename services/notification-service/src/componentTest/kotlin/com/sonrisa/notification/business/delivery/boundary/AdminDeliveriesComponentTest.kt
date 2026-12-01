package com.sonrisa.notification.business.delivery.boundary

import com.sonrisa.commons.mongo.test.EmbeddedMongo
import com.sonrisa.commons.web.PageResponse
import com.sonrisa.notification.business.delivery.control.DeliveryRepository
import com.sonrisa.notification.business.delivery.entity.Delivery
import com.sonrisa.notification.business.delivery.entity.DeliveryStatus
import com.sonrisa.notification.integration.mongodb.delivery.DeliveryDocument
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.data.mongodb.core.ReactiveMongoOperations
import org.springframework.data.mongodb.core.query.Query
import org.springframework.test.web.reactive.server.WebTestClient
import org.springframework.test.web.reactive.server.expectBody
import reactor.core.publisher.Flux
import java.time.Instant

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
@EmbeddedMongo
class AdminDeliveriesComponentTest {

    @Autowired
    lateinit var client: WebTestClient

    @Autowired
    lateinit var repository: DeliveryRepository

    @Autowired
    lateinit var mongo: ReactiveMongoOperations

    private val base = Instant.parse("2026-12-01T00:00:00Z")

    @BeforeEach
    fun seed() {
        mongo.remove(Query(), DeliveryDocument::class.java).block()
        Flux.just(
            delivery("d-sent", "EMAIL", DeliveryStatus.SENT, minutes = 1),
            delivery("d-failed-old", "SLACK", DeliveryStatus.FAILED, minutes = 2, lastError = "404 invalid webhook"),
            delivery("d-pending", "SLACK", DeliveryStatus.PENDING, minutes = 3),
            delivery("d-failed-new", "EMAIL", DeliveryStatus.FAILED, minutes = 4, lastError = "SMTP timeout"),
        ).concatMap(repository::insert).blockLast()
    }

    @Test
    fun `AC-27_1 status FAILED lists only failed deliveries newest first with attempts and last error`() {
        val result = get("/api/admin/deliveries?status=FAILED")

        result.items.map { it.eventId } shouldContainExactly listOf("d-failed-new", "d-failed-old")
        with(result.items.first()) {
            userId shouldBe "user-1"
            channelType shouldBe "EMAIL"
            attempts shouldBe 3
            lastError shouldBe "SMTP timeout"
        }
    }

    @Test
    fun `AC-27_2 channel type narrows the list`() {
        get("/api/admin/deliveries?channelType=SLACK").items.map { it.eventId } shouldContainExactly
            listOf("d-pending", "d-failed-old")
    }

    @Test
    fun `unknown status is rejected with 400`() {
        client.get().uri("/api/admin/deliveries?status=LOST").exchange().expectStatus().isBadRequest
    }

    private fun get(uri: String): PageResponse<DeliveryResponse> =
        requireNotNull(
            client.get().uri(uri).exchange()
                .expectStatus().isOk
                .expectBody<PageResponse<DeliveryResponse>>()
                .returnResult().responseBody,
        )

    // eventId doubles as a readable label, so assertions can name the delivery.
    private fun delivery(
        eventId: String,
        channelType: String,
        status: DeliveryStatus,
        minutes: Long,
        lastError: String? = null,
    ) = Delivery(
        eventId = eventId,
        ruleId = "rule-1",
        userId = "user-1",
        channelConfigId = "channel-$channelType",
        channelType = channelType,
        status = status,
        attempts = if (status == DeliveryStatus.FAILED) 3 else 1,
        lastError = lastError,
        createdAt = base.plusSeconds(minutes * 60),
    )
}
