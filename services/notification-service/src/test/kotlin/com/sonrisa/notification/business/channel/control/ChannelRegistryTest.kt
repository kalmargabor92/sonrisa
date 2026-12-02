package com.sonrisa.notification.business.channel.control

import com.sonrisa.notification.business.channel.entity.DeliveryResult
import com.sonrisa.notification.business.channel.entity.OutboundMessage
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import reactor.core.publisher.Mono

class ChannelRegistryTest {

    private class Fake(override val type: String) : ChannelAdapter {
        override fun validate(settings: Map<String, String>): List<String> = emptyList()
        override fun mask(settings: Map<String, String>): Map<String, String> = settings
        override fun send(message: OutboundMessage): Mono<DeliveryResult> = Mono.just(DeliveryResult.Sent)
    }

    @Test
    fun `AC-07_1 adapters are found by type without a central list`() {
        val registry = ChannelRegistry(listOf(Fake("EMAIL"), Fake("WEBHOOK")))

        registry.types shouldBe setOf("EMAIL", "WEBHOOK")
        registry.find("WEBHOOK")?.type shouldBe "WEBHOOK"
    }

    @Test
    fun `AC-07_7 unknown type is not found`() {
        ChannelRegistry(listOf(Fake("EMAIL"))).find("FCM") shouldBe null
    }

    @Test
    fun `two adapters for the same type fail at startup`() {
        shouldThrow<IllegalArgumentException> { ChannelRegistry(listOf(Fake("EMAIL"), Fake("EMAIL"))) }
    }
}
