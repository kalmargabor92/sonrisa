package com.sonrisa.alerting.business.user.control

import com.sonrisa.alerting.business.channel.control.ChannelConfigRepository
import com.sonrisa.alerting.business.channel.entity.ChannelConfig
import com.sonrisa.alerting.business.rule.control.RuleRepository
import com.sonrisa.alerting.business.rule.entity.AlertRule
import com.sonrisa.alerting.business.user.entity.User
import com.sonrisa.commons.web.PageQuery
import com.sonrisa.commons.web.PageResponse
import org.springframework.stereotype.Service
import reactor.core.publisher.Flux
import reactor.core.publisher.Mono

data class UserSummary(val user: User, val ruleCount: Long, val channelCount: Long)

data class UserDetail(val user: User, val rules: List<AlertRule>, val channels: List<ChannelConfig>)

/** Read-only admin views of users (US-28). There are no write operations by design (AC-28.3). */
@Service
class AdminUserQueryService(
    private val users: UserRepository,
    private val rules: RuleRepository,
    private val channels: ChannelConfigRepository,
) {

    /** Two count queries per user on the page (max 100). Fine at POC scale; an aggregation would replace it later. */
    fun list(page: PageQuery): Mono<PageResponse<UserSummary>> =
        users.findPage(page).flatMap { result ->
            Flux.fromIterable(result.items)
                .concatMap { user -> summary(user) }
                .collectList()
                .map { summaries -> PageResponse(summaries, result.page, result.size, result.total) }
        }

    fun detail(id: String): Mono<UserDetail> =
        users.findById(id).flatMap { user ->
            Mono.zip(rules.findByUserId(id).collectList(), channels.findByUserId(id).collectList())
                .map { UserDetail(user, it.t1, it.t2) }
        }

    private fun summary(user: User): Mono<UserSummary> {
        val id = requireNotNull(user.id)
        return Mono.zip(rules.countByUserId(id), channels.countByUserId(id))
            .map { UserSummary(user, it.t1, it.t2) }
    }
}
