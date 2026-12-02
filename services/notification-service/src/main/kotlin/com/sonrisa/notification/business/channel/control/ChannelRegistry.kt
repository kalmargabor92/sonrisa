package com.sonrisa.notification.business.channel.control

import org.springframework.stereotype.Component

/** All enabled adapters, keyed by type. No enum or `when` over types anywhere else (ADR-008 §4). */
@Component
class ChannelRegistry(adapters: List<ChannelAdapter>) {

    private val byType: Map<String, ChannelAdapter> = adapters.groupBy { it.type }.mapValues { (type, found) ->
        require(found.size == 1) { "more than one channel adapter for type $type" }
        found.single()
    }

    val types: Set<String> get() = byType.keys

    /** `null` means "unsupported channel type" (AC-07.7). */
    fun find(type: String): ChannelAdapter? = byType[type]
}
