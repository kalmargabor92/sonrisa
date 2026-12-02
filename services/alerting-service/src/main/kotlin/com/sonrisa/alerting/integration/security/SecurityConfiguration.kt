package com.sonrisa.alerting.integration.security

import com.sonrisa.alerting.business.user.control.UserRepository
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.security.config.web.server.ServerHttpSecurity
import org.springframework.security.core.userdetails.ReactiveUserDetailsService
import org.springframework.security.core.userdetails.User
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.security.web.server.SecurityWebFilterChain
import org.springframework.security.web.server.authentication.HttpStatusServerEntryPoint

/**
 * ADR-005: HTTP Basic against the `users` collection. `/api/admin/**` needs ADMIN (US-02);
 * registration, unsubscribe links and health are public. bcrypt checks run on `boundedElastic`
 * (default scheduler of Spring's reactive authentication manager), not on the event loop.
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
            // No WWW-Authenticate header, so browsers don't show their own login dialog for the admin UI.
            .httpBasic { it.authenticationEntryPoint(unauthorized) }
            .exceptionHandling { it.authenticationEntryPoint(unauthorized) }
            .authorizeExchange {
                it.pathMatchers(HttpMethod.POST, "/api/auth/register").permitAll()
                it.pathMatchers("/unsubscribe/**", "/actuator/health/**").permitAll()
                it.pathMatchers("/api/admin/**").hasRole("ADMIN")
                it.anyExchange().authenticated()
            }
            .build()
    }

    /** Usernames are emails, looked up trimmed and lower-case like registration stores them. */
    @Bean
    fun userDetailsService(users: UserRepository): ReactiveUserDetailsService =
        ReactiveUserDetailsService { name ->
            users.findByEmail(name.trim().lowercase())
                .map { User.withUsername(it.email).password(it.passwordHash).roles(it.role.name).build() }
        }
}
