package com.sonrisa.alerting.business.user.boundary

import com.sonrisa.alerting.business.user.entity.Role
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import reactor.core.publisher.Mono

data class MeResponse(val email: String, val role: Role)

/** AC-01.1: with HTTP Basic there is no login call; the admin UI checks the credentials with `/me`. */
@RestController
@RequestMapping("/api/auth")
class AuthController {

    @GetMapping("/me")
    fun me(authentication: Authentication): Mono<MeResponse> {
        val role = if (authentication.authorities.any { it.authority == "ROLE_ADMIN" }) Role.ADMIN else Role.USER
        return Mono.just(MeResponse(authentication.name, role))
    }
}
