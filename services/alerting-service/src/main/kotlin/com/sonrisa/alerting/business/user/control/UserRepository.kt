package com.sonrisa.alerting.business.user.control

import com.sonrisa.alerting.business.user.entity.Role
import com.sonrisa.alerting.business.user.entity.User
import com.sonrisa.commons.web.PageQuery
import com.sonrisa.commons.web.PageResponse
import reactor.core.publisher.Mono

/** Persistence port for users; implemented in `integration.mongodb.user`. */
interface UserRepository {

    /** Saves [user], or completes empty if the email is already taken (AC-03.2, unique index). */
    fun insertIfAbsent(user: User): Mono<User>

    fun findById(id: String): Mono<User>

    /** [email] as stored: trimmed and lower-case. */
    fun findByEmail(email: String): Mono<User>

    fun existsByRole(role: Role): Mono<Boolean>

    /** Oldest first by `createdAt`. */
    fun findPage(page: PageQuery): Mono<PageResponse<User>>
}
