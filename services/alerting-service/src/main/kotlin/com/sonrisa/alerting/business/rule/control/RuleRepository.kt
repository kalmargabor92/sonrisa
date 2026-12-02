package com.sonrisa.alerting.business.rule.control

import com.sonrisa.alerting.business.event.entity.EventCategory
import com.sonrisa.alerting.business.rule.entity.AlertRule
import com.sonrisa.commons.web.PageQuery
import com.sonrisa.commons.web.PageResponse
import reactor.core.publisher.Flux
import reactor.core.publisher.Mono
import java.time.Duration
import java.time.Instant

/** Persistence port for alert rules; implemented in `integration.mongodb.rule`. */
interface RuleRepository {

    fun insert(rule: AlertRule): Mono<AlertRule>

    /** Candidates for the matcher; uses the `(category, enabled)` index. */
    fun findEnabledByCategory(category: EventCategory): Flux<AlertRule>

    fun findByUserId(userId: String): Flux<AlertRule>

    fun countByUserId(userId: String): Mono<Long>

    /** All rules, newest first (admin list). */
    fun findPage(page: PageQuery): Mono<PageResponse<AlertRule>>

    /**
     * Atomically sets `lastFiredAt = now` if the rule hasn't fired within [cooldown] (US-10).
     * Emits `true` if the claim succeeded. A zero cooldown always succeeds.
     */
    fun claimCooldown(ruleId: String, now: Instant, cooldown: Duration): Mono<Boolean>
}
