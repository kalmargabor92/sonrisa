package com.sonrisa.notification.integration.mongodb.delivery

import com.sonrisa.commons.mongo.test.EmbeddedMongo
import com.sonrisa.notification.business.delivery.control.DeliveryRepository
import com.sonrisa.notification.business.delivery.entity.Delivery
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.dao.DuplicateKeyException
import org.springframework.data.mongodb.core.ReactiveMongoOperations
import org.springframework.data.mongodb.core.query.Query
import reactor.test.StepVerifier
import java.time.Instant

@SpringBootTest
@EmbeddedMongo
class MongoDeliveryRepositoryComponentTest {

    @Autowired
    lateinit var repository: DeliveryRepository

    @Autowired
    lateinit var mongo: ReactiveMongoOperations

    @BeforeEach
    fun clean() {
        mongo.remove(Query(), DeliveryDocument::class.java).block()
    }

    @Test
    fun `AC-21_1 unique index rejects a second delivery for the same event rule and channel`() {
        val delivery = Delivery(
            eventId = "E",
            ruleId = "R",
            userId = "U",
            channelConfigId = "C",
            channelType = "SLACK",
            createdAt = Instant.parse("2026-12-01T10:00:00Z"),
        )

        StepVerifier.create(repository.insert(delivery).then(repository.insert(delivery.copy(userId = "U2"))))
            .expectError(DuplicateKeyException::class.java)
            .verify()
    }
}
