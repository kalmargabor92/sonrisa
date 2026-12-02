package com.sonrisa.alerting.business.channel.control

import com.sonrisa.alerting.business.channel.entity.ChannelConfig
import com.sonrisa.alerting.business.channel.entity.DisabledReason
import reactor.core.publisher.Flux
import reactor.core.publisher.Mono

/** Persistence port for channel configs; implemented in `integration.mongodb.channel`. */
interface ChannelConfigRepository {

    fun insert(channel: ChannelConfig): Mono<ChannelConfig>

    fun findByUserId(userId: String): Flux<ChannelConfig>

    fun countByUserId(userId: String): Mono<Long>

    fun findByIds(ids: Collection<String>): Flux<ChannelConfig>

    fun findByUnsubscribeToken(token: String): Mono<ChannelConfig>

    /** Sets `enabled = false` with [reason]. */
    fun disable(id: String, reason: DisabledReason): Mono<Void>
}
