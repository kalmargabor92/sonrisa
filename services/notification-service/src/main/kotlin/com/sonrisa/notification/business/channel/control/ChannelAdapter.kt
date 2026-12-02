package com.sonrisa.notification.business.channel.control

import com.sonrisa.notification.business.channel.entity.DeliveryResult
import com.sonrisa.notification.business.channel.entity.OutboundMessage
import reactor.core.publisher.Mono

/**
 * One output channel (ADR-008). Adding a channel = one implementation (a Spring bean) + one config entry
 * `alerting.channels.<type>.enabled` (AC-07.1). Implementations know nothing about RabbitMQ.
 */
interface ChannelAdapter {

    /** Upper-case channel type, e.g. `EMAIL`; also the routing key and the queue suffix. */
    val type: String

    /** Field errors for [settings]; empty if valid (AC-07.3). */
    fun validate(settings: Map<String, String>): List<String>

    /** Settings safe to show in admin views and logs (US-31). */
    fun mask(settings: Map<String, String>): Map<String, String>

    /** Never throws and never emits an error: every failure is a [DeliveryResult] (AC-07.5). */
    fun send(message: OutboundMessage): Mono<DeliveryResult>
}
