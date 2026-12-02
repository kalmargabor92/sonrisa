package com.sonrisa.alerting.business.match.entity

import java.time.Instant

/**
 * `NOTIFIED` means "the rule fired"; creating the deliveries for it is the next step (blocked by D-16).
 * `PENDING` is the short state between inserting the match and claiming the cooldown.
 */
enum class MatchStatus { PENDING, NOTIFIED, SUPPRESSED_COOLDOWN }

/** Why a rule fired or was suppressed for an event (`matches`, `03-architecture.md` §4). */
data class Match(
    val id: String? = null,
    val eventId: String,
    val ruleId: String,
    val userId: String,
    val status: MatchStatus = MatchStatus.PENDING,
    val matchedAt: Instant,
)
