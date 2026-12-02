package com.sonrisa.notification.integration.mongodb.delivery

import com.sonrisa.commons.mongo.findPage
import com.sonrisa.commons.web.PageQuery
import com.sonrisa.commons.web.PageResponse
import com.sonrisa.notification.business.delivery.control.DeliveryRepository
import com.sonrisa.notification.business.delivery.entity.Delivery
import com.sonrisa.notification.business.delivery.entity.DeliveryFilter
import com.sonrisa.notification.business.delivery.entity.DeliveryStatus
import org.springframework.dao.DuplicateKeyException
import org.springframework.data.domain.Sort
import org.springframework.data.mongodb.core.FindAndModifyOptions
import org.springframework.data.mongodb.core.ReactiveMongoOperations
import org.springframework.data.mongodb.core.query.Criteria
import org.springframework.data.mongodb.core.query.Query
import org.springframework.data.mongodb.core.query.Update
import org.springframework.stereotype.Repository
import reactor.core.publisher.Mono

@Repository
class MongoDeliveryRepository(private val mongo: ReactiveMongoOperations) : DeliveryRepository {

    override fun insert(delivery: Delivery): Mono<Delivery> =
        mongo.insert(DeliveryDocument.from(delivery)).map(DeliveryDocument::toEntity)

    override fun insertIfAbsent(delivery: Delivery): Mono<Delivery> =
        insert(delivery).onErrorResume(DuplicateKeyException::class.java) { Mono.empty() }

    override fun findById(id: String): Mono<Delivery> = mongo.findById(id, DeliveryDocument::class.java).map(DeliveryDocument::toEntity)

    override fun findByKey(eventId: String, ruleId: String, channelConfigId: String): Mono<Delivery> =
        mongo.findOne(
            Query(Criteria.where("eventId").`is`(eventId).and("ruleId").`is`(ruleId).and("channelConfigId").`is`(channelConfigId)),
            DeliveryDocument::class.java,
        ).map(DeliveryDocument::toEntity)

    override fun update(delivery: Delivery): Mono<Delivery> =
        mongo.findAndModify(
            byId(requireNotNull(delivery.id)),
            Update()
                .set("status", delivery.status)
                .set("attempts", delivery.attempts)
                .set("lastError", delivery.lastError)
                .set("sentAt", delivery.sentAt),
            FindAndModifyOptions.options().returnNew(true),
            DeliveryDocument::class.java,
        ).map(DeliveryDocument::toEntity)

    override fun claimFailed(id: String): Mono<Delivery> =
        mongo.findAndModify(
            Query(Criteria.where("_id").`is`(id).and("status").`is`(DeliveryStatus.FAILED)),
            Update().set("status", DeliveryStatus.PENDING),
            FindAndModifyOptions.options().returnNew(true),
            DeliveryDocument::class.java,
        ).map(DeliveryDocument::toEntity)

    override fun findPage(filter: DeliveryFilter, page: PageQuery): Mono<PageResponse<Delivery>> =
        mongo.findPage<DeliveryDocument>(filter.toQuery(), NEWEST_FIRST, page)
            .map { result -> result.map(DeliveryDocument::toEntity) }

    private fun byId(id: String) = Query(Criteria.where("_id").`is`(id))

    private companion object {
        val NEWEST_FIRST: Sort = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("_id"))
    }
}

internal fun DeliveryFilter.toQuery(): Query = Query().apply {
    status?.let { addCriteria(Criteria.where("status").`is`(it)) }
    channelType?.let { addCriteria(Criteria.where("channelType").`is`(it)) }
}
