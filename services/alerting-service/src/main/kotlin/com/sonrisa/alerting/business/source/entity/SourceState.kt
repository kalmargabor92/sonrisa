package com.sonrisa.alerting.business.source.entity

import java.time.Instant

/**
 * Health of one event source (US-25, `03-architecture.md` §4 `source_state`). [pollIntervalSeconds] is `null` for
 * push sources such as the simulator. POC: the simulator is the only source (USGS, RSS and market ingest are cut).
 */
data class SourceState(
    val name: String,
    val enabled: Boolean = true,
    val pollIntervalSeconds: Long? = null,
    val lastSuccessAt: Instant? = null,
    val lastErrorAt: Instant? = null,
    val lastError: String? = null,
    val consecutiveErrors: Int = 0,
) {
    /** AC-25.2: flagged after [UNHEALTHY_AFTER] failures in a row. */
    val healthy: Boolean get() = consecutiveErrors < UNHEALTHY_AFTER

    companion object {
        const val UNHEALTHY_AFTER = 3
    }
}
