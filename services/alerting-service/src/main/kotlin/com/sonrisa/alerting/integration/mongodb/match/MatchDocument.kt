package com.sonrisa.alerting.integration.mongodb.match

import com.sonrisa.alerting.business.match.entity.Match
import com.sonrisa.alerting.business.match.entity.MatchStatus
import org.springframework.data.annotation.Id
import org.springframework.data.mongodb.core.index.CompoundIndex
import org.springframework.data.mongodb.core.mapping.Document
import java.time.Instant

@Document("matches")
// AC-15.3 / AC-21.1: a rule fires at most once per event, also when the event is re-evaluated after an update.
@CompoundIndex(name = "event_rule", def = "{'eventId': 1, 'ruleId': 1}", unique = true)
data class MatchDocument(
    @Id val id: String? = null,
    val eventId: String,
    val ruleId: String,
    val userId: String,
    val status: MatchStatus,
    val matchedAt: Instant,
) {
    fun toEntity() = Match(id = id, eventId = eventId, ruleId = ruleId, userId = userId, status = status, matchedAt = matchedAt)

    companion object {
        fun from(match: Match) = MatchDocument(
            id = match.id,
            eventId = match.eventId,
            ruleId = match.ruleId,
            userId = match.userId,
            status = match.status,
            matchedAt = match.matchedAt,
        )
    }
}
