package com.sonrisa.alerting.integration.security

import com.sonrisa.alerting.business.user.control.UserRepository
import com.sonrisa.alerting.business.user.entity.Role
import com.sonrisa.alerting.business.user.entity.User
import com.sonrisa.alerting.integration.mongodb.user.UserDocument
import com.sonrisa.commons.mongo.test.EmbeddedMongo
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.data.mongodb.core.ReactiveMongoOperations
import org.springframework.data.mongodb.core.query.Query
import org.springframework.http.MediaType
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.reactive.server.WebTestClient
import java.time.Instant

/** Real HTTP Basic against users stored in MongoDB (no mock users). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@AutoConfigureWebTestClient
@EmbeddedMongo
class SecurityComponentTest {

    @Autowired
    lateinit var client: WebTestClient

    @Autowired
    lateinit var users: UserRepository

    @Autowired
    lateinit var encoder: PasswordEncoder

    @Autowired
    lateinit var mongo: ReactiveMongoOperations

    @BeforeEach
    fun seed() {
        mongo.remove(Query(), UserDocument::class.java).block()
        user("anna@example.com", Role.USER)
        user("root@example.com", Role.ADMIN)
    }

    @Test
    fun `AC-01_1 registered user with the right password is authenticated with the USER role`() {
        client.get().uri("/api/auth/me").headers { it.setBasicAuth("anna@example.com", PASSWORD) }.exchange()
            .expectStatus().isOk
            .expectBody().jsonPath("$.email").isEqualTo("anna@example.com").jsonPath("$.role").isEqualTo("USER")
    }

    @Test
    fun `AC-01_2 wrong password and unknown email give the same 401 without details`() {
        val wrongPassword = client.get().uri("/api/auth/me").headers { it.setBasicAuth("anna@example.com", "wrong-pw") }.exchange()
        val unknownEmail = client.get().uri("/api/auth/me").headers { it.setBasicAuth("nobody@example.com", PASSWORD) }.exchange()

        wrongPassword.expectStatus().isUnauthorized.expectHeader().doesNotExist("WWW-Authenticate").expectBody().isEmpty
        unknownEmail.expectStatus().isUnauthorized.expectBody().isEmpty
    }

    @Test
    fun `AC-01_3 unauthenticated calls to admin and user endpoints get 401`() {
        (ADMIN_PATHS + "/api/auth/me").forEach { path ->
            client.get().uri(path).exchange().expectStatus().isUnauthorized
        }
    }

    @Test
    fun `AC-02_1 USER gets 403 on admin endpoints`() {
        ADMIN_PATHS.forEach { path ->
            client.get().uri(path).headers { it.setBasicAuth("anna@example.com", PASSWORD) }.exchange().expectStatus().isForbidden
        }
    }

    @Test
    fun `AC-02_2 ADMIN can open the admin endpoints`() {
        ADMIN_PATHS.forEach { path ->
            client.get().uri(path).headers { it.setBasicAuth("root@example.com", PASSWORD) }.exchange().expectStatus().isOk
        }
    }

    @Test
    fun `AC-14_3 USER cannot inject a simulated event`() {
        client.post().uri("/api/admin/simulator/events")
            .headers { it.setBasicAuth("anna@example.com", PASSWORD) }
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue("""{"category": "EARTHQUAKE", "title": "M 7.1", "magnitude": 7.1}""")
            .exchange()
            .expectStatus().isForbidden
    }

    @Test
    fun `registration and unsubscribe links stay public`() {
        client.post().uri("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
            .bodyValue("""{"email": "new@example.com", "password": "s3cret-pw"}""")
            .exchange().expectStatus().isCreated
        client.get().uri("/unsubscribe/unknown-token").exchange().expectStatus().isOk
    }

    private fun user(email: String, role: Role) {
        val hash = requireNotNull(encoder.encode(PASSWORD))
        users.insertIfAbsent(User(email = email, passwordHash = hash, role = role, createdAt = Instant.parse("2026-12-01T00:00:00Z"))).block()
    }

    private companion object {
        const val PASSWORD = "Secret123!"
        val ADMIN_PATHS = listOf("/api/admin/users", "/api/admin/events", "/api/admin/rules", "/api/admin/sources")
    }
}
