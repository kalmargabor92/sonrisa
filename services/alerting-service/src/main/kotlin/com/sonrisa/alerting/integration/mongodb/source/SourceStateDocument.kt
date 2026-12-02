package com.sonrisa.alerting.integration.mongodb.source

import com.sonrisa.alerting.business.source.entity.SourceState
import org.springframework.data.annotation.Id
import org.springframework.data.mongodb.core.mapping.Document
import java.time.Instant

/** `_id` is the source name, so updates are upserts on one document per source. */
@Document("source_state")
data class SourceStateDocument(
    @Id val name: String,
    val enabled: Boolean = true,
    val pollIntervalSeconds: Long? = null,
    val lastSuccessAt: Instant? = null,
    val lastErrorAt: Instant? = null,
    val lastError: String? = null,
    val consecutiveErrors: Int = 0,
) {
    fun toEntity() = SourceState(
        name = name,
        enabled = enabled,
        pollIntervalSeconds = pollIntervalSeconds,
        lastSuccessAt = lastSuccessAt,
        lastErrorAt = lastErrorAt,
        lastError = lastError,
        consecutiveErrors = consecutiveErrors,
    )
}
