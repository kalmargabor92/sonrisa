package com.sonrisa.alerting.business.match.control

import com.sonrisa.alerting.business.delivery.control.DeliveryRequestService
import com.sonrisa.alerting.business.event.control.EventRepository
import com.sonrisa.alerting.business.event.entity.Event
import com.sonrisa.alerting.business.match.entity.Match
import com.sonrisa.alerting.business.match.entity.MatchStatus
import com.sonrisa.alerting.business.rule.control.RuleRepository
import com.sonrisa.alerting.business.rule.entity.AlertRule
import org.springframework.stereotype.Service
import reactor.core.publisher.Flux
import reactor.core.publisher.Mono
import java.time.Instant

/**
 * Stage 4 of the pipeline (`03-architecture.md` §2, §7.1): evaluates PENDING events against enabled rules and records a
 * [Match] per firing rule. Order per match: insert (unique `(eventId, ruleId)`) → claim cooldown → set status →
 * for `NOTIFIED`, one delivery request per channel (outbox, stage 5).
 */
@Service
class MatchService(
    private val events: EventRepository,
    private val rules: RuleRepository,
    private val matches: MatchRepository,
    private val deliveryRequests: DeliveryRequestService,
) {

    /** Processes up to [batchSize] PENDING events, oldest first, and marks each DONE. Emits the number of events. */
    fun matchPending(now: Instant, batchSize: Int): Mono<Long> =
        events.findPendingMatch(batchSize)
            .concatMap { event -> matchEvent(event, now).then(events.markMatched(requireNotNull(event.id))).thenReturn(event) }
            .count()

    /** Emits the matches created for [event]. A rule that already matched this event is skipped (AC-15.3). */
    fun matchEvent(event: Event, now: Instant): Flux<Match> =
        rules.findEnabledByCategory(event.category)
            .filter { rule -> RuleMatcher.matches(rule, event) }
            .concatMap { rule -> record(rule, event, now) }

    private fun record(rule: AlertRule, event: Event, now: Instant): Mono<Match> {
        val ruleId = requireNotNull(rule.id)
        val candidate = Match(eventId = requireNotNull(event.id), ruleId = ruleId, userId = rule.userId, matchedAt = now)
        return matches.insertIfAbsent(candidate).flatMap { match ->
            rules.claimCooldown(ruleId, now, rule.cooldown)
                .map { claimed -> if (claimed) MatchStatus.NOTIFIED else MatchStatus.SUPPRESSED_COOLDOWN }
                .flatMap { status -> matches.updateStatus(requireNotNull(match.id), status).thenReturn(match.copy(status = status)) }
                .flatMap { updated -> notify(updated, rule, event, now).thenReturn(updated) }
        }
    }

    private fun notify(match: Match, rule: AlertRule, event: Event, now: Instant): Mono<Void> =
        if (match.status == MatchStatus.NOTIFIED) deliveryRequests.createFor(match, rule, event, now).then() else Mono.empty()
}
