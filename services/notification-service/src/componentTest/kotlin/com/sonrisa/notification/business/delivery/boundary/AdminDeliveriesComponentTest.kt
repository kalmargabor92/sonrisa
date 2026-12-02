package com.sonrisa.notification.business.delivery.boundary

import com.sonrisa.commons.mongo.test.EmbeddedMongo
import com.sonrisa.commons.web.PageResponse
import com.sonrisa.notification.business.delivery.control.DeliveryRepository
import com.sonrisa.notification.business.delivery.entity.Delivery
import com.sonrisa.notification.business.delivery.entity.DeliveryStatus
import com.sonrisa.notification.clientAs
import com.sonrisa.notification.integration.mongodb.delivery.DeliveryDocument
import com.sonrisa.notification.outboundMessage
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.ApplicationContext
import org.springframework.data.mongodb.core.ReactiveMongoOperations
import org.springframework.data.mongodb.core.query.Query
import org.springframework.http.HttpStatus
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.reactive.server.expectBody
import reactor.core.publisher.Flux
import java.time.Instant

@SpringBootTest
@ActiveProfiles("test")
@EmbeddedMongo
class AdminDeliveriesComponentTest {

    @Autowired
    lateinit var context: ApplicationContext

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
    fun `AC-27_1 status FAILED lists only failed deliveries newest first with event title, attempts and last error`() {
        val result = get("/api/admin/deliveries?status=FAILED")

        result.items.map { it.eventId } shouldContainExactly listOf("d-failed-new", "d-failed-old")
        with(result.items.first()) {
            userId shouldBe "user-1"
            channelType shouldBe "EMAIL"
            eventTitle shouldBe "event d-failed-new"
            attempts shouldBe 3
            lastError shouldBe "SMTP timeout"
        }
    }

    @Test
    fun `AC-27_1 list does not expose channel settings`() {
        clientAs(context).get().uri("/api/admin/deliveries").exchange()
            .expectStatus().isOk
            .expectBody().jsonPath("$.items[0].message").doesNotExist()
            .jsonPath("$.items[0].settings").doesNotExist()
    }

    @Test
    fun `AC-27_2 channel type narrows the list`() {
        get("/api/admin/deliveries?channelType=SLACK").items.map { it.eventId } shouldContainExactly
            listOf("d-pending", "d-failed-old")
    }

    @Test
    fun `unknown status is rejected with 400`() {
        clientAs(context).get().uri("/api/admin/deliveries?status=LOST").exchange().expectStatus().isBadRequest
    }

    @Test
    fun `AC-29_1 resend of a FAILED delivery makes a new attempt and records SENT`() {
        val failed = insert(delivery("d-console", "CONSOLE", DeliveryStatus.FAILED, minutes = 5, lastError = "boom"))

        val result = clientAs(context).post().uri("/api/admin/deliveries/${failed.id}/resend").exchange()
            .expectStatus().isOk
            .expectBody<DeliveryResponse>().returnResult().responseBody

        result?.status shouldBe DeliveryStatus.SENT
        result?.attempts shouldBe 4
        result?.sentAt shouldNotBe null
        result?.lastError shouldBe null
    }

    @Test
    fun `AC-29_2 resend of a SENT delivery is rejected with 409 and nothing is sent`() {
        val sent = insert(delivery("d-console-sent", "CONSOLE", DeliveryStatus.SENT, minutes = 5))

        clientAs(context).post().uri("/api/admin/deliveries/${sent.id}/resend").exchange()
            .expectStatus().isEqualTo(HttpStatus.CONFLICT)

        repository.findById(requireNotNull(sent.id)).block()?.attempts shouldBe 1
    }

    @Test
    fun `resend of an unknown delivery returns 404`() {
        clientAs(context).post().uri("/api/admin/deliveries/000000000000000000000000/resend").exchange().expectStatus().isNotFound
    }

    @Test
    fun `AC-01_3 unauthenticated request returns 401`() {
        clientAs(context, role = null).get().uri("/api/admin/deliveries").exchange().expectStatus().isUnauthorized
    }

    @Test
    fun `AC-02_1 USER role gets 403`() {
        clientAs(context, role = "USER").get().uri("/api/admin/deliveries").exchange().expectStatus().isForbidden
        clientAs(context, role = "USER").post().uri("/api/admin/deliveries/x/resend").exchange().expectStatus().isForbidden
    }

    private fun get(uri: String): PageResponse<DeliveryResponse> =
        requireNotNull(
            clientAs(context).get().uri(uri).exchange()
                .expectStatus().isOk
                .expectBody<PageResponse<DeliveryResponse>>()
                .returnResult().responseBody,
        )

    private fun insert(delivery: Delivery) = requireNotNull(repository.insert(delivery).block())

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
        message = outboundMessage(channelType, title = "event $eventId"),
        status = status,
        attempts = if (status == DeliveryStatus.FAILED) 3 else 1,
        lastError = lastError,
        createdAt = base.plusSeconds(minutes * 60),
    )
}
