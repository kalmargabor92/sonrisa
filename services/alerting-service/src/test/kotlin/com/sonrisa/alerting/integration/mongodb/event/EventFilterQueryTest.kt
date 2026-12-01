package com.sonrisa.alerting.integration.mongodb.event

import com.sonrisa.alerting.business.event.entity.EventCategory
import com.sonrisa.alerting.business.event.entity.EventFilter
import io.kotest.matchers.shouldBe
import org.bson.Document
import org.junit.jupiter.api.Test

class EventFilterQueryTest {

    @Test
    fun `empty filter matches every event`() {
        EventFilter().toQuery().queryObject shouldBe Document()
    }

    @Test
    fun `AC-26_2 category and source are both applied`() {
        EventFilter(EventCategory.EARTHQUAKE, "USGS").toQuery().queryObject shouldBe
            Document(mapOf("category" to EventCategory.EARTHQUAKE, "source" to "USGS"))
    }
}
