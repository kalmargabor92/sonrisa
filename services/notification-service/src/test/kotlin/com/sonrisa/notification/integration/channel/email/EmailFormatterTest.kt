package com.sonrisa.notification.integration.channel.email

import com.sonrisa.notification.business.channel.entity.Notification
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import org.junit.jupiter.api.Test
import java.time.Instant

class EmailFormatterTest {

    private val quake = Notification(
        category = "EARTHQUAKE",
        title = "M 7.1 - off the coast",
        severity = "CRITICAL",
        occurredAt = Instant.parse("2026-12-01T22:05:59Z"),
        latitude = 35.0,
        longitude = 139.5,
        url = "https://example.org/q-1",
        ruleName = "big quakes",
        unsubscribeUrl = "http://localhost:8080/unsubscribe/t-1",
    )

    @Test
    fun `AC-04_3 subject contains category and title`() {
        EmailFormatter.subject(quake) shouldBe "[EARTHQUAKE] M 7.1 - off the coast"
    }

    @Test
    fun `AC-04_3 body contains severity, UTC time, location and source link`() {
        val body = EmailFormatter.body(quake)

        body shouldContain "Severity: CRITICAL"
        body shouldContain "Time: 2026-12-01 22:05 UTC"
        body shouldContain "Location: 35.000, 139.500"
        body shouldContain "Source: https://example.org/q-1"
    }

    @Test
    fun `AC-04_3 location and source lines are left out when the event has none`() {
        val body = EmailFormatter.body(quake.copy(latitude = null, longitude = null, url = null))

        body shouldNotContain "Location:"
        body shouldNotContain "Source:"
    }

    @Test
    fun `AC-24_1 body contains the channel's unsubscribe link`() {
        EmailFormatter.body(quake) shouldContain "Unsubscribe from this channel: http://localhost:8080/unsubscribe/t-1"
    }
}
