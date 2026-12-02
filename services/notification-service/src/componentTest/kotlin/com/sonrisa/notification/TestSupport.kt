package com.sonrisa.notification

import com.sonrisa.notification.business.channel.entity.Notification
import com.sonrisa.notification.business.channel.entity.OutboundMessage
import com.sonrisa.notification.business.channel.entity.Recipient
import org.springframework.context.ApplicationContext
import org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockUser
import org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.springSecurity
import org.springframework.test.web.reactive.server.WebTestClient
import java.time.Instant

/** Client against the application context with the real security filter chain, logged in as [role]. */
fun clientAs(context: ApplicationContext, role: String? = "ADMIN"): WebTestClient {
    val client = WebTestClient.bindToApplicationContext(context).apply(springSecurity()).configureClient().build()
    return if (role == null) client else client.mutateWith(mockUser("admin@example.com").roles(role))
}

fun outboundMessage(
    type: String,
    settings: Map<String, String> = mapOf("address" to "anna@example.com"),
    title: String = "M 7.1 - off the coast",
    userId: String = "user-1",
    channelConfigId: String = "channel-$type",
) = OutboundMessage(
    recipient = Recipient(userId = userId, channelConfigId = channelConfigId, type = type, settings = settings),
    notification = Notification(
        category = "EARTHQUAKE",
        title = title,
        severity = "HIGH",
        occurredAt = Instant.parse("2026-12-01T10:00:00Z"),
        ruleName = "quakes",
        unsubscribeUrl = "http://localhost:8080/unsubscribe/token-1",
    ),
)
