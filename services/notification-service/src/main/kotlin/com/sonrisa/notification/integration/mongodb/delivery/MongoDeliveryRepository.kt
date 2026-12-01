package com.sonrisa.notification.integration.mongodb.delivery

import com.sonrisa.commons.mongo.findPage
import com.sonrisa.commons.web.PageQuery
import com.sonrisa.commons.web.PageResponse
import com.sonrisa.notification.business.delivery.control.DeliveryRepository
import com.sonrisa.notification.business.delivery.entity.Delivery
import com.sonrisa.notification.business.delivery.entity.DeliveryFilter
import org.springframework.data.domain.Sort
import org.springframework.data.mongodb.core.ReactiveMongoOperations
import org.springframework.data.mongodb.core.query.Criteria
import org.springframework.data.mongodb.core.query.Query
import org.springframework.stereotype.Repository
import reactor.core.publisher.Mono

@Repository
class MongoDeliveryRepository(private val mongo: ReactiveMongoOperations) : DeliveryRepository {

    override fun insert(delivery: Delivery): Mono<Delivery> =
        mongo.insert(DeliveryDocument.from(delivery)).map(DeliveryDocument::toEntity)

    override fun findPage(filter: DeliveryFilter, page: PageQuery): Mono<PageResponse<Delivery>> =
        mongo.findPage<DeliveryDocument>(filter.toQuery(), NEWEST_FIRST, page)
            .map { result -> result.map(DeliveryDocument::toEntity) }

    private companion object {
        val NEWEST_FIRST: Sort = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("_id"))
    }
}

internal fun DeliveryFilter.toQuery(): Query = Query().apply {
    status?.let { addCriteria(Criteria.where("status").`is`(it)) }
    channelType?.let { addCriteria(Criteria.where("channelType").`is`(it)) }
}
