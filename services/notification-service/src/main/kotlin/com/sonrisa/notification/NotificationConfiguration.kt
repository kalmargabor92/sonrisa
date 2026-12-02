package com.sonrisa.notification

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import java.time.Clock

@Configuration
class NotificationConfiguration {

    /** UTC (NFR-04); a bean so tests can pin time. */
    @Bean
    fun clock(): Clock = Clock.systemUTC()
}
