package com.sonrisa.commons.rabbit

import org.springframework.amqp.core.Binding
import org.springframework.amqp.core.BindingBuilder
import org.springframework.amqp.core.Declarables
import org.springframework.amqp.core.DirectExchange
import org.springframework.amqp.core.FanoutExchange
import org.springframework.amqp.core.Queue
import org.springframework.amqp.core.QueueBuilder

/**
 * RabbitMQ topology for delivery requests (ADR-010 §3). Both services declare the same definitions from here, so the
 * queue arguments can't drift apart: the producer declares the queue of a type before its first publish (a message is
 * never dropped as unroutable), the consumer declares the queues of its registered adapters.
 * Retry wait queues (ADR-010) come with the reliability slice.
 */
object DeliveryTopology {

    const val EXCHANGE = "alerting.deliveries"
    const val DEAD_LETTER_EXCHANGE = "alerting.deliveries.dlx"
    const val DEAD_LETTER_QUEUE = "deliveries.dlq"

    /** Routing key = channel type, e.g. `EMAIL`. */
    fun queueName(channelType: String) = "deliveries.${channelType.lowercase()}"

    fun exchange() = DirectExchange(EXCHANGE, true, false)

    fun queue(channelType: String): Queue =
        QueueBuilder.durable(queueName(channelType)).deadLetterExchange(DEAD_LETTER_EXCHANGE).build()

    fun binding(channelType: String): Binding = BindingBuilder.bind(queue(channelType)).to(exchange()).with(channelType)

    /** Exchange plus dead-letter exchange and queue for rejected (poison) messages. */
    fun base(): Declarables {
        val dlx = FanoutExchange(DEAD_LETTER_EXCHANGE, true, false)
        val dlq = QueueBuilder.durable(DEAD_LETTER_QUEUE).build()
        return Declarables(exchange(), dlx, dlq, BindingBuilder.bind(dlq).to(dlx))
    }

    fun forChannelType(channelType: String) = Declarables(queue(channelType), binding(channelType))
}
