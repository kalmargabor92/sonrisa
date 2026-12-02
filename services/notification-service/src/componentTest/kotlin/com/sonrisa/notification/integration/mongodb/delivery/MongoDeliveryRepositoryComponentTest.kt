package com.sonrisa.notification.integration.mongodb.delivery

import com.sonrisa.commons.mongo.test.EmbeddedMongo
import com.sonrisa.notification.business.delivery.control.DeliveryRepository
import com.sonrisa.notification.business.delivery.entity.Delivery
import com.sonrisa.notification.business.delivery.entity.DeliveryStatus
import com.sonrisa.notification.outboundMessage
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.dao.DuplicateKeyException
import org.springframework.data.mongodb.core.ReactiveMongoOperations
import org.springframework.data.mongodb.core.query.Query
import org.springframework.test.context.ActiveProfiles
import reactor.test.StepVerifier
import java.time.Instant

@SpringBootTest
@ActiveProfiles("test")
@EmbeddedMongo
class MongoDeliveryRepositoryComponentTest {

    @Autowired
    lateinit var repository: DeliveryRepository

    @Autowired
    lateinit var mongo: ReactiveMongoOperations

    private val delivery = Delivery(
        eventId = "E",
        ruleId = "R",
        userId = "U",
        channelConfigId = "C",
        channelType = "SLACK",
        message = outboundMessage("SLACK", settings = mapOf("webhookUrl" to "https://hooks.example/x")),
        createdAt = Instant.parse("2026-12-01T10:00:00Z"),
    )

    @BeforeEach
    fun clean() {
        mongo.remove(Query(), DeliveryDocument::class.java).block()
    }

    @Test
    fun `AC-21_1 unique index rejects a second delivery for the same event rule and channel`() {
        StepVerifier.create(repository.insert(delivery).then(repository.insert(delivery.copy(userId = "U2"))))
            .expectError(DuplicateKeyException::class.java)
            .verify()
    }

    @Test
    fun `stored message round-trips with settings and notification`() {
        val id = requireNotNull(repository.insert(delivery).block()?.id)

        repository.findById(id).block()?.message shouldBe delivery.message
    }

    @Test
    fun `claimFailed only claims FAILED deliveries`() {
        val failed = requireNotNull(repository.insert(delivery.copy(status = DeliveryStatus.FAILED)).block())
        val sent = requireNotNull(repository.insert(delivery.copy(eventId = "E2", status = DeliveryStatus.SENT)).block())

        repository.claimFailed(requireNotNull(failed.id)).block()?.status shouldBe DeliveryStatus.PENDING
        repository.claimFailed(requireNotNull(failed.id)).block() shouldBe null
        repository.claimFailed(requireNotNull(sent.id)).block() shouldBe null
    }
}
