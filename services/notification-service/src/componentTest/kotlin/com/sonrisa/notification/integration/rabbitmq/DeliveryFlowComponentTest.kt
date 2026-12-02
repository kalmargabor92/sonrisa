package com.sonrisa.notification.integration.rabbitmq

import com.sonrisa.commons.mongo.test.EmbeddedMongo
import com.sonrisa.commons.rabbit.DeliveryRequestMessage
import com.sonrisa.commons.rabbit.DeliveryTopology
import com.sonrisa.commons.rabbit.NotificationPayload
import com.sonrisa.notification.business.delivery.entity.DeliveryStatus
import com.sonrisa.notification.integration.mongodb.delivery.DeliveryDocument
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.amqp.rabbit.core.RabbitTemplate
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.testcontainers.service.connection.ServiceConnection
import org.springframework.context.annotation.Import
import org.springframework.data.mongodb.core.ReactiveMongoOperations
import org.springframework.data.mongodb.core.query.Query
import org.springframework.test.context.ActiveProfiles
import org.testcontainers.containers.RabbitMQContainer
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.utility.DockerImageName
import java.time.Instant

/** Broker → listener → dispatcher → email adapter → delivery log. Needs Docker (skipped without it). */
@SpringBootTest(properties = ["spring.rabbitmq.listener.simple.auto-startup=true"])
@ActiveProfiles("test")
@EmbeddedMongo
@Testcontainers(disabledWithoutDocker = true)
@Import(CapturingMailSender.Config::class)
class DeliveryFlowComponentTest {

    @Autowired
    lateinit var rabbit: RabbitTemplate

    @Autowired
    lateinit var mail: CapturingMailSender

    @Autowired
    lateinit var mongo: ReactiveMongoOperations

    @BeforeEach
    fun clean() {
        mongo.remove(Query(), DeliveryDocument::class.java).block()
        mail.messages.clear()
    }

    @Test
    fun `AC-04_3 email subject has category and title, body has severity, UTC time, location and source link`() {
        publish(request("r-1"))

        val delivered = awaitSent("event-r-1")
        delivered.attempts shouldBe 1
        val email = mail.messages.single()
        email.subject shouldBe "[EARTHQUAKE] M 7.1 - off the coast of Chile"
        email.allRecipients.single().toString() shouldBe "anna@example.com"
        val body = email.content.toString()
        body shouldContain "Severity: CRITICAL"
        body shouldContain "Time: 2026-12-01 10:00 UTC"
        body shouldContain "Location: -33.450, -70.660"
        body shouldContain "Source: https://earthquake.usgs.gov/event/r-1"
    }

    @Test
    fun `AC-24_1 email contains the unsubscribe link of the channel`() {
        publish(request("r-2"))

        awaitSent("event-r-2")
        mail.messages.single().content.toString() shouldContain "http://localhost:8080/unsubscribe/token-abc"
    }

    @Test
    fun `AC-21_1 the same request published twice gives one delivery and one email`() {
        publish(request("r-3"))
        awaitSent("event-r-3")
        publish(request("r-3"))
        publish(request("r-4"))
        awaitSent("event-r-4")

        mongo.count(Query(), DeliveryDocument::class.java).block() shouldBe 2
        mail.messages.size shouldBe 2
    }

    private fun publish(message: DeliveryRequestMessage) = rabbit.convertAndSend(DeliveryTopology.EXCHANGE, "EMAIL", message)

    private fun awaitSent(eventId: String): DeliveryDocument {
        val deadline = System.nanoTime() + TIMEOUT_NANOS
        while (System.nanoTime() < deadline) {
            val found = mongo.findAll(DeliveryDocument::class.java).filter { it.eventId == eventId }.blockFirst()
            if (found?.status == DeliveryStatus.SENT) return found
            Thread.sleep(POLL_MS)
        }
        error("delivery for $eventId was not SENT within the timeout")
    }

    private fun request(id: String) = DeliveryRequestMessage(
        requestId = id,
        eventId = "event-$id",
        ruleId = "rule-1",
        ruleName = "big quakes",
        userId = "user-1",
        channelConfigId = "channel-1",
        channelType = "EMAIL",
        settings = mapOf("address" to "anna@example.com"),
        unsubscribeUrl = "http://localhost:8080/unsubscribe/token-abc",
        notification = NotificationPayload(
            category = "EARTHQUAKE",
            title = "M 7.1 - off the coast of Chile",
            summary = null,
            url = "https://earthquake.usgs.gov/event/$id",
            severity = "CRITICAL",
            occurredAt = Instant.parse("2026-12-01T10:00:00Z"),
            latitude = -33.45,
            longitude = -70.66,
        ),
    )

    companion object {
        private const val TIMEOUT_NANOS = 15_000_000_000L
        private const val POLL_MS = 100L

        @Container
        @ServiceConnection
        @JvmField
        val broker = RabbitMQContainer(DockerImageName.parse("rabbitmq:4.1-management"))
    }
}
