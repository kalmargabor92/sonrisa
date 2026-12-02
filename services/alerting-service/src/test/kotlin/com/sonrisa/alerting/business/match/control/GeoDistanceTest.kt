package com.sonrisa.alerting.business.match.control

import com.sonrisa.alerting.business.event.entity.GeoPoint
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class GeoDistanceTest {

    private val budapest = GeoPoint(47.50, 19.04)

    @Test
    fun `AC-20_3 fixture points are about 300 km and 800 km north of Budapest`() {
        GeoDistance.km(budapest, GeoPoint(50.20, 19.04)) shouldBe (300.0 plusOrMinus 2.0)
        GeoDistance.km(budapest, GeoPoint(54.70, 19.04)) shouldBe (800.0 plusOrMinus 2.0)
    }

    @Test
    fun `Budapest to Vienna is about 215 km`() {
        GeoDistance.km(budapest, GeoPoint(48.2082, 16.3738)) shouldBe (215.0 plusOrMinus 5.0)
    }

    @Test
    fun `distance is symmetric and zero for the same point`() {
        val tokyo = GeoPoint(35.68, 139.69)
        GeoDistance.km(budapest, budapest) shouldBe 0.0
        GeoDistance.km(budapest, tokyo) shouldBe (GeoDistance.km(tokyo, budapest) plusOrMinus 1e-9)
    }

    @Test
    fun `crossing the antimeridian uses the short way`() {
        GeoDistance.km(GeoPoint(0.0, 179.5), GeoPoint(0.0, -179.5)) shouldBe (111.2 plusOrMinus 0.5)
    }
}
