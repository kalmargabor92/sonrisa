package com.sonrisa.alerting.business.user.control

import com.sonrisa.alerting.business.user.entity.Role
import com.sonrisa.alerting.business.user.entity.User
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import reactor.core.publisher.Mono
import java.time.Clock

sealed interface Registration {
    data class Registered(val user: User) : Registration
    data object EmailTaken : Registration
    data class Invalid(val reason: String) : Registration
}

/** US-03 self-registration. Profile editing, password reset and deletion are out of scope (AC-03.4). */
@Service
class UserService(
    private val users: UserRepository,
    private val hasher: PasswordHasher,
    private val clock: Clock,
) {

    /** There is no role parameter: every registration gets [Role.USER] (AC-03.3). */
    fun register(email: String?, password: String?): Mono<Registration> {
        val normalized = email?.trim()?.lowercase().orEmpty()
        val raw = password.orEmpty()
        return when {
            !EMAIL.matches(normalized) -> Mono.just(Registration.Invalid("email is not valid"))
            raw.length < MIN_PASSWORD_LENGTH ->
                Mono.just(Registration.Invalid("password must have at least $MIN_PASSWORD_LENGTH characters"))
            else -> hasher.hash(raw)
                .flatMap { hash -> users.insertIfAbsent(User(email = normalized, passwordHash = hash, role = Role.USER, createdAt = clock.instant())) }
                .map<Registration> { Registration.Registered(it) }
                .defaultIfEmpty(Registration.EmailTaken)
        }
    }

    /**
     * AC-02.4: inserts one ADMIN from configuration if none exists. Blank credentials only log a warning, so the
     * service still starts (tests, local runs without `ADMIN_PASSWORD`). An existing user with that email is not promoted.
     */
    fun seedAdmin(email: String, password: String): Mono<Void> {
        val normalized = email.trim().lowercase()
        if (normalized.isBlank() || password.isBlank()) {
            log.warn("ADMIN_EMAIL / ADMIN_PASSWORD not set: no admin account is seeded")
            return Mono.empty()
        }
        return users.existsByRole(Role.ADMIN)
            .filter { exists -> !exists }
            .flatMap { hasher.hash(password) }
            .flatMap { hash -> users.insertIfAbsent(User(email = normalized, passwordHash = hash, role = Role.ADMIN, createdAt = clock.instant())) }
            .doOnNext { log.info("seeded admin account {}", it.email) }
            .then()
    }

    private companion object {
        const val MIN_PASSWORD_LENGTH = 8
        val log = LoggerFactory.getLogger(UserService::class.java)

        // Deliberately simple: one @, no spaces, a dot in the domain. Real validation is the email channel's job.
        val EMAIL = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
    }
}
