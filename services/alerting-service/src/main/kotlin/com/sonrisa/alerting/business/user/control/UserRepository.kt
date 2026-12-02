package com.sonrisa.alerting.business.user.control

import com.sonrisa.alerting.business.user.entity.User
import com.sonrisa.commons.web.PageQuery
import com.sonrisa.commons.web.PageResponse
import reactor.core.publisher.Mono

/** Persistence port for users; implemented in `integration.mongodb.user`. */
interface UserRepository {

    /** Saves [user], or completes empty if the email is already taken (AC-03.2, unique index). */
    fun insertIfAbsent(user: User): Mono<User>

    fun findById(id: String): Mono<User>

    /** Oldest first by `createdAt`. */
    fun findPage(page: PageQuery): Mono<PageResponse<User>>
}
