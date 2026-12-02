package com.sonrisa.alerting

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.scheduling.annotation.EnableScheduling
import java.time.Clock

@Configuration
@EnableScheduling
class AlertingConfiguration {

    /** UTC (NFR-04); a bean so tests can pin time. */
    @Bean
    fun clock(): Clock = Clock.systemUTC()
}
