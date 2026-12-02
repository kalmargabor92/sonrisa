package com.sonrisa.alerting.business.channel.control

import com.sonrisa.alerting.business.channel.entity.ChannelConfig
import reactor.core.publisher.Flux
import reactor.core.publisher.Mono

/** Persistence port for channel configs; implemented in `integration.mongodb.channel`. */
interface ChannelConfigRepository {

    fun insert(channel: ChannelConfig): Mono<ChannelConfig>

    fun findByUserId(userId: String): Flux<ChannelConfig>

    fun countByUserId(userId: String): Mono<Long>
}
