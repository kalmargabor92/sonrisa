package com.sonrisa.notification.integration.channel.console

import com.sonrisa.notification.business.channel.control.ChannelAdapter
import com.sonrisa.notification.business.channel.entity.DeliveryResult
import com.sonrisa.notification.business.channel.entity.OutboundMessage
import org.slf4j.LoggerFactory
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.stereotype.Component
import reactor.core.publisher.Mono

/** Log-only channel (ADR-008 §6): the "one class + one config entry" proof. Off unless `alerting.channels.console.enabled=true`. */
@Component
@ConditionalOnProperty(name = ["alerting.channels.console.enabled"], havingValue = "true")
class ConsoleChannelAdapter : ChannelAdapter {

    override val type = "CONSOLE"

    override fun validate(settings: Map<String, String>): List<String> = emptyList()

    override fun mask(settings: Map<String, String>): Map<String, String> = settings

    override fun send(message: OutboundMessage): Mono<DeliveryResult> = Mono.fromSupplier<DeliveryResult> {
        log.info("ALERT for user {}: [{}] {}", message.recipient.userId, message.notification.category, message.notification.title)
        DeliveryResult.Sent
    }

    private companion object {
        val log = LoggerFactory.getLogger(ConsoleChannelAdapter::class.java)
    }
}
