package com.sonrisa.alerting.integration.mongodb.channel

import com.sonrisa.alerting.business.channel.control.ChannelConfigRepository
import com.sonrisa.alerting.business.channel.entity.ChannelConfig
import org.springframework.data.mongodb.core.ReactiveMongoOperations
import org.springframework.data.mongodb.core.query.Criteria
import org.springframework.data.mongodb.core.query.Query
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

    private fun byUser(userId: String) = Query(Criteria.where("userId").`is`(userId))
}
