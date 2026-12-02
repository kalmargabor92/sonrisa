package com.sonrisa.notification.integration.channel.email

import com.sonrisa.notification.business.channel.entity.Notification
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Plain-text email for one notification (AC-04.3, AC-24.1). */
object EmailFormatter {

    private val UTC_TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm 'UTC'").withZone(ZoneOffset.UTC)

    /** Category and title, e.g. `[EARTHQUAKE] M 7.1 – off the coast of Chile`. */
    fun subject(notification: Notification) = "[${notification.category}] ${notification.title}"

    fun body(notification: Notification): String = buildString {
        appendLine(notification.title)
        notification.summary?.let { appendLine(it) }
        appendLine()
        appendLine("Severity: ${notification.severity}")
        appendLine("Time: ${UTC_TIME.format(notification.occurredAt)}")
        location(notification)?.let { appendLine("Location: $it") }
        notification.url?.let { appendLine("Source: $it") }
        appendLine()
        appendLine("You get this alert because of your rule \"${notification.ruleName}\".")
        notification.unsubscribeUrl?.let { appendLine("Unsubscribe from this channel: $it") }
    }

    private fun location(notification: Notification): String? {
        val latitude = notification.latitude ?: return null
        val longitude = notification.longitude ?: return null
        return "%.3f, %.3f".format(Locale.ROOT, latitude, longitude)
    }
}
