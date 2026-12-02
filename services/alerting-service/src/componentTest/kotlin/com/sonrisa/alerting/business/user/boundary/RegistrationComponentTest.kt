package com.sonrisa.alerting.business.user.boundary

import com.sonrisa.alerting.business.user.entity.Role
import com.sonrisa.alerting.integration.mongodb.user.UserDocument
import com.sonrisa.commons.mongo.test.EmbeddedMongo
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldStartWith
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.ActiveProfiles
import org.springframework.data.mongodb.core.ReactiveMongoOperations
import org.springframework.data.mongodb.core.query.Query
import org.springframework.http.MediaType
import org.springframework.test.web.reactive.server.WebTestClient
import org.springframework.test.web.reactive.server.expectBody

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@AutoConfigureWebTestClient
@EmbeddedMongo
class RegistrationComponentTest {

    @Autowired
    lateinit var client: WebTestClient

    @Autowired
    lateinit var mongo: ReactiveMongoOperations

    @BeforeEach
    fun clean() {
        mongo.remove(Query(), UserDocument::class.java).block()
    }

    @Test
    fun `AC-03_1 valid registration creates a USER account with a bcrypt hash`() {
        val user = register("""{"email": "bob@example.com", "password": "s3cret-pw"}""")
            .expectStatus().isCreated
            .expectBody<UserResponse>().returnResult().responseBody

        user?.email shouldBe "bob@example.com"
        user?.role shouldBe Role.USER
        val stored = requireNotNull(mongo.findAll(UserDocument::class.java).blockFirst())
        stored.passwordHash shouldNotBe "s3cret-pw"
        stored.passwordHash shouldStartWith "\$2a\$"
    }

    @Test
    fun `AC-03_1 response does not expose the password hash`() {
        register("""{"email": "bob@example.com", "password": "s3cret-pw"}""")
            .expectStatus().isCreated
            .expectBody().jsonPath("$.passwordHash").doesNotExist()
    }

    @Test
    fun `AC-03_2 second registration with the same email is rejected with 409, case-insensitively`() {
        register("""{"email": "bob@example.com", "password": "s3cret-pw"}""").expectStatus().isCreated
        register("""{"email": " Bob@Example.com ", "password": "other-pw-1"}""").expectStatus().isEqualTo(409)

        mongo.count(Query(), UserDocument::class.java).block() shouldBe 1
    }

    @Test
    fun `AC-03_3 requested ADMIN role is ignored`() {
        register("""{"email": "eve@example.com", "password": "s3cret-pw", "role": "ADMIN"}""")
            .expectStatus().isCreated
            .expectBody().jsonPath("$.role").isEqualTo("USER")
    }

    @Test
    fun `AC-03_1 password shorter than 8 characters or an invalid email is rejected with 400`() {
        register("""{"email": "bob@example.com", "password": "1234567"}""").expectStatus().isBadRequest
        register("""{"email": "not-an-email", "password": "s3cret-pw"}""").expectStatus().isBadRequest
        register("""{"password": "s3cret-pw"}""").expectStatus().isBadRequest

        mongo.count(Query(), UserDocument::class.java).block() shouldBe 0
    }

    private fun register(json: String) =
        client.post().uri("/api/auth/register").contentType(MediaType.APPLICATION_JSON).bodyValue(json).exchange()
}
