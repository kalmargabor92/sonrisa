package com.sonrisa.alerting.business.match.control

import com.sonrisa.alerting.business.event.control.EventRepository
import com.sonrisa.alerting.business.event.entity.Event
import com.sonrisa.alerting.business.event.entity.EventAttributes
import com.sonrisa.alerting.business.event.entity.EventCategory
import com.sonrisa.alerting.business.event.entity.MatchState
import com.sonrisa.alerting.business.event.entity.Severity
import com.sonrisa.alerting.business.match.entity.MatchStatus
import com.sonrisa.alerting.business.rule.control.RuleRepository
import com.sonrisa.alerting.business.rule.entity.AlertRule
import com.sonrisa.alerting.business.rule.entity.EarthquakeCondition
import com.sonrisa.alerting.business.rule.entity.MarketCondition
import com.sonrisa.alerting.integration.mongodb.event.EventDocument
import com.sonrisa.alerting.integration.mongodb.match.MatchDocument
import com.sonrisa.alerting.integration.mongodb.rule.RuleDocument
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
import java.time.Duration
import java.time.Instant

/** The scheduler is off, so the test drives matching with explicit timestamps. */
@SpringBootTest(properties = ["alerting.matching.enabled=false"])
@EmbeddedMongo
class MatchServiceComponentTest {

    @Autowired
    lateinit var matching: MatchService

    @Autowired
    lateinit var events: EventRepository

    @Autowired
    lateinit var rules: RuleRepository

    @Autowired
    lateinit var matches: MatchRepository

    @Autowired
    lateinit var mongo: ReactiveMongoOperations

    private val ruleCreated = Instant.parse("2026-12-01T09:00:00Z")
    private val at1000 = Instant.parse("2026-12-01T10:00:00Z")

    @BeforeEach
    fun clean() {
        listOf(EventDocument::class.java, RuleDocument::class.java, MatchDocument::class.java)
            .forEach { mongo.remove(Query(), it).block() }
    }

    @Test
    fun `AC-20_1 matching rule with two channels records one NOTIFIED match`() {
        val rule = insert(quakeRule("u-1", channelIds = listOf("email-1", "slack-1")))
        val event = insert(quake("q-1", 6.4))

        val created = matching.matchEvent(event, at1000).collectList().block().orEmpty()

        created.map { it.ruleId to it.status } shouldBe listOf(rule.id to MatchStatus.NOTIFIED)
        // The two deliveries (one per channel) are not created yet: delivery creation is blocked by D-16.
    }

    @Test
    fun `AC-20_2 M5_9 creates no match`() {
        insert(quakeRule("u-1"))
        val event = insert(quake("q-1", 5.9))

        matching.matchEvent(event, at1000).collectList().block().orEmpty().shouldBeEmpty()
    }

    @Test
    fun `AC-20_4 each user gets only a match for their own rule`() {
        val rules = listOf("u-1", "u-2", "u-3").map { insert(quakeRule(it)) }
        insert(quakeRule("u-4", minMagnitude = 7.0))
        val event = insert(quake("q-1", 6.4))

        val created = matching.matchEvent(event, at1000).collectList().block().orEmpty()

        created.map { it.userId to it.ruleId } shouldContainExactlyInAnyOrder rules.map { it.userId to it.id }
    }

    @Test
    fun `AC-09_2 disabled rule creates no match`() {
        insert(quakeRule("u-1").copy(enabled = false))
        val event = insert(quake("q-1", 6.4))

        matching.matchEvent(event, at1000).collectList().block().orEmpty().shouldBeEmpty()
    }

    @Test
    fun `AC-15_3 re-evaluating the same event does not create a second match`() {
        insert(quakeRule("u-1"))
        val event = insert(quake("q-1", 6.4))

        matching.matchEvent(event, at1000).blockLast()
        val second = matching.matchEvent(event, at1000.plusSeconds(60)).collectList().block().orEmpty()

        second.shouldBeEmpty()
        matches.findByEventId(requireNotNull(event.id)).collectList().block().orEmpty().size shouldBe 1
    }

    @Test
    fun `AC-10_1 second match within the 30 min cooldown is suppressed`() {
        insert(marketRule("u-1"))
        matching.matchEvent(insert(btc("m-1")), at1000).blockLast()

        val later = matching.matchEvent(insert(btc("m-2")), at1000.plus(Duration.ofMinutes(20))).collectList().block().orEmpty()

        later.map { it.status } shouldBe listOf(MatchStatus.SUPPRESSED_COOLDOWN)
    }

    @Test
    fun `AC-10_2 match after the 30 min cooldown fires again`() {
        insert(marketRule("u-1"))
        matching.matchEvent(insert(btc("m-1")), at1000).blockLast()

        val later = matching.matchEvent(insert(btc("m-2")), at1000.plus(Duration.ofMinutes(31))).collectList().block().orEmpty()

        later.map { it.status } shouldBe listOf(MatchStatus.NOTIFIED)
    }

    @Test
    fun `AC-10_3 zero cooldown fires for every matching event`() {
        insert(quakeRule("u-1"))
        matching.matchEvent(insert(quake("q-1", 6.4)), at1000).blockLast()

        val next = matching.matchEvent(insert(quake("q-2", 6.5)), at1000.plusSeconds(1)).collectList().block().orEmpty()

        next.map { it.status } shouldBe listOf(MatchStatus.NOTIFIED)
    }

    @Test
    fun `matchPending processes PENDING events once and marks them DONE`() {
        insert(quakeRule("u-1"))
        insert(quake("q-1", 6.4))
        insert(quake("q-2", 5.0))

        matching.matchPending(at1000, batchSize = 10).block() shouldBe 2
        matching.matchPending(at1000, batchSize = 10).block() shouldBe 0

        mongo.findAll(EventDocument::class.java).map { it.matchState }.collectList().block().orEmpty() shouldBe
            listOf(MatchState.DONE, MatchState.DONE)
        mongo.count(Query(), MatchDocument::class.java).block() shouldBe 1
    }

    private fun insert(rule: AlertRule): AlertRule = requireNotNull(rules.insert(rule).block())

    private fun insert(event: Event): Event = requireNotNull(events.insert(event).block())

    private fun quakeRule(userId: String, minMagnitude: Double = 6.0, channelIds: List<String> = listOf("c-$userId")) = AlertRule(
        userId = userId,
        name = "quakes",
        condition = EarthquakeCondition(minMagnitude),
        channelIds = channelIds,
        createdAt = ruleCreated,
    )

    private fun marketRule(userId: String) = AlertRule(
        userId = userId,
        name = "btc moves",
        condition = MarketCondition("BTC", percentChange = 5.0, windowMinutes = 60),
        channelIds = listOf("c-$userId"),
        createdAt = ruleCreated,
    )

    private fun quake(externalId: String, magnitude: Double) = Event(
        source = "USGS",
        externalId = externalId,
        category = EventCategory.EARTHQUAKE,
        title = "M $magnitude",
        severity = Severity.HIGH,
        attributes = EventAttributes(magnitude = magnitude),
        occurredAt = at1000.minusSeconds(60),
        fetchedAt = at1000,
    )

    private fun btc(externalId: String) = Event(
        source = "MARKET_SIM",
        externalId = externalId,
        category = EventCategory.MARKET,
        title = "BTC +6%",
        severity = Severity.MEDIUM,
        attributes = EventAttributes(symbol = "BTC", windowMinutes = 60, changePct = 6.0),
        occurredAt = at1000.minusSeconds(60),
        fetchedAt = at1000,
    )
}
