package com.sonrisa.notification.integration.channel.email

import com.sonrisa.notification.business.channel.control.ChannelAdapter
import com.sonrisa.notification.business.channel.entity.DeliveryResult
import com.sonrisa.notification.business.channel.entity.OutboundMessage
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.mail.MailAuthenticationException
import org.springframework.mail.MailException
import org.springframework.mail.MailParseException
import org.springframework.mail.MailPreparationException
import org.springframework.mail.SimpleMailMessage
import org.springframework.mail.javamail.JavaMailSender
import org.springframework.stereotype.Component
import reactor.core.publisher.Mono
import reactor.core.scheduler.Schedulers

/**
 * EMAIL channel (US-04) over SMTP; Mailpit locally. `JavaMailSender` blocks, so it runs on `boundedElastic` (ADR-001).
 * Settings: `address`.
 */
@Component
@ConditionalOnProperty(name = ["alerting.channels.email.enabled"], havingValue = "true", matchIfMissing = true)
class EmailChannelAdapter(
    private val mailSender: JavaMailSender,
    @Value("\${alerting.channels.email.from:alerts@sonrisa.local}") private val from: String,
) : ChannelAdapter {

    override val type = "EMAIL"

    override fun validate(settings: Map<String, String>): List<String> {
        val address = settings[ADDRESS]
        return when {
            address.isNullOrBlank() -> listOf("$ADDRESS is required")
            !EMAIL.matches(address) -> listOf("$ADDRESS is not a valid email address")
            else -> emptyList()
        }
    }

    override fun mask(settings: Map<String, String>): Map<String, String> =
        settings.mapValues { (key, value) -> if (key == ADDRESS) maskAddress(value) else "***" }

    override fun send(message: OutboundMessage): Mono<DeliveryResult> =
        Mono.fromCallable<DeliveryResult> {
            mailSender.send(mail(message))
            DeliveryResult.Sent
        }
            .subscribeOn(Schedulers.boundedElastic())
            .onErrorResume(MailException::class.java) { error -> Mono.just(classify(error)) }

    private fun mail(message: OutboundMessage) = SimpleMailMessage().apply {
        setFrom(from)
        setTo(message.recipient.settings.getValue(ADDRESS))
        subject = EmailFormatter.subject(message.notification)
        text = EmailFormatter.body(message.notification)
    }

    private companion object {
        const val ADDRESS = "address"
        val EMAIL = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")

        fun maskAddress(address: String): String {
            val at = address.indexOf('@')
            return if (at > 1) address.first() + "***" + address.substring(at) else "***"
        }

        /**
         * AC-07.5: bad credentials or an unusable message won't get better by retrying. Everything else (connection refused,
         * timeout, 4xx from the server) counts as temporary.
         */
        fun classify(error: MailException): DeliveryResult = when (error) {
            is MailAuthenticationException, is MailParseException, is MailPreparationException ->
                DeliveryResult.PermanentFailure("${error.javaClass.simpleName}: ${error.message}")
            else -> DeliveryResult.TemporaryFailure("${error.javaClass.simpleName}: ${error.message}")
        }
    }
}
