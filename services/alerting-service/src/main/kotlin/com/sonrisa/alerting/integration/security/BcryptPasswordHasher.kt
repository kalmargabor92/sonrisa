package com.sonrisa.alerting.integration.security

import com.sonrisa.alerting.business.user.control.PasswordHasher
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.stereotype.Component
import reactor.core.publisher.Mono
import reactor.core.scheduler.Schedulers

/** bcrypt is CPU-heavy (~100 ms at strength 10), so it runs on `boundedElastic`, never on the Netty event loop (ADR-001). */
@Component
class BcryptPasswordHasher : PasswordHasher {

    private val encoder = BCryptPasswordEncoder()

    override fun hash(rawPassword: String): Mono<String> =
        Mono.fromCallable { requireNotNull(encoder.encode(rawPassword)) }.subscribeOn(Schedulers.boundedElastic())
}
