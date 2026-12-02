package com.sonrisa.alerting.integration.mongodb.source

import com.sonrisa.alerting.business.source.control.SourceStateRepository
import com.sonrisa.alerting.business.source.entity.SourceState
import org.springframework.data.mongodb.core.ReactiveMongoOperations
import org.springframework.data.mongodb.core.query.Criteria
import org.springframework.data.mongodb.core.query.Query
import org.springframework.data.mongodb.core.query.Update
import org.springframework.stereotype.Repository
import reactor.core.publisher.Flux
import reactor.core.publisher.Mono
import java.time.Instant

@Repository
class MongoSourceStateRepository(private val mongo: ReactiveMongoOperations) : SourceStateRepository {

    override fun recordSuccess(name: String, at: Instant): Mono<Void> =
        upsert(name, Update().set("lastSuccessAt", at).set("consecutiveErrors", 0))

    override fun recordFailure(name: String, at: Instant, error: String): Mono<Void> =
        upsert(name, Update().set("lastErrorAt", at).set("lastError", error.take(MAX_ERROR_LENGTH)).inc("consecutiveErrors", 1))

    override fun findAll(): Flux<SourceState> = mongo.findAll(SourceStateDocument::class.java).map(SourceStateDocument::toEntity)

    private fun upsert(name: String, update: Update): Mono<Void> =
        mongo.upsert(Query(Criteria.where("_id").`is`(name)), update.setOnInsert("enabled", true), SourceStateDocument::class.java).then()

    private companion object {
        const val MAX_ERROR_LENGTH = 300
    }
}
