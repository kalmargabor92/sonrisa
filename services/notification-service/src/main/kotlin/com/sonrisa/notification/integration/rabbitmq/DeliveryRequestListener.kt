package com.sonrisa.notification.integration.rabbitmq

import com.sonrisa.commons.rabbit.DeliveryRequestMessage
import com.sonrisa.notification.business.channel.entity.Notification
import com.sonrisa.notification.business.channel.entity.OutboundMessage
import com.sonrisa.notification.business.channel.entity.Recipient
import com.sonrisa.notification.business.delivery.control.DeliveryService
import com.sonrisa.notification.business.delivery.entity.Delivery
import org.slf4j.LoggerFactory
import org.springframework.amqp.rabbit.annotation.RabbitListener
import org.springframework.stereotype.Component
import java.time.Clock

/**
 * Consumes delivery requests (D-16, full message). Spring AMQP listeners run on their own threads, not on Netty, so
 * `block()` is fine and gives back-pressure: the message is acked only after the result is stored. If storing fails,
 * the listener retries (`spring.rabbitmq.listener.simple.retry.*`) and then dead-letters to `deliveries.dlq`.
 */
@Component
class DeliveryRequestListener(private val dispatcher: DeliveryService, private val clock: Clock) {

    @RabbitListener(queues = ["#{@deliveryQueueNames}"])
    fun onRequest(request: DeliveryRequestMessage) {
        val delivery = dispatcher.accept(request.toDelivery()).block()
        log.info("Delivery {} for request {}: {}", delivery?.id, request.requestId, delivery?.status)
    }

    private fun DeliveryRequestMessage.toDelivery() = Delivery(
        eventId = eventId,
        ruleId = ruleId,
        userId = userId,
        channelConfigId = channelConfigId,
        channelType = channelType,
        message = OutboundMessage(
            recipient = Recipient(userId = userId, channelConfigId = channelConfigId, type = channelType, settings = settings),
            notification = Notification(
                category = notification.category,
                title = notification.title,
                summary = notification.summary,
                url = notification.url,
                severity = notification.severity,
                occurredAt = notification.occurredAt,
                latitude = notification.latitude,
                longitude = notification.longitude,
                ruleName = ruleName,
                unsubscribeUrl = unsubscribeUrl,
            ),
        ),
        createdAt = clock.instant(),
    )

    private companion object {
        val log = LoggerFactory.getLogger(DeliveryRequestListener::class.java)
    }
}
