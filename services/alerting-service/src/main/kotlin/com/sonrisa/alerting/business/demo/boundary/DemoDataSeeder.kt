package com.sonrisa.alerting.business.demo.boundary

import com.sonrisa.alerting.business.demo.control.DemoDataService
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.stereotype.Component

/** Only with `alerting.demo.enabled=true` (`ALERTING_DEMO_ENABLED`); off by default and in tests. */
@Component
@ConditionalOnProperty(name = ["alerting.demo.enabled"], havingValue = "true")
class DemoDataSeeder(
    private val demo: DemoDataService,
    @Value("\${alerting.demo.user-email}") private val userEmail: String,
    @Value("\${alerting.demo.user-password}") private val userPassword: String,
    @Value("\${alerting.demo.alert-email}") private val alertEmail: String,
) : ApplicationRunner {

    override fun run(args: ApplicationArguments) {
        demo.seed(userEmail, userPassword, alertEmail).block()
    }
}
