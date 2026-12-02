package com.sonrisa.notification.business.delivery.control

import com.sonrisa.notification.business.channel.control.ChannelRegistry
import com.sonrisa.notification.business.channel.entity.DeliveryResult
import com.sonrisa.notification.business.delivery.entity.Delivery
import com.sonrisa.notification.business.delivery.entity.DeliveryStatus
import org.springframework.stereotype.Service
import reactor.core.publisher.Mono
import java.time.Clock

sealed interface Resend {
    data class Done(val delivery: Delivery) : Resend
    data object NotFound : Resend

    /** Only `FAILED` deliveries can be resent, so a `SENT` one can't go out twice (AC-29.2). */
    data object NotFailed : Resend
}

/**
 * Dispatcher (`03-architecture.md` §2, stage 6): records a delivery, calls the adapter of its type and stores the result.
 * POC: one attempt per request. A temporary failure ends as `FAILED` too; retries with backoff (US-23) are the
 * reliability slice. The admin can resend a `FAILED` delivery (US-29).
 */
@Service
class DeliveryService(
    private val deliveries: DeliveryRepository,
    private val channels: ChannelRegistry,
    private val clock: Clock,
) {

    /**
     * Stores [candidate] as `PENDING` (AC-22.1) and sends it. A redelivered request for an existing `(event, rule, channel)`
     * is sent only if that delivery is still `PENDING` (crash before the result was stored); otherwise it's skipped (AC-21.1).
     */
    fun accept(candidate: Delivery): Mono<Delivery> =
        deliveries.insertIfAbsent(candidate)
            .switchIfEmpty(deliveries.findByKey(candidate.eventId, candidate.ruleId, candidate.channelConfigId))
            .flatMap { delivery -> if (delivery.status == DeliveryStatus.PENDING) send(delivery) else Mono.just(delivery) }

    fun resend(id: String): Mono<Resend> =
        deliveries.claimFailed(id)
            .flatMap { claimed -> send(claimed).map<Resend> { Resend.Done(it) } }
            .switchIfEmpty(deliveries.findById(id).map<Resend> { Resend.NotFailed }.defaultIfEmpty(Resend.NotFound))

    private fun send(delivery: Delivery): Mono<Delivery> {
        val adapter = channels.find(delivery.channelType)
            ?: return record(delivery, DeliveryResult.PermanentFailure("unsupported channel type: ${delivery.channelType}"))
        val errors = adapter.validate(delivery.message.recipient.settings)
        val result = if (errors.isEmpty()) {
            adapter.send(delivery.message)
        } else {
            Mono.just(DeliveryResult.PermanentFailure("invalid channel settings: ${errors.joinToString("; ")}"))
        }
        return result.flatMap { record(delivery, it) }
    }

    private fun record(delivery: Delivery, result: DeliveryResult): Mono<Delivery> {
        val attempted = delivery.copy(attempts = delivery.attempts + 1)
        val updated = when (result) {
            DeliveryResult.Sent -> attempted.copy(status = DeliveryStatus.SENT, sentAt = clock.instant(), lastError = null)
            is DeliveryResult.TemporaryFailure -> attempted.failed(result.reason)
            is DeliveryResult.PermanentFailure -> attempted.failed(result.reason)
        }
        return deliveries.update(updated)
    }

    private fun Delivery.failed(reason: String) =
        copy(status = DeliveryStatus.FAILED, lastError = ErrorText.safe(reason, message.recipient.settings.values))
}

/** AC-22.3: the stored error is truncated and never contains a channel setting value (address, webhook URL). */
object ErrorText {

    const val MAX_LENGTH = 300

    fun safe(reason: String, secrets: Collection<String>): String =
        secrets.filter { it.isNotBlank() }
            .fold(reason) { text, secret -> text.replace(secret, "***") }
            .take(MAX_LENGTH)
}
