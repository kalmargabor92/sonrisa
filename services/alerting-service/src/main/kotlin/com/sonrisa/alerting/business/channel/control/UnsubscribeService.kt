package com.sonrisa.alerting.business.channel.control

import com.sonrisa.alerting.business.channel.entity.DisabledReason
import org.springframework.stereotype.Service
import reactor.core.publisher.Mono

enum class UnsubscribeResult { UNSUBSCRIBED, UNKNOWN_TOKEN }

/** US-24. The token is the random `unsubscribeToken` of one channel, so only that channel is disabled (AC-24.3). */
@Service
class UnsubscribeService(private val channels: ChannelConfigRepository) {

    /** Idempotent: an already disabled channel is left as it is and reports the same result (AC-24.4). */
    fun unsubscribe(token: String): Mono<UnsubscribeResult> =
        channels.findByUnsubscribeToken(token)
            .flatMap { channel ->
                val disable = if (channel.enabled) channels.disable(requireNotNull(channel.id), DisabledReason.UNSUBSCRIBED) else Mono.empty()
                disable.thenReturn(UnsubscribeResult.UNSUBSCRIBED)
            }
            .defaultIfEmpty(UnsubscribeResult.UNKNOWN_TOKEN)
}
