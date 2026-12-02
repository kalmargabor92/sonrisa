package com.sonrisa.alerting.business.user.boundary

import com.sonrisa.alerting.business.user.control.Registration
import com.sonrisa.alerting.business.user.control.UserService
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.server.ResponseStatusException
import reactor.core.publisher.Mono

/** US-03, public. Login is HTTP Basic on every request (ADR-005); see `AuthController`. */
@RestController
@RequestMapping("/api/auth")
class RegistrationController(private val users: UserService) {

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    fun register(@RequestBody request: RegisterRequest): Mono<UserResponse> =
        users.register(request.email, request.password).map { result ->
            when (result) {
                is Registration.Registered -> UserResponse.from(result.user)
                is Registration.Invalid -> throw ResponseStatusException(HttpStatus.BAD_REQUEST, result.reason)
                Registration.EmailTaken -> throw ResponseStatusException(HttpStatus.CONFLICT, "email is already registered")
            }
        }
}
