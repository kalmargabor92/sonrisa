package com.sonrisa.alerting.business.source.boundary

import com.sonrisa.alerting.business.source.control.SourceHealth
import com.sonrisa.alerting.business.source.control.SourceHealthService
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import reactor.core.publisher.Flux
import java.time.Clock
import java.time.Instant

data class SourceHealthResponse(
    val name: String,
    val enabled: Boolean,
    val pollIntervalSeconds: Long?,
    val lastSuccessAt: Instant?,
    val lastErrorAt: Instant?,
    val lastError: String?,
    val consecutiveErrors: Int,
    val healthy: Boolean,
    val eventsLast24h: Long,
) {
    companion object {
        fun from(health: SourceHealth) = with(health.state) {
            SourceHealthResponse(
                name = name,
                enabled = enabled,
                pollIntervalSeconds = pollIntervalSeconds,
                lastSuccessAt = lastSuccessAt,
                lastErrorAt = lastErrorAt,
                lastError = lastError,
                consecutiveErrors = consecutiveErrors,
                healthy = healthy,
                eventsLast24h = health.eventsLast24h,
            )
        }
    }
}

/** US-25 source health, ADMIN only. */
@RestController
@RequestMapping("/api/admin/sources")
class AdminSourceController(private val sources: SourceHealthService, private val clock: Clock) {

    @GetMapping
    fun list(): Flux<SourceHealthResponse> = sources.list(clock.instant()).map(SourceHealthResponse::from)
}
