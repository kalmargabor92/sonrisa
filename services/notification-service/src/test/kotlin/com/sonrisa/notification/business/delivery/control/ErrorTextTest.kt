package com.sonrisa.notification.business.delivery.control

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class ErrorTextTest {

    @Test
    fun `AC-22_3 setting values are replaced and the text is truncated`() {
        ErrorText.safe("550 anna@example.com unknown", listOf("anna@example.com", "")) shouldBe "550 *** unknown"
        ErrorText.safe("x".repeat(1000), emptyList()).length shouldBe ErrorText.MAX_LENGTH
    }
}
