package com.sonrisa.commons.web

import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException

/** Validated paging parameters for list endpoints (default 50 per page, AC-26.1). */
data class PageQuery(val page: Int, val size: Int) {
    val offset: Long get() = page.toLong() * size

    companion object {
        const val DEFAULT_SIZE = 50
        const val MAX_SIZE = 100

        fun of(page: Int?, size: Int?): PageQuery {
            val p = page ?: 0
            val s = size ?: DEFAULT_SIZE
            if (p < 0) throw badRequest("page must be >= 0")
            if (s !in 1..MAX_SIZE) throw badRequest("size must be between 1 and $MAX_SIZE")
            return PageQuery(p, s)
        }

        private fun badRequest(reason: String) = ResponseStatusException(HttpStatus.BAD_REQUEST, reason)
    }
}
