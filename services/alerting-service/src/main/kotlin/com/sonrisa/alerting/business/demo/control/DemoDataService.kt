package com.sonrisa.alerting.business.demo.control

import com.sonrisa.alerting.business.channel.control.ChannelConfigRepository
import com.sonrisa.alerting.business.channel.entity.ChannelConfig
import com.sonrisa.alerting.business.rule.control.RuleRepository
import com.sonrisa.alerting.business.rule.entity.AlertRule
import com.sonrisa.alerting.business.rule.entity.EarthquakeCondition
import com.sonrisa.alerting.business.user.control.PasswordHasher
import com.sonrisa.alerting.business.user.control.UserRepository
import com.sonrisa.alerting.business.user.entity.Role
import com.sonrisa.alerting.business.user.entity.User
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import reactor.core.publisher.Mono
import java.time.Clock
import java.util.UUID

/**
 * Demo data, because the POC has no rule or channel API: one USER with an EMAIL channel and an
 * EARTHQUAKE rule (magnitude ≥ 6.0). Runs only once; an existing demo user is left as it is.
 */
@Service
class DemoDataService(
    private val users: UserRepository,
    private val channels: ChannelConfigRepository,
    private val rules: RuleRepository,
    private val hasher: PasswordHasher,
    private val clock: Clock,
) {

    fun seed(userEmail: String, password: String, alertAddress: String): Mono<Void> {
        val now = clock.instant()
        return hasher.hash(password)
            .flatMap { hash -> users.insertIfAbsent(User(email = userEmail.trim().lowercase(), passwordHash = hash, role = Role.USER, createdAt = now)) }
            .flatMap { user ->
                val userId = requireNotNull(user.id)
                channels.insert(
                    ChannelConfig(
                        userId = userId,
                        type = "EMAIL",
                        name = "Demo email",
                        settings = mapOf("address" to alertAddress),
                        unsubscribeToken = UUID.randomUUID().toString(),
                        createdAt = now,
                    ),
                ).flatMap { channel ->
                    rules.insert(
                        AlertRule(
                            userId = userId,
                            name = "Strong earthquakes",
                            condition = EarthquakeCondition(minMagnitude = DEMO_MIN_MAGNITUDE),
                            channelIds = listOf(requireNotNull(channel.id)),
                            createdAt = now,
                        ),
                    )
                }
            }
            .doOnNext { log.info("seeded demo user {} with an EMAIL channel to {}", userEmail, alertAddress) }
            .then()
    }

    private companion object {
        const val DEMO_MIN_MAGNITUDE = 6.0
        val log = LoggerFactory.getLogger(DemoDataService::class.java)
    }
}
