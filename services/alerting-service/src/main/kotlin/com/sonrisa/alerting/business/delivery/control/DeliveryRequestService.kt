package com.sonrisa.alerting.business.delivery.control

import com.sonrisa.alerting.business.channel.control.ChannelConfigRepository
import com.sonrisa.alerting.business.channel.entity.ChannelConfig
import com.sonrisa.alerting.business.delivery.entity.DeliveryRequest
import com.sonrisa.alerting.business.delivery.entity.NotificationContent
import com.sonrisa.alerting.business.event.entity.Event
import com.sonrisa.alerting.business.match.entity.Match
import com.sonrisa.alerting.business.rule.entity.AlertRule
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import reactor.core.publisher.Flux
import java.time.Instant

/**
 * Stage 5 (`03-architecture.md` §2): one outbox entry per channel of a fired rule (AC-20.1). Only enabled channels that
 * belong to the rule's user get one, so an unsubscribed channel gets nothing new (AC-24.3) and a foreign channel id
 * in a rule is ignored.
 */
@Service
class DeliveryRequestService(
    private val channels: ChannelConfigRepository,
    private val requests: DeliveryRequestRepository,
    @Value("\${alerting.public-base-url:http://localhost:8080}") private val publicBaseUrl: String,
) {

    fun createFor(match: Match, rule: AlertRule, event: Event, now: Instant): Flux<DeliveryRequest> =
        channels.findByIds(rule.channelIds)
            .filter { channel -> channel.enabled && channel.userId == rule.userId }
            .concatMap { channel -> requests.insertIfAbsent(request(match, rule, event, channel, now)) }

    private fun request(match: Match, rule: AlertRule, event: Event, channel: ChannelConfig, now: Instant) = DeliveryRequest(
        matchId = requireNotNull(match.id),
        eventId = requireNotNull(event.id),
        ruleId = requireNotNull(rule.id),
        ruleName = rule.name,
        userId = rule.userId,
        channelConfigId = requireNotNull(channel.id),
        channelType = channel.type,
        settings = channel.settings,
        unsubscribeUrl = "${publicBaseUrl.trimEnd('/')}/unsubscribe/${channel.unsubscribeToken}",
        content = NotificationContent(
            category = event.category,
            title = event.title,
            summary = event.summary,
            url = event.url,
            severity = event.severity,
            occurredAt = event.occurredAt,
            location = event.location,
        ),
        createdAt = now,
    )
}
