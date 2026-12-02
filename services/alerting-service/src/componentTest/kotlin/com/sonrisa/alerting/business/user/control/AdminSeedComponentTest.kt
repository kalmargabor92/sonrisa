package com.sonrisa.alerting.business.user.control

import com.sonrisa.alerting.business.user.entity.Role
import com.sonrisa.alerting.integration.mongodb.user.UserDocument
import com.sonrisa.commons.mongo.test.EmbeddedMongo
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldStartWith
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.data.mongodb.core.ReactiveMongoOperations
import org.springframework.data.mongodb.core.query.Query
import org.springframework.test.context.ActiveProfiles

/** The test profile has blank admin credentials, so the startup seeder did nothing; the test calls it directly. */
@SpringBootTest
@ActiveProfiles("test")
@EmbeddedMongo
class AdminSeedComponentTest {

    @Autowired
    lateinit var users: UserService

    @Autowired
    lateinit var mongo: ReactiveMongoOperations

    @BeforeEach
    fun clean() {
        mongo.remove(Query(), UserDocument::class.java).block()
    }

    @Test
    fun `AC-02_4 empty database gets exactly one ADMIN from configuration`() {
        users.seedAdmin(" Root@Example.com ", "admin-pw-123").block()
        users.seedAdmin("root@example.com", "admin-pw-123").block()
        users.seedAdmin("second@example.com", "admin-pw-123").block()

        val stored = mongo.findAll(UserDocument::class.java).collectList().block().orEmpty()
        stored.size shouldBe 1
        stored.single().email shouldBe "root@example.com"
        stored.single().role shouldBe Role.ADMIN
        stored.single().passwordHash shouldStartWith "\$2a\$"
    }

    @Test
    fun `AC-02_4 blank credentials seed nothing`() {
        users.seedAdmin("", "").block()

        mongo.count(Query(), UserDocument::class.java).block() shouldBe 0
    }
}
