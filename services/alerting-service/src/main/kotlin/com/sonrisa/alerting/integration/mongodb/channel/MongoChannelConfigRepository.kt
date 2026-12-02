package com.sonrisa.alerting.integration.mongodb.channel

import com.sonrisa.alerting.business.channel.control.ChannelConfigRepository
import com.sonrisa.alerting.business.channel.entity.ChannelConfig
import com.sonrisa.alerting.business.channel.entity.DisabledReason
import org.springframework.data.mongodb.core.ReactiveMongoOperations
import org.springframework.data.mongodb.core.query.Criteria
import org.springframework.data.mongodb.core.query.Query
import org.springframework.data.mongodb.core.query.Update
import org.springframework.stereotype.Repository
import reactor.core.publisher.Flux
import reactor.core.publisher.Mono

@Repository
class MongoChannelConfigRepository(private val mongo: ReactiveMongoOperations) : ChannelConfigRepository {

    override fun insert(channel: ChannelConfig): Mono<ChannelConfig> =
        mongo.insert(ChannelConfigDocument.from(channel)).map(ChannelConfigDocument::toEntity)

    override fun findByUserId(userId: String): Flux<ChannelConfig> =
        mongo.find(byUser(userId), ChannelConfigDocument::class.java).map(ChannelConfigDocument::toEntity)

    override fun countByUserId(userId: String): Mono<Long> = mongo.count(byUser(userId), ChannelConfigDocument::class.java)

    override fun findByIds(ids: Collection<String>): Flux<ChannelConfig> =
        if (ids.isEmpty()) {
            Flux.empty()
        } else {
            mongo.find(Query(Criteria.where("_id").`in`(ids)), ChannelConfigDocument::class.java).map(ChannelConfigDocument::toEntity)
        }

    override fun findByUnsubscribeToken(token: String): Mono<ChannelConfig> =
        mongo.findOne(Query(Criteria.where("unsubscribeToken").`is`(token)), ChannelConfigDocument::class.java)
            .map(ChannelConfigDocument::toEntity)

    override fun disable(id: String, reason: DisabledReason): Mono<Void> =
        mongo.updateFirst(
            Query(Criteria.where("_id").`is`(id)),
            Update().set("enabled", false).set("disabledReason", reason),
            ChannelConfigDocument::class.java,
        ).then()

    private fun byUser(userId: String) = Query(Criteria.where("userId").`is`(userId))
}
