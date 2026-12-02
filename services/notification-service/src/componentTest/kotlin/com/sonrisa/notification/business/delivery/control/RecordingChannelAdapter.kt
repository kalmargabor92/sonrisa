package com.sonrisa.notification.business.delivery.control

import com.sonrisa.notification.business.channel.control.ChannelAdapter
import com.sonrisa.notification.business.channel.entity.DeliveryResult
import com.sonrisa.notification.business.channel.entity.OutboundMessage
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import reactor.core.publisher.Mono
import java.util.concurrent.CopyOnWriteArrayList

/** Test-only adapter (AC-07.2): registered like any other bean, no change to core code. */
class RecordingChannelAdapter : ChannelAdapter {

    override val type = "TEST"

    val sent = CopyOnWriteArrayList<OutboundMessage>()

    @Volatile
    var next: DeliveryResult = DeliveryResult.Sent

    override fun validate(settings: Map<String, String>): List<String> =
        if (settings.containsKey("target")) emptyList() else listOf("target is required")

    override fun mask(settings: Map<String, String>): Map<String, String> = settings.mapValues { "***" }

    override fun send(message: OutboundMessage): Mono<DeliveryResult> = Mono.fromSupplier<DeliveryResult> {
        sent += message
        next
    }

    @TestConfiguration
    class Config {
        @Bean
        fun recordingChannelAdapter() = RecordingChannelAdapter()
    }
}
