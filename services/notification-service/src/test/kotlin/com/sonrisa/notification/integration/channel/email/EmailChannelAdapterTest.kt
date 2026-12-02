package com.sonrisa.notification.integration.channel.email

import com.sonrisa.notification.business.channel.entity.DeliveryResult
import com.sonrisa.notification.business.channel.entity.Notification
import com.sonrisa.notification.business.channel.entity.OutboundMessage
import com.sonrisa.notification.business.channel.entity.Recipient
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import jakarta.mail.internet.MimeMessage
import org.junit.jupiter.api.Test
import org.springframework.mail.MailAuthenticationException
import org.springframework.mail.MailException
import org.springframework.mail.MailSendException
import org.springframework.mail.javamail.JavaMailSenderImpl
import java.time.Instant

class EmailChannelAdapterTest {

    private class FailingSender(private val error: MailException) : JavaMailSenderImpl() {
        override fun doSend(mimeMessages: Array<out MimeMessage>, originalMessages: Array<out Any>?) {
            throw error
        }
    }

    private fun adapter(sender: JavaMailSenderImpl = FailingSender(MailSendException("unused"))) =
        EmailChannelAdapter(sender, "alerts@sonrisa.local")

    private val message = OutboundMessage(
        Recipient(userId = "u-1", channelConfigId = "c-1", type = "EMAIL", settings = mapOf("address" to "anna@example.com")),
        Notification(category = "NEWS", title = "t", severity = "LOW", occurredAt = Instant.EPOCH, ruleName = "r"),
    )

    @Test
    fun `AC-07_3 valid address passes, missing or malformed address is rejected`() {
        adapter().validate(mapOf("address" to "anna@example.com")).shouldBeEmpty()
        adapter().validate(emptyMap()) shouldBe listOf("address is required")
        adapter().validate(mapOf("address" to "not-an-email")) shouldBe listOf("address is not a valid email address")
    }

    @Test
    fun `US-31 address is masked`() {
        adapter().mask(mapOf("address" to "anna@example.com")) shouldBe mapOf("address" to "a***@example.com")
    }

    @Test
    fun `AC-07_5 authentication failure is permanent`() {
        adapter(FailingSender(MailAuthenticationException("535 bad credentials"))).send(message).block()
            .shouldBeInstanceOf<DeliveryResult.PermanentFailure>()
    }

    @Test
    fun `AC-07_5 send failure such as connection refused is temporary`() {
        adapter(FailingSender(MailSendException("Connection refused"))).send(message).block()
            .shouldBeInstanceOf<DeliveryResult.TemporaryFailure>()
    }
}
