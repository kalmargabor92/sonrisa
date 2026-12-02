package com.sonrisa.alerting.business.delivery.boundary

import com.sonrisa.alerting.business.delivery.control.OutboxRelay
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import java.time.Clock

/** Same pattern as `MatchingScheduler`: scheduler thread, `block()` prevents overlapping runs. Off with `alerting.outbox.enabled=false`. */
@Component
@ConditionalOnProperty(name = ["alerting.outbox.enabled"], havingValue = "true", matchIfMissing = true)
class OutboxRelayScheduler(
    private val relay: OutboxRelay,
    private val clock: Clock,
    @Value("\${alerting.outbox.batch-size:100}") private val batchSize: Int,
) {

    @Scheduled(fixedDelayString = "\${alerting.outbox.interval-ms:2000}")
    fun run() {
        val published = relay.relay(clock.instant(), batchSize).block() ?: 0L
        if (published > 0) log.info("Published {} delivery requests", published)
    }

    private companion object {
        val log = LoggerFactory.getLogger(OutboxRelayScheduler::class.java)
    }
}
