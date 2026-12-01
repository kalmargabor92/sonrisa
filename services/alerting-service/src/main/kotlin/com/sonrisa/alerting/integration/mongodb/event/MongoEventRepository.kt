package com.sonrisa.alerting.integration.mongodb.event

import com.sonrisa.alerting.business.event.control.EventRepository
import com.sonrisa.alerting.business.event.entity.Event
import com.sonrisa.alerting.business.event.entity.EventFilter
import com.sonrisa.commons.mongo.findPage
import com.sonrisa.commons.web.PageQuery
import com.sonrisa.commons.web.PageResponse
import org.springframework.data.domain.Sort
import org.springframework.data.mongodb.core.ReactiveMongoOperations
import org.springframework.data.mongodb.core.query.Criteria
import org.springframework.data.mongodb.core.query.Query
import org.springframework.stereotype.Repository
import reactor.core.publisher.Mono

@Repository
class MongoEventRepository(private val mongo: ReactiveMongoOperations) : EventRepository {

    override fun insert(event: Event): Mono<Event> = mongo.insert(EventDocument.from(event)).map(EventDocument::toEntity)

    override fun findPage(filter: EventFilter, page: PageQuery): Mono<PageResponse<Event>> =
        mongo.findPage<EventDocument>(filter.toQuery(), NEWEST_FIRST, page)
            .map { result -> result.map(EventDocument::toEntity) }

    private companion object {
        val NEWEST_FIRST: Sort = Sort.by(Sort.Order.desc("occurredAt"), Sort.Order.desc("_id"))
    }
}

internal fun EventFilter.toQuery(): Query = Query().apply {
    category?.let { addCriteria(Criteria.where("category").`is`(it)) }
    source?.let { addCriteria(Criteria.where("source").`is`(it)) }
}
