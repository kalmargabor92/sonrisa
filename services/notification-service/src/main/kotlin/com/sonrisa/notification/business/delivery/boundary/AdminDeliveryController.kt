package com.sonrisa.notification.business.delivery.boundary

import com.sonrisa.commons.web.PageQuery
import com.sonrisa.commons.web.PageResponse
import com.sonrisa.notification.business.delivery.control.DeliveryQueryService
import com.sonrisa.notification.business.delivery.entity.DeliveryFilter
import com.sonrisa.notification.business.delivery.entity.DeliveryStatus
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import reactor.core.publisher.Mono

/** US-27. Not secured yet: ADMIN-only access comes with the auth slice (ADR-005). */
@RestController
@RequestMapping("/api/admin/deliveries")
class AdminDeliveryController(private val deliveries: DeliveryQueryService) {

    @GetMapping
    fun list(
        @RequestParam status: DeliveryStatus?,
        @RequestParam channelType: String?,
        @RequestParam page: Int?,
        @RequestParam size: Int?,
    ): Mono<PageResponse<DeliveryResponse>> =
        deliveries.list(DeliveryFilter(status, channelType), PageQuery.of(page, size))
            .map { result -> result.map(DeliveryResponse::from) }
}
