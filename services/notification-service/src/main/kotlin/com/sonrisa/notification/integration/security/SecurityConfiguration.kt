package com.sonrisa.notification.integration.security

import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpStatus
import org.springframework.security.config.web.server.ServerHttpSecurity
import org.springframework.security.core.userdetails.ReactiveUserDetailsService
import org.springframework.security.core.userdetails.User
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.security.web.server.SecurityWebFilterChain
import org.springframework.security.web.server.authentication.HttpStatusServerEntryPoint
import reactor.core.publisher.Mono

/**
 * ADR-005: HTTP Basic, `/api/admin/**` needs ADMIN. This service has no user store, so it knows only the admin from
 * `ADMIN_EMAIL` / `ADMIN_PASSWORD` (the same values alerting-service seeds). Without a password, every admin call is 401.
 */
@Configuration
class SecurityConfiguration {

    @Bean
    fun passwordEncoder(): PasswordEncoder = BCryptPasswordEncoder()

    @Bean
    fun securityFilterChain(http: ServerHttpSecurity): SecurityWebFilterChain {
        val unauthorized = HttpStatusServerEntryPoint(HttpStatus.UNAUTHORIZED)
        return http
            .csrf { it.disable() }
            .formLogin { it.disable() }
            .logout { it.disable() }
            // No WWW-Authenticate header, so browsers don't cache the credentials (ADR-005).
            .httpBasic { it.authenticationEntryPoint(unauthorized) }
            .exceptionHandling { it.authenticationEntryPoint(unauthorized) }
            .authorizeExchange {
                it.pathMatchers("/actuator/health/**").permitAll()
                it.pathMatchers("/api/admin/**").hasRole("ADMIN")
                it.anyExchange().denyAll()
            }
            .build()
    }

    @Bean
    fun adminUserDetailsService(
        encoder: PasswordEncoder,
        @Value("\${notification.admin.email:}") email: String,
        @Value("\${notification.admin.password:}") password: String,
    ): ReactiveUserDetailsService {
        if (email.isBlank() || password.isBlank()) {
            log.warn("ADMIN_EMAIL / ADMIN_PASSWORD not set: admin endpoints reject every request")
            return ReactiveUserDetailsService { Mono.empty() }
        }
        val admin = User.withUsername(email.trim().lowercase()).password(encoder.encode(password)).roles("ADMIN").build()
        return ReactiveUserDetailsService { name -> if (name.trim().lowercase() == admin.username) Mono.just(admin) else Mono.empty() }
    }

    private companion object {
        val log = LoggerFactory.getLogger(SecurityConfiguration::class.java)
    }
}
