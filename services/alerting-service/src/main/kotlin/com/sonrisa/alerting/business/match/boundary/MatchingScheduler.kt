package com.sonrisa.alerting.business.match.boundary

import com.sonrisa.alerting.business.match.control.MatchService
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import java.time.Clock

/**
 * Polls PENDING events (US-20). Runs on Spring's scheduler thread, not on Netty, so `block()` is fine here and
 * also prevents overlapping runs. `alerting.matching.enabled=false` switches it off (component tests).
 */
@Component
@ConditionalOnProperty(name = ["alerting.matching.enabled"], havingValue = "true", matchIfMissing = true)
class MatchingScheduler(
    private val matching: MatchService,
    private val clock: Clock,
    @Value("\${alerting.matching.batch-size:100}") private val batchSize: Int,
) {

    @Scheduled(fixedDelayString = "\${alerting.matching.interval-ms:10000}")
    fun run() {
        val processed = matching.matchPending(clock.instant(), batchSize).block() ?: 0L
        if (processed > 0) log.info("Matched {} pending events", processed)
    }

    private companion object {
        val log = LoggerFactory.getLogger(MatchingScheduler::class.java)
    }
}
