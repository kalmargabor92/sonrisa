package com.sonrisa.notification.integration.rabbitmq

import com.sonrisa.commons.rabbit.DeliveryTopology
import com.sonrisa.notification.business.channel.control.ChannelRegistry
import org.springframework.amqp.core.Declarables
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

/** One queue per registered adapter type (ADR-008 §8), so a new adapter gets its queue without touching this code. */
@Configuration
class DeliveryQueueConfiguration {

    @Bean
    fun deliveryQueues(registry: ChannelRegistry): Declarables =
        Declarables(registry.types.flatMap { DeliveryTopology.forChannelType(it).declarables })

    /** Read by `DeliveryRequestListener` through SpEL. */
    @Bean
    fun deliveryQueueNames(registry: ChannelRegistry): Array<String> =
        registry.types.map(DeliveryTopology::queueName).sorted().toTypedArray()
}
