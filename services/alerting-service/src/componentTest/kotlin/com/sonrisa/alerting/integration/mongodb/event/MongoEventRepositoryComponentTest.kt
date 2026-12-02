package com.sonrisa.alerting.integration.mongodb.event

import com.sonrisa.alerting.business.event.control.EventRepository
import com.sonrisa.alerting.business.event.entity.Event
import com.sonrisa.alerting.business.event.entity.EventCategory
import com.sonrisa.alerting.business.event.entity.Severity
import com.sonrisa.commons.mongo.test.EmbeddedMongo
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.ActiveProfiles
import org.springframework.dao.DuplicateKeyException
import org.springframework.data.mongodb.core.ReactiveMongoOperations
import org.springframework.data.mongodb.core.query.Query
import reactor.test.StepVerifier
import java.time.Instant

@SpringBootTest
@ActiveProfiles("test")
@EmbeddedMongo
class MongoEventRepositoryComponentTest {

    @Autowired
    lateinit var repository: EventRepository

    @Autowired
    lateinit var mongo: ReactiveMongoOperations

    @BeforeEach
    fun clean() {
        mongo.remove(Query(), EventDocument::class.java).block()
    }

    @Test
    fun `AC-15_1 unique index rejects a second event with the same source and externalId`() {
        val event = Event(
            source = "USGS",
            externalId = "us7000abcd",
            category = EventCategory.EARTHQUAKE,
            title = "M 6.1 - Off the coast",
            severity = Severity.HIGH,
            occurredAt = Instant.parse("2026-12-01T10:00:00Z"),
            fetchedAt = Instant.parse("2026-12-01T10:01:00Z"),
        )

        StepVerifier.create(repository.insert(event).then(repository.insert(event.copy(title = "changed"))))
            .expectError(DuplicateKeyException::class.java)
            .verify()
    }
}
