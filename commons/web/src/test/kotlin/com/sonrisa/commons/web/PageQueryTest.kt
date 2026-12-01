package com.sonrisa.commons.web

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException

class PageQueryTest {

    @Test
    fun `AC-26_1 default page size is 50`() {
        PageQuery.of(null, null) shouldBe PageQuery(page = 0, size = 50)
    }

    @Test
    fun `offset is page times size`() {
        PageQuery.of(page = 2, size = 50).offset shouldBe 100L
    }

    @Test
    fun `negative page is rejected with 400`() {
        shouldThrow<ResponseStatusException> { PageQuery.of(page = -1, size = null) }
            .statusCode shouldBe HttpStatus.BAD_REQUEST
    }

    @Test
    fun `size outside 1 to 100 is rejected with 400`() {
        listOf(0, 101).forEach { size ->
            shouldThrow<ResponseStatusException> { PageQuery.of(page = null, size = size) }
                .statusCode shouldBe HttpStatus.BAD_REQUEST
        }
    }
}
