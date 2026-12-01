package com.sonrisa.notification.business.delivery.control

import com.sonrisa.commons.web.PageQuery
import com.sonrisa.commons.web.PageResponse
import com.sonrisa.notification.business.delivery.entity.Delivery
import com.sonrisa.notification.business.delivery.entity.DeliveryFilter
import org.springframework.stereotype.Service
import reactor.core.publisher.Mono

@Service
class DeliveryQueryService(private val deliveries: DeliveryRepository) {

    /** Admin delivery log, newest first (US-27). */
    fun list(filter: DeliveryFilter, page: PageQuery): Mono<PageResponse<Delivery>> =
        deliveries.findPage(filter, page)
}
