package com.sonrisa.alerting.business.channel.boundary

import com.sonrisa.alerting.business.channel.control.UnsubscribeResult
import com.sonrisa.alerting.business.channel.control.UnsubscribeService
import org.springframework.http.MediaType
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RestController
import reactor.core.publisher.Mono

/**
 * Public link from alert emails (US-24). GET with a side effect is accepted for the POC because mail clients only open
 * links; link scanners that prefetch URLs could unsubscribe a user (known limitation, `03-architecture.md` §12).
 */
@RestController
class UnsubscribeController(private val unsubscribe: UnsubscribeService) {

    @GetMapping("/unsubscribe/{token}", produces = [MediaType.TEXT_PLAIN_VALUE])
    fun unsubscribe(@PathVariable token: String): Mono<String> =
        unsubscribe.unsubscribe(token).map { result ->
            when (result) {
                UnsubscribeResult.UNSUBSCRIBED -> CONFIRMATION
                // AC-24.5: same status, no hint whether the token exists.
                UnsubscribeResult.UNKNOWN_TOKEN -> NEUTRAL
            }
        }

    companion object {
        const val CONFIRMATION = "You are unsubscribed. This channel won't receive further alerts."
        const val NEUTRAL = "This unsubscribe link is not valid. Nothing was changed."
    }
}
