package com.sonrisa.notification.integration.rabbitmq

import jakarta.mail.internet.MimeMessage
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.mail.javamail.JavaMailSenderImpl
import java.util.concurrent.CopyOnWriteArrayList

/** Real `JavaMailSenderImpl` (message building included) that keeps the MIME messages instead of talking SMTP (NFR-02). */
class CapturingMailSender : JavaMailSenderImpl() {

    val messages = CopyOnWriteArrayList<MimeMessage>()

    override fun doSend(mimeMessages: Array<out MimeMessage>, originalMessages: Array<out Any>?) {
        messages += mimeMessages
    }

    @TestConfiguration
    class Config {
        @Bean
        fun capturingMailSender() = CapturingMailSender()
    }
}
