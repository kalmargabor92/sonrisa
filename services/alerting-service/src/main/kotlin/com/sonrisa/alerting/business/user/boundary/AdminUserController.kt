package com.sonrisa.alerting.business.user.boundary

import com.sonrisa.alerting.business.user.control.AdminUserQueryService
import com.sonrisa.commons.web.PageQuery
import com.sonrisa.commons.web.PageResponse
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.server.ResponseStatusException
import reactor.core.publisher.Mono

/**
 * US-28, read-only: only GET endpoints, no user/rule/channel management (AC-28.3).
 * Not secured yet: ADMIN-only access comes with the auth slice (ADR-005).
 */
@RestController
@RequestMapping("/api/admin/users")
class AdminUserController(private val users: AdminUserQueryService) {

    @GetMapping
    fun list(@RequestParam page: Int?, @RequestParam size: Int?): Mono<PageResponse<UserSummaryResponse>> =
        users.list(PageQuery.of(page, size)).map { result -> result.map(UserSummaryResponse::from) }

    @GetMapping("/{id}")
    fun detail(@PathVariable id: String): Mono<UserDetailResponse> =
        users.detail(id)
            .map(UserDetailResponse::from)
            .switchIfEmpty(Mono.error { ResponseStatusException(HttpStatus.NOT_FOUND, "user not found") })
}
