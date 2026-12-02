package com.sonrisa.alerting.business.delivery.control

import com.sonrisa.alerting.business.delivery.entity.DeliveryRequest
import reactor.core.publisher.Mono

/** Port to the broker; the RabbitMQ implementation lives in `integration.rabbitmq`. Completes once the broker confirmed. */
fun interface DeliveryRequestPublisher {
    fun publish(request: DeliveryRequest): Mono<Void>
}
