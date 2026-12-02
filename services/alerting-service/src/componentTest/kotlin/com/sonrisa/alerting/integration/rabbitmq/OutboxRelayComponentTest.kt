package com.sonrisa.alerting.integration.rabbitmq

import com.sonrisa.alerting.T0
import com.sonrisa.alerting.business.delivery.control.DeliveryRequestRepository
import com.sonrisa.alerting.business.delivery.control.OutboxRelay
import com.sonrisa.alerting.business.delivery.entity.DeliveryRequest
import com.sonrisa.alerting.business.delivery.entity.NotificationContent
import com.sonrisa.alerting.business.event.entity.EventCategory
import com.sonrisa.alerting.business.event.entity.GeoPoint
import com.sonrisa.alerting.business.event.entity.Severity
import com.sonrisa.alerting.integration.mongodb.delivery.DeliveryRequestDocument
import com.sonrisa.commons.mongo.test.EmbeddedMongo
import com.sonrisa.commons.rabbit.DeliveryRequestMessage
import com.sonrisa.commons.rabbit.DeliveryTopology
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.amqp.core.AmqpAdmin
import org.springframework.amqp.rabbit.core.RabbitTemplate
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.testcontainers.service.connection.ServiceConnection
import org.springframework.data.mongodb.core.ReactiveMongoOperations
import org.springframework.data.mongodb.core.query.Query
import org.springframework.test.context.ActiveProfiles
import org.testcontainers.containers.RabbitMQContainer
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers

/** Outbox → RabbitMQ with publisher confirms (ADR-010, D-16). Needs Docker (skipped without it). */
@SpringBootTest
@ActiveProfiles("test")
@EmbeddedMongo
@Testcontainers(disabledWithoutDocker = true)
class OutboxRelayComponentTest {

    @Autowired
    lateinit var relay: OutboxRelay

    @Autowired
    lateinit var requests: DeliveryRequestRepository

    @Autowired
    lateinit var rabbit: RabbitTemplate

    @Autowired
    lateinit var admin: AmqpAdmin

    @Autowired
    lateinit var mongo: ReactiveMongoOperations

    @BeforeEach
    fun clean() {
        mongo.remove(Query(), DeliveryRequestDocument::class.java).block()
        // Declared here so the purge works on the first run; the publisher adds exchange and binding on its first publish.
        admin.declareQueue(DeliveryTopology.queue("EMAIL"))
        admin.purgeQueue(DeliveryTopology.queueName("EMAIL"), false)
    }

    @Test
    fun `relay publishes the full delivery request to the queue of its channel type and marks it published`() {
        requests.insertIfAbsent(request("e-1")).block()

        relay.relay(T0, batchSize = 10).block() shouldBe 1

        val message = rabbit.receiveAndConvert(DeliveryTopology.queueName("EMAIL"), RECEIVE_TIMEOUT_MS) as DeliveryRequestMessage
        message.eventId shouldBe "e-1"
        message.channelType shouldBe "EMAIL"
        message.settings shouldBe mapOf("address" to "anna@example.com")
        message.unsubscribeUrl shouldBe "http://localhost:8080/unsubscribe/token-1"
        message.notification.title shouldBe "M 7.1 - off the coast"
        message.notification.severity shouldBe "CRITICAL"
        message.notification.latitude shouldBe -33.45
        mongo.findAll(DeliveryRequestDocument::class.java).blockFirst()?.publishedAt shouldNotBe null
    }

    @Test
    fun `published requests are not sent again`() {
        requests.insertIfAbsent(request("e-1")).block()

        relay.relay(T0, batchSize = 10).block() shouldBe 1
        relay.relay(T0.plusSeconds(2), batchSize = 10).block() shouldBe 0
    }

    private fun request(eventId: String) = DeliveryRequest(
        matchId = "m-$eventId",
        eventId = eventId,
        ruleId = "r-1",
        ruleName = "quakes",
        userId = "u-1",
        channelConfigId = "c-1",
        channelType = "EMAIL",
        settings = mapOf("address" to "anna@example.com"),
        unsubscribeUrl = "http://localhost:8080/unsubscribe/token-1",
        content = NotificationContent(
            category = EventCategory.EARTHQUAKE,
            title = "M 7.1 - off the coast",
            summary = null,
            url = null,
            severity = Severity.CRITICAL,
            occurredAt = T0.minusSeconds(60),
            location = GeoPoint(-33.45, -70.66),
        ),
        createdAt = T0,
    )

    companion object {
        private const val RECEIVE_TIMEOUT_MS = 5_000L

        @Container
        @ServiceConnection
        @JvmField
        val broker = RabbitMQContainer("rabbitmq:4.1-management")
    }
}
