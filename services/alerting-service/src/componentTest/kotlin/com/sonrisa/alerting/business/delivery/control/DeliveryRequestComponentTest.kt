package com.sonrisa.alerting.business.delivery.control

import com.sonrisa.alerting.T0
import com.sonrisa.alerting.business.channel.control.ChannelConfigRepository
import com.sonrisa.alerting.business.channel.entity.ChannelConfig
import com.sonrisa.alerting.business.event.control.EventRepository
import com.sonrisa.alerting.business.match.control.MatchService
import com.sonrisa.alerting.business.rule.control.RuleRepository
import com.sonrisa.alerting.emailChannel
import com.sonrisa.alerting.integration.mongodb.channel.ChannelConfigDocument
import com.sonrisa.alerting.integration.mongodb.delivery.DeliveryRequestDocument
import com.sonrisa.alerting.integration.mongodb.event.EventDocument
import com.sonrisa.alerting.integration.mongodb.match.MatchDocument
import com.sonrisa.alerting.integration.mongodb.rule.RuleDocument
import com.sonrisa.alerting.quake
import com.sonrisa.alerting.quakeRule
import com.sonrisa.commons.mongo.test.EmbeddedMongo
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.data.mongodb.core.ReactiveMongoOperations
import org.springframework.data.mongodb.core.query.Query
import org.springframework.test.context.ActiveProfiles

/** Matching → outbox (stage 5). Publishing is covered by `OutboxRelayComponentTest`. */
@SpringBootTest
@ActiveProfiles("test")
@EmbeddedMongo
class DeliveryRequestComponentTest {

    @Autowired
    lateinit var matching: MatchService

    @Autowired
    lateinit var events: EventRepository

    @Autowired
    lateinit var rules: RuleRepository

    @Autowired
    lateinit var channels: ChannelConfigRepository

    @Autowired
    lateinit var mongo: ReactiveMongoOperations

    @BeforeEach
    fun clean() {
        listOf(
            EventDocument::class.java,
            RuleDocument::class.java,
            MatchDocument::class.java,
            ChannelConfigDocument::class.java,
            DeliveryRequestDocument::class.java,
        ).forEach { mongo.remove(Query(), it).block() }
    }

    @Test
    fun `AC-20_1 matching rule with two channels creates one delivery request per channel`() {
        val email = insert(emailChannel("u-1", "t-1"))
        val second = insert(emailChannel("u-1", "t-2").copy(type = "SLACK", settings = mapOf("webhookUrl" to "https://hooks.example/x")))
        rules.insert(quakeRule("u-1", listOf(email, second))).block()

        matching.matchEvent(insertEvent("q-1", 6.4), T0).blockLast()

        val requests = stored()
        requests.map { it.channelConfigId to it.channelType } shouldContainExactlyInAnyOrder listOf(email to "EMAIL", second to "SLACK")
        requests.first { it.channelConfigId == email }.let {
            it.userId shouldBe "u-1"
            it.settings shouldBe mapOf("address" to "u-1@example.com")
            it.content.title shouldBe "M 6.4 - off the coast"
            it.unsubscribeUrl shouldBe "http://localhost:8080/unsubscribe/t-1"
            it.publishedAt shouldBe null
        }
    }

    @Test
    fun `AC-24_3 a disabled channel gets no delivery request, the user's other channel still does`() {
        val disabled = insert(emailChannel("u-1", "t-1", enabled = false))
        val active = insert(emailChannel("u-1", "t-2"))
        rules.insert(quakeRule("u-1", listOf(disabled, active))).block()

        matching.matchEvent(insertEvent("q-1", 6.4), T0).blockLast()

        stored().map { it.channelConfigId } shouldBe listOf(active)
    }

    @Test
    fun `a channel id of another user in a rule is ignored`() {
        val foreign = insert(emailChannel("u-2", "t-1"))
        rules.insert(quakeRule("u-1", listOf(foreign))).block()

        matching.matchEvent(insertEvent("q-1", 6.4), T0).blockLast()

        stored().shouldBeEmpty()
    }

    @Test
    fun `AC-21_1 re-matching the same event creates no second delivery request`() {
        val email = insert(emailChannel("u-1", "t-1"))
        rules.insert(quakeRule("u-1", listOf(email))).block()
        val event = insertEvent("q-1", 6.4)

        matching.matchEvent(event, T0).blockLast()
        matching.matchEvent(event, T0.plusSeconds(60)).blockLast()

        stored().size shouldBe 1
    }

    @Test
    fun `AC-21_2 two rules of the same user on the same channel give two delivery requests`() {
        val email = insert(emailChannel("u-1", "t-1"))
        rules.insert(quakeRule("u-1", listOf(email))).block()
        rules.insert(quakeRule("u-1", listOf(email), minMagnitude = 5.0).copy(name = "all quakes")).block()

        matching.matchEvent(insertEvent("q-1", 6.4), T0).blockLast()

        stored().map { it.ruleName } shouldContainExactlyInAnyOrder listOf("quakes", "all quakes")
    }

    private fun insert(channel: ChannelConfig): String = requireNotNull(channels.insert(channel).block()?.id)

    private fun insertEvent(externalId: String, magnitude: Double) = requireNotNull(events.insert(quake(externalId, magnitude)).block())

    private fun stored() = mongo.findAll(DeliveryRequestDocument::class.java).collectList().block().orEmpty()
}
