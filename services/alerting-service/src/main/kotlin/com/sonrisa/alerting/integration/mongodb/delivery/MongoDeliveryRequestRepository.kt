package com.sonrisa.alerting.integration.mongodb.delivery

import com.sonrisa.alerting.business.delivery.control.DeliveryRequestRepository
import com.sonrisa.alerting.business.delivery.entity.DeliveryRequest
import org.springframework.dao.DuplicateKeyException
import org.springframework.data.domain.Sort
import org.springframework.data.mongodb.core.ReactiveMongoOperations
import org.springframework.data.mongodb.core.query.Criteria
import org.springframework.data.mongodb.core.query.Query
import org.springframework.data.mongodb.core.query.Update
import org.springframework.stereotype.Repository
import reactor.core.publisher.Flux
import reactor.core.publisher.Mono
import java.time.Instant

@Repository
class MongoDeliveryRequestRepository(private val mongo: ReactiveMongoOperations) : DeliveryRequestRepository {

    override fun insertIfAbsent(request: DeliveryRequest): Mono<DeliveryRequest> =
        mongo.insert(DeliveryRequestDocument.from(request))
            .map(DeliveryRequestDocument::toEntity)
            .onErrorResume(DuplicateKeyException::class.java) { Mono.empty() }

    override fun findUnpublished(limit: Int): Flux<DeliveryRequest> =
        mongo.find(
            Query(Criteria.where("publishedAt").`is`(null)).with(OLDEST_FIRST).limit(limit),
            DeliveryRequestDocument::class.java,
        ).map(DeliveryRequestDocument::toEntity)

    override fun markPublished(id: String, at: Instant): Mono<Void> =
        mongo.updateFirst(Query(Criteria.where("_id").`is`(id)), Update().set("publishedAt", at), DeliveryRequestDocument::class.java).then()

    private companion object {
        val OLDEST_FIRST: Sort = Sort.by(Sort.Order.asc("createdAt"), Sort.Order.asc("_id"))
    }
}
