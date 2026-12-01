package com.sonrisa.notification.integration.mongodb.delivery

import com.sonrisa.notification.business.delivery.entity.DeliveryFilter
import com.sonrisa.notification.business.delivery.entity.DeliveryStatus
import io.kotest.matchers.shouldBe
import org.bson.Document
import org.junit.jupiter.api.Test

class DeliveryFilterQueryTest {

    @Test
    fun `empty filter matches every delivery`() {
        DeliveryFilter().toQuery().queryObject shouldBe Document()
    }

    @Test
    fun `AC-27_2 status and channel type are both applied`() {
        DeliveryFilter(DeliveryStatus.FAILED, "SLACK").toQuery().queryObject shouldBe
            Document(mapOf("status" to DeliveryStatus.FAILED, "channelType" to "SLACK"))
    }
}
