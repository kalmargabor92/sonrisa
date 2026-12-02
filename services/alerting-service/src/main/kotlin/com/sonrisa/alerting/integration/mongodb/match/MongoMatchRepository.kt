package com.sonrisa.alerting.integration.mongodb.match

import com.sonrisa.alerting.business.match.control.MatchRepository
import com.sonrisa.alerting.business.match.entity.Match
import com.sonrisa.alerting.business.match.entity.MatchStatus
import org.springframework.dao.DuplicateKeyException
import org.springframework.data.mongodb.core.ReactiveMongoOperations
import org.springframework.data.mongodb.core.query.Criteria
import org.springframework.data.mongodb.core.query.Query
import org.springframework.data.mongodb.core.query.Update
import org.springframework.stereotype.Repository
import reactor.core.publisher.Flux
import reactor.core.publisher.Mono

@Repository
class MongoMatchRepository(private val mongo: ReactiveMongoOperations) : MatchRepository {

    override fun insertIfAbsent(match: Match): Mono<Match> =
        mongo.insert(MatchDocument.from(match))
            .map(MatchDocument::toEntity)
            .onErrorResume(DuplicateKeyException::class.java) { Mono.empty() }

    override fun updateStatus(id: String, status: MatchStatus): Mono<Void> =
        mongo.updateFirst(Query(Criteria.where("_id").`is`(id)), Update().set("status", status), MatchDocument::class.java).then()

    override fun findByEventId(eventId: String): Flux<Match> =
        mongo.find(Query(Criteria.where("eventId").`is`(eventId)), MatchDocument::class.java).map(MatchDocument::toEntity)
}
