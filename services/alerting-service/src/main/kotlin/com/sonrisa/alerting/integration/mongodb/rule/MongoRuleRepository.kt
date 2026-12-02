package com.sonrisa.alerting.integration.mongodb.rule

import com.sonrisa.alerting.business.event.entity.EventCategory
import com.sonrisa.alerting.business.rule.control.RuleRepository
import com.sonrisa.alerting.business.rule.entity.AlertRule
import org.springframework.data.mongodb.core.ReactiveMongoOperations
import org.springframework.data.mongodb.core.query.Criteria
import org.springframework.data.mongodb.core.query.Query
import org.springframework.data.mongodb.core.query.Update
import org.springframework.stereotype.Repository
import reactor.core.publisher.Flux
import reactor.core.publisher.Mono
import java.time.Duration
import java.time.Instant

@Repository
class MongoRuleRepository(private val mongo: ReactiveMongoOperations) : RuleRepository {

    override fun insert(rule: AlertRule): Mono<AlertRule> = mongo.insert(RuleDocument.from(rule)).map(RuleDocument::toEntity)

    override fun findEnabledByCategory(category: EventCategory): Flux<AlertRule> =
        mongo.find(
            Query(Criteria.where("category").`is`(category).and("enabled").`is`(true)),
            RuleDocument::class.java,
        ).map(RuleDocument::toEntity)

    override fun findByUserId(userId: String): Flux<AlertRule> =
        mongo.find(byUser(userId), RuleDocument::class.java).map(RuleDocument::toEntity)

    override fun countByUserId(userId: String): Mono<Long> = mongo.count(byUser(userId), RuleDocument::class.java)

    /** One conditional update on one document, so two matcher instances can't both claim the same window (US-10). */
    override fun claimCooldown(ruleId: String, now: Instant, cooldown: Duration): Mono<Boolean> =
        mongo.updateFirst(
            Query(
                Criteria.where("_id").`is`(ruleId).orOperator(
                    Criteria.where("lastFiredAt").`is`(null),
                    Criteria.where("lastFiredAt").lte(now.minus(cooldown)),
                ),
            ),
            Update().set("lastFiredAt", now),
            RuleDocument::class.java,
        ).map { result -> result.matchedCount > 0 }

    private fun byUser(userId: String) = Query(Criteria.where("userId").`is`(userId))
}
