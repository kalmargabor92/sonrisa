package com.sonrisa.notification.business.delivery.control

import com.sonrisa.commons.mongo.test.EmbeddedMongo
import com.sonrisa.notification.business.channel.entity.DeliveryResult
import com.sonrisa.notification.business.delivery.entity.Delivery
import com.sonrisa.notification.business.delivery.entity.DeliveryStatus
import com.sonrisa.notification.integration.mongodb.delivery.DeliveryDocument
import com.sonrisa.notification.outboundMessage
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.data.mongodb.core.ReactiveMongoOperations
import org.springframework.data.mongodb.core.query.Query
import org.springframework.test.context.ActiveProfiles
import java.time.Instant

@SpringBootTest
@ActiveProfiles("test")
@EmbeddedMongo
@Import(RecordingChannelAdapter.Config::class)
class DeliveryServiceComponentTest {

    @Autowired
    lateinit var dispatcher: DeliveryService

    @Autowired
    lateinit var adapter: RecordingChannelAdapter

    @Autowired
    lateinit var repository: DeliveryRepository

    @Autowired
    lateinit var mongo: ReactiveMongoOperations

    @BeforeEach
    fun clean() {
        mongo.remove(Query(), DeliveryDocument::class.java).block()
        adapter.sent.clear()
        adapter.next = DeliveryResult.Sent
    }

    @Test
    fun `AC-07_2 test adapter is called and the delivery is recorded like any other channel`() {
        val delivery = accept(candidate())

        adapter.sent.map { it.notification.title } shouldBe listOf("M 7.1 - off the coast")
        delivery.channelType shouldBe "TEST"
        delivery.status shouldBe DeliveryStatus.SENT
    }

    @Test
    fun `AC-22_1 delivery is stored with event, rule, channel, user and creation time`() {
        adapter.next = DeliveryResult.TemporaryFailure("later")
        val stored = requireNotNull(repository.findById(requireNotNull(accept(candidate()).id)).block())

        stored.eventId shouldBe "event-1"
        stored.ruleId shouldBe "rule-1"
        stored.channelConfigId shouldBe "channel-TEST"
        stored.userId shouldBe "user-1"
        stored.createdAt shouldBe CREATED
    }

    @Test
    fun `AC-22_2 accepted message becomes SENT with send time and one attempt`() {
        val delivery = accept(candidate())

        delivery.status shouldBe DeliveryStatus.SENT
        delivery.sentAt shouldNotBe null
        delivery.attempts shouldBe 1
    }

    @Test
    fun `AC-22_3 rejected message becomes FAILED with attempts and a truncated error without secrets`() {
        adapter.next = DeliveryResult.PermanentFailure("rejected https://secret.example/hook " + "x".repeat(1000))

        val delivery = accept(candidate(settings = mapOf("target" to "https://secret.example/hook")))

        delivery.status shouldBe DeliveryStatus.FAILED
        delivery.attempts shouldBe 1
        val error = requireNotNull(delivery.lastError)
        error.length shouldBe ErrorText.MAX_LENGTH
        error shouldNotContain "secret.example"
        error shouldContain "***"
    }

    @Test
    fun `AC-21_1 the same request twice creates one delivery and sends once`() {
        accept(candidate())
        val second = accept(candidate())

        adapter.sent.size shouldBe 1
        second.attempts shouldBe 1
        mongo.count(Query(), DeliveryDocument::class.java).block() shouldBe 1
    }

    @Test
    fun `AC-07_3 invalid settings fail permanently without calling the adapter`() {
        val delivery = accept(candidate(settings = emptyMap()))

        adapter.sent.size shouldBe 0
        delivery.status shouldBe DeliveryStatus.FAILED
        delivery.lastError shouldBe "invalid channel settings: target is required"
    }

    @Test
    fun `AC-07_7 unknown channel type fails with unsupported channel type`() {
        val delivery = accept(candidate(type = "FCM"))

        delivery.status shouldBe DeliveryStatus.FAILED
        delivery.lastError shouldBe "unsupported channel type: FCM"
    }

    @Test
    fun `AC-29_1 resend of a FAILED delivery sends again and updates attempts`() {
        adapter.next = DeliveryResult.TemporaryFailure("timeout")
        val failed = accept(candidate())

        adapter.next = DeliveryResult.Sent
        val result = dispatcher.resend(requireNotNull(failed.id)).block()

        val delivery = (result as Resend.Done).delivery
        delivery.status shouldBe DeliveryStatus.SENT
        delivery.attempts shouldBe 2
        adapter.sent.size shouldBe 2
    }

    @Test
    fun `AC-29_1 resend that fails again stays FAILED with the new error`() {
        adapter.next = DeliveryResult.TemporaryFailure("timeout")
        val failed = accept(candidate())

        adapter.next = DeliveryResult.PermanentFailure("mailbox gone")
        val delivery = (dispatcher.resend(requireNotNull(failed.id)).block() as Resend.Done).delivery

        delivery.status shouldBe DeliveryStatus.FAILED
        delivery.attempts shouldBe 2
        delivery.lastError shouldBe "mailbox gone"
    }

    @Test
    fun `AC-29_2 SENT delivery is not resent`() {
        val sent = accept(candidate())

        dispatcher.resend(requireNotNull(sent.id)).block() shouldBe Resend.NotFailed
        adapter.sent.size shouldBe 1
    }

    private fun accept(delivery: Delivery) = requireNotNull(dispatcher.accept(delivery).block())

    private fun candidate(type: String = "TEST", settings: Map<String, String> = mapOf("target" to "t-1")) = Delivery(
        eventId = "event-1",
        ruleId = "rule-1",
        userId = "user-1",
        channelConfigId = "channel-TEST",
        channelType = type,
        message = outboundMessage(type, settings = settings, channelConfigId = "channel-TEST"),
        createdAt = CREATED,
    )

    private companion object {
        val CREATED: Instant = Instant.parse("2026-12-01T10:00:30Z")
    }
}
