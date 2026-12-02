package com.sonrisa.notification.business.delivery.boundary

import com.sonrisa.commons.web.PageQuery
import com.sonrisa.commons.web.PageResponse
import com.sonrisa.notification.business.delivery.control.DeliveryQueryService
import com.sonrisa.notification.business.delivery.control.DeliveryService
import com.sonrisa.notification.business.delivery.control.Resend
import com.sonrisa.notification.business.delivery.entity.DeliveryFilter
import com.sonrisa.notification.business.delivery.entity.DeliveryStatus
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.server.ResponseStatusException
import reactor.core.publisher.Mono

/** US-27 delivery log and US-29 resend. ADMIN only (`integration.security`, ADR-005). */
@RestController
@RequestMapping("/api/admin/deliveries")
class AdminDeliveryController(
    private val deliveries: DeliveryQueryService,
    private val dispatcher: DeliveryService,
) {

    @GetMapping
    fun list(
        @RequestParam status: DeliveryStatus?,
        @RequestParam channelType: String?,
        @RequestParam page: Int?,
        @RequestParam size: Int?,
    ): Mono<PageResponse<DeliveryResponse>> =
        deliveries.list(DeliveryFilter(status, channelType), PageQuery.of(page, size))
            .map { result -> result.map(DeliveryResponse::from) }

    /** AC-29.1: one new attempt; the response shows `SENT` or `FAILED` with the new attempt count. `409` unless `FAILED` (AC-29.2). */
    @PostMapping("/{id}/resend")
    fun resend(@PathVariable id: String): Mono<DeliveryResponse> =
        dispatcher.resend(id).map { result ->
            when (result) {
                is Resend.Done -> DeliveryResponse.from(result.delivery)
                Resend.NotFound -> throw ResponseStatusException(HttpStatus.NOT_FOUND, "delivery not found")
                Resend.NotFailed -> throw ResponseStatusException(HttpStatus.CONFLICT, "only FAILED deliveries can be resent")
            }
        }
}
