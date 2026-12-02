package com.sonrisa.alerting.business.user.boundary

import com.sonrisa.alerting.business.channel.control.ChannelConfigRepository
import com.sonrisa.alerting.business.channel.entity.ChannelConfig
import com.sonrisa.alerting.business.rule.control.RuleRepository
import com.sonrisa.alerting.business.rule.entity.AlertRule
import com.sonrisa.alerting.business.rule.entity.EarthquakeCondition
import com.sonrisa.alerting.business.user.control.UserRepository
import com.sonrisa.alerting.business.user.entity.Role
import com.sonrisa.alerting.business.user.entity.User
import com.sonrisa.alerting.integration.mongodb.channel.ChannelConfigDocument
import com.sonrisa.alerting.integration.mongodb.rule.RuleDocument
import com.sonrisa.alerting.integration.mongodb.user.UserDocument
import com.sonrisa.commons.mongo.test.EmbeddedMongo
import com.sonrisa.commons.web.PageResponse
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import com.sonrisa.alerting.clientAs
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.ApplicationContext
import org.springframework.test.context.ActiveProfiles
import org.springframework.data.mongodb.core.ReactiveMongoOperations
import org.springframework.data.mongodb.core.query.Query
import org.springframework.http.HttpStatus
import org.springframework.test.web.reactive.server.WebTestClient
import org.springframework.test.web.reactive.server.expectBody
import java.time.Instant

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@EmbeddedMongo
class AdminUsersComponentTest {

    @Autowired
    lateinit var context: ApplicationContext

    private val client: WebTestClient by lazy { clientAs(context) }

    @Autowired
    lateinit var users: UserRepository

    @Autowired
    lateinit var rules: RuleRepository

    @Autowired
    lateinit var channels: ChannelConfigRepository

    @Autowired
    lateinit var mongo: ReactiveMongoOperations

    private val base = Instant.parse("2026-12-01T00:00:00Z")

    @BeforeEach
    fun clean() {
        listOf(UserDocument::class.java, RuleDocument::class.java, ChannelConfigDocument::class.java)
            .forEach { mongo.remove(Query(), it).block() }
    }

    @Test
    fun `AC-28_1 list shows email, role, created date, rule count and channel count for 5 users`() {
        val created = (1..5).map { user("user$it@example.com", minutes = it.toLong()) }
        val first = requireNotNull(created.first().id)
        channel(first, "EMAIL")
        channel(first, "SLACK")
        rule(first, listOf("c-1"))

        val page = requireNotNull(
            client.get().uri("/api/admin/users").exchange()
                .expectStatus().isOk
                .expectBody<PageResponse<UserSummaryResponse>>().returnResult().responseBody,
        )

        page.total shouldBe 5
        page.items.map { it.email } shouldContainExactly (1..5).map { "user$it@example.com" }
        page.items.first().let {
            it.role shouldBe Role.USER
            it.createdAt shouldBe base.plusSeconds(60)
            it.ruleCount shouldBe 1
            it.channelCount shouldBe 2
        }
        page.items.drop(1).all { it.ruleCount == 0L && it.channelCount == 0L } shouldBe true
    }

    @Test
    fun `AC-28_2 detail lists the user's rules with category, condition, enabled and channels`() {
        val id = requireNotNull(user("bob@example.com").id)
        val email = channel(id, "EMAIL")
        rule(id, listOf(email))
        rule(requireNotNull(user("other@example.com").id), listOf("x"))

        client.get().uri("/api/admin/users/$id").exchange()
            .expectStatus().isOk
            .expectBody()
            .jsonPath("$.email").isEqualTo("bob@example.com")
            .jsonPath("$.rules.length()").isEqualTo(1)
            .jsonPath("$.rules[0].category").isEqualTo("EARTHQUAKE")
            .jsonPath("$.rules[0].condition.minMagnitude").isEqualTo(6.0)
            .jsonPath("$.rules[0].enabled").isEqualTo(true)
            .jsonPath("$.rules[0].channelIds[0]").isEqualTo(email)
            .jsonPath("$.channels[0].type").isEqualTo("EMAIL")
            .jsonPath("$.channels[0].settings").doesNotExist()
            .jsonPath("$.passwordHash").doesNotExist()
    }

    @Test
    fun `unknown user id returns 404`() {
        client.get().uri("/api/admin/users/000000000000000000000000").exchange().expectStatus().isNotFound
    }

    @Test
    fun `AC-28_3 admin user endpoints offer no create, edit or delete`() {
        val id = requireNotNull(user("bob@example.com").id)

        client.post().uri("/api/admin/users").exchange().expectStatus().isEqualTo(HttpStatus.METHOD_NOT_ALLOWED)
        client.put().uri("/api/admin/users/$id").exchange().expectStatus().isEqualTo(HttpStatus.METHOD_NOT_ALLOWED)
        client.delete().uri("/api/admin/users/$id").exchange().expectStatus().isEqualTo(HttpStatus.METHOD_NOT_ALLOWED)
    }

    private fun user(email: String, minutes: Long = 0) = requireNotNull(
        users.insertIfAbsent(User(email = email, passwordHash = "hash", role = Role.USER, createdAt = base.plusSeconds(minutes * 60))).block(),
    )

    private fun channel(userId: String, type: String): String = requireNotNull(
        channels.insert(
            ChannelConfig(
                userId = userId,
                type = type,
                name = "$type channel",
                settings = mapOf("address" to "secret@example.com"),
                unsubscribeToken = "$userId-$type",
                createdAt = base,
            ),
        ).block()?.id,
    )

    private fun rule(userId: String, channelIds: List<String>) = rules.insert(
        AlertRule(userId = userId, name = "quakes", condition = EarthquakeCondition(6.0), channelIds = channelIds, createdAt = base),
    ).block()
}
