package com.sonrisa.notification.business.channel.entity

import java.time.Duration

/** Outcome of one send (ADR-008 §3). The adapter classifies, the dispatcher decides (AC-07.5). */
sealed interface DeliveryResult {
    data object Sent : DeliveryResult

    /** Worth retrying, e.g. SMTP timeout or HTTP 5xx. */
    data class TemporaryFailure(val reason: String, val retryAfter: Duration? = null) : DeliveryResult

    /** Retrying won't help, e.g. invalid address or revoked webhook. */
    data class PermanentFailure(val reason: String) : DeliveryResult
}
