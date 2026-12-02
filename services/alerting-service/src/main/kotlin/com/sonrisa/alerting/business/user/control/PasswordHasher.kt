package com.sonrisa.alerting.business.user.control

import reactor.core.publisher.Mono

/** Port for password hashing; the bcrypt implementation lives in `integration.security`. */
fun interface PasswordHasher {
    fun hash(rawPassword: String): Mono<String>
}
