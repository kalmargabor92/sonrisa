package com.sonrisa.alerting.integration.mongodb.event

import com.sonrisa.alerting.business.event.control.EventRepository
import com.sonrisa.alerting.business.event.entity.Event
import com.sonrisa.alerting.business.event.entity.EventFilter
import com.sonrisa.alerting.business.event.entity.MatchState
import com.sonrisa.commons.mongo.findPage
import com.sonrisa.commons.web.PageQuery
import com.sonrisa.commons.web.PageResponse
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
class MongoEventRepository(private val mongo: ReactiveMongoOperations) : EventRepository {

    override fun insert(event: Event): Mono<Event> = mongo.insert(EventDocument.from(event)).map(EventDocument::toEntity)

    override fun findPage(filter: EventFilter, page: PageQuery): Mono<PageResponse<Event>> =
        mongo.findPage<EventDocument>(filter.toQuery(), NEWEST_FIRST, page)
            .map { result -> result.map(EventDocument::toEntity) }

    override fun findPendingMatch(limit: Int): Flux<Event> =
        mongo.find(
            Query(Criteria.where("matchState").`is`(MatchState.PENDING)).with(OLDEST_FIRST).limit(limit),
            EventDocument::class.java,
        ).map(EventDocument::toEntity)

    override fun markMatched(id: String): Mono<Void> =
        mongo.updateFirst(
            Query(Criteria.where("_id").`is`(id)),
            Update().set("matchState", MatchState.DONE),
            EventDocument::class.java,
        ).then()

    override fun countBySourceSince(source: String, since: Instant): Mono<Long> =
        mongo.count(Query(Criteria.where("source").`is`(source).and("fetchedAt").gte(since)), EventDocument::class.java)

    private companion object {
        val NEWEST_FIRST: Sort = Sort.by(Sort.Order.desc("occurredAt"), Sort.Order.desc("_id"))
        val OLDEST_FIRST: Sort = Sort.by(Sort.Order.asc("occurredAt"), Sort.Order.asc("_id"))
    }
}

internal fun EventFilter.toQuery(): Query = Query().apply {
    category?.let { addCriteria(Criteria.where("category").`is`(it)) }
    source?.let { addCriteria(Criteria.where("source").`is`(it)) }
}
