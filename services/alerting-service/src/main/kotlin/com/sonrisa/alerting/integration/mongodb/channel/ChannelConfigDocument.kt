package com.sonrisa.alerting.integration.mongodb.channel

import com.sonrisa.alerting.business.channel.entity.ChannelConfig
import com.sonrisa.alerting.business.channel.entity.DisabledReason
import org.springframework.data.annotation.Id
import org.springframework.data.mongodb.core.index.Indexed
import org.springframework.data.mongodb.core.mapping.Document
import java.time.Instant

@Document("channel_configs")
data class ChannelConfigDocument(
    @Id val id: String? = null,
    @Indexed val userId: String,
    val type: String,
    val name: String,
    val settings: Map<String, String>,
    val enabled: Boolean,
    val disabledReason: DisabledReason? = null,
    @Indexed(unique = true) val unsubscribeToken: String,
    val createdAt: Instant,
) {
    fun toEntity() = ChannelConfig(
        id = id,
        userId = userId,
        type = type,
        name = name,
        settings = settings,
        enabled = enabled,
        disabledReason = disabledReason,
        unsubscribeToken = unsubscribeToken,
        createdAt = createdAt,
    )

    companion object {
        fun from(channel: ChannelConfig) = ChannelConfigDocument(
            id = channel.id,
            userId = channel.userId,
            type = channel.type,
            name = channel.name,
            settings = channel.settings,
            enabled = channel.enabled,
            disabledReason = channel.disabledReason,
            unsubscribeToken = channel.unsubscribeToken,
            createdAt = channel.createdAt,
        )
    }
}
