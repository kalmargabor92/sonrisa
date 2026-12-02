package com.sonrisa.alerting.integration.rabbitmq

import com.sonrisa.alerting.business.delivery.control.DeliveryRequestPublisher
import com.sonrisa.alerting.business.delivery.entity.DeliveryRequest
import com.sonrisa.commons.rabbit.DeliveryRequestMessage
import com.sonrisa.commons.rabbit.DeliveryTopology
import com.sonrisa.commons.rabbit.NotificationPayload
import org.springframework.amqp.core.AmqpAdmin
import org.springframework.amqp.core.Binding
import org.springframework.amqp.core.Queue
import org.springframework.amqp.rabbit.core.RabbitTemplate
import org.springframework.stereotype.Component
import reactor.core.publisher.Mono
import reactor.core.scheduler.Schedulers
import java.util.concurrent.ConcurrentHashMap

/**
 * Publishes with publisher confirms (`spring.rabbitmq.publisher-confirm-type=simple`) and waits for the ack, so the
 * outbox marks a request published only once the broker has it. Spring AMQP blocks, hence `boundedElastic`.
 * The queue of a channel type is declared before its first publish, so a request is never unroutable even if
 * notification-service hasn't started yet.
 */
@Component
class RabbitDeliveryRequestPublisher(
    private val rabbit: RabbitTemplate,
    private val admin: AmqpAdmin,
) : DeliveryRequestPublisher {

    private val declaredTypes = ConcurrentHashMap.newKeySet<String>()

    override fun publish(request: DeliveryRequest): Mono<Void> =
        Mono.fromRunnable<Void> {
            declare(request.channelType)
            rabbit.invoke { channel ->
                channel.convertAndSend(DeliveryTopology.EXCHANGE, request.channelType, request.toMessage())
                channel.waitForConfirmsOrDie(CONFIRM_TIMEOUT_MS)
            }
        }.subscribeOn(Schedulers.boundedElastic())

    private fun declare(channelType: String) {
        if (declaredTypes.add(channelType)) {
            admin.declareExchange(DeliveryTopology.exchange())
            DeliveryTopology.forChannelType(channelType).declarables.forEach { declarable ->
                when (declarable) {
                    is Queue -> admin.declareQueue(declarable)
                    is Binding -> admin.declareBinding(declarable)
                }
            }
        }
    }

    private fun DeliveryRequest.toMessage() = DeliveryRequestMessage(
        requestId = requireNotNull(id),
        eventId = eventId,
        ruleId = ruleId,
        ruleName = ruleName,
        userId = userId,
        channelConfigId = channelConfigId,
        channelType = channelType,
        settings = settings,
        unsubscribeUrl = unsubscribeUrl,
        notification = NotificationPayload(
            category = content.category.name,
            title = content.title,
            summary = content.summary,
            url = content.url,
            severity = content.severity.name,
            occurredAt = content.occurredAt,
            latitude = content.location?.latitude,
            longitude = content.location?.longitude,
        ),
    )

    private companion object {
        const val CONFIRM_TIMEOUT_MS = 5_000L
    }
}
