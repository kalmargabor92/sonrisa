package com.sonrisa.alerting.business.channel.boundary

import com.sonrisa.alerting.business.channel.control.ChannelConfigRepository
import com.sonrisa.alerting.business.channel.entity.DisabledReason
import com.sonrisa.alerting.clientAs
import com.sonrisa.alerting.emailChannel
import com.sonrisa.alerting.integration.mongodb.channel.ChannelConfigDocument
import com.sonrisa.commons.mongo.test.EmbeddedMongo
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.ApplicationContext
import org.springframework.data.mongodb.core.ReactiveMongoOperations
import org.springframework.data.mongodb.core.query.Query
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.reactive.server.WebTestClient
import org.springframework.test.web.reactive.server.expectBody

/** The link is public: the client sends no credentials. That no new deliveries are created is in `DeliveryRequestComponentTest`. */
@SpringBootTest
@ActiveProfiles("test")
@EmbeddedMongo
class UnsubscribeComponentTest {

    @Autowired
    lateinit var context: ApplicationContext

    @Autowired
    lateinit var channels: ChannelConfigRepository

    @Autowired
    lateinit var mongo: ReactiveMongoOperations

    private val client: WebTestClient by lazy { clientAs(context, role = null) }

    @BeforeEach
    fun clean() {
        mongo.remove(Query(), ChannelConfigDocument::class.java).block()
    }

    @Test
    fun `AC-24_3 opening the link disables only that channel and shows a confirmation`() {
        val target = insert("token-1")
        val other = insert("token-2")

        open("token-1") shouldBe UnsubscribeController.CONFIRMATION

        stored(target).enabled shouldBe false
        stored(target).disabledReason shouldBe DisabledReason.UNSUBSCRIBED
        stored(other).enabled shouldBe true
    }

    @Test
    fun `AC-24_4 opening the link a second time changes nothing and shows the same confirmation`() {
        val target = insert("token-1")
        open("token-1")

        open("token-1") shouldBe UnsubscribeController.CONFIRMATION
        stored(target).enabled shouldBe false
        stored(target).disabledReason shouldBe DisabledReason.UNSUBSCRIBED
    }

    @Test
    fun `AC-24_5 unknown token changes nothing and shows a neutral message`() {
        val channel = insert("token-1")

        open("token-1x") shouldBe UnsubscribeController.NEUTRAL
        stored(channel).enabled shouldBe true
    }

    private fun insert(token: String): String = requireNotNull(channels.insert(emailChannel("u-1", token)).block()?.id)

    private fun stored(id: String) = requireNotNull(mongo.findById(id, ChannelConfigDocument::class.java).block())

    private fun open(token: String): String? =
        client.get().uri("/unsubscribe/$token").exchange().expectStatus().isOk.expectBody<String>().returnResult().responseBody
}
