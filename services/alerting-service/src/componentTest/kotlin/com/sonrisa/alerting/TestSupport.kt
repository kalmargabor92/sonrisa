package com.sonrisa.alerting

import com.sonrisa.alerting.business.channel.entity.ChannelConfig
import com.sonrisa.alerting.business.event.entity.Event
import com.sonrisa.alerting.business.event.entity.EventAttributes
import com.sonrisa.alerting.business.event.entity.EventCategory
import com.sonrisa.alerting.business.event.entity.Severity
import com.sonrisa.alerting.business.rule.entity.AlertRule
import com.sonrisa.alerting.business.rule.entity.EarthquakeCondition
import org.springframework.context.ApplicationContext
import org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockUser
import org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.springSecurity
import org.springframework.test.web.reactive.server.WebTestClient
import java.time.Instant

val T0: Instant = Instant.parse("2026-12-01T10:00:00Z")

/** Client against the application context with the real security filter chain, logged in as [role] (`null` = anonymous). */
fun clientAs(context: ApplicationContext, role: String? = "ADMIN"): WebTestClient {
    val client = WebTestClient.bindToApplicationContext(context).apply(springSecurity()).configureClient().build()
    return if (role == null) client else client.mutateWith(mockUser("admin@example.com").roles(role))
}

fun emailChannel(userId: String, token: String, enabled: Boolean = true) = ChannelConfig(
    userId = userId,
    type = "EMAIL",
    name = "mail $token",
    settings = mapOf("address" to "$userId@example.com"),
    enabled = enabled,
    unsubscribeToken = token,
    createdAt = T0.minusSeconds(3600),
)

fun quakeRule(userId: String, channelIds: List<String>, minMagnitude: Double = 6.0) = AlertRule(
    userId = userId,
    name = "quakes",
    condition = EarthquakeCondition(minMagnitude),
    channelIds = channelIds,
    createdAt = T0.minusSeconds(3600),
)

fun quake(externalId: String, magnitude: Double, source: String = "USGS") = Event(
    source = source,
    externalId = externalId,
    category = EventCategory.EARTHQUAKE,
    title = "M $magnitude - off the coast",
    severity = Severity.HIGH,
    attributes = EventAttributes(magnitude = magnitude),
    occurredAt = T0.minusSeconds(60),
    fetchedAt = T0,
)
