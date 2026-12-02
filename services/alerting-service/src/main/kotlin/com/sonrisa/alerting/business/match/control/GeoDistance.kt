package com.sonrisa.alerting.business.match.control

import com.sonrisa.alerting.business.event.entity.GeoPoint
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Great-circle distance (haversine) on a sphere with the mean Earth radius. Accurate to ~0.5 %, enough for alert radii. */
object GeoDistance {

    private const val EARTH_RADIUS_KM = 6371.0

    fun km(a: GeoPoint, b: GeoPoint): Double {
        val dLat = Math.toRadians(b.latitude - a.latitude)
        val dLon = Math.toRadians(b.longitude - a.longitude)
        val h = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(a.latitude)) * cos(Math.toRadians(b.latitude)) * sin(dLon / 2).pow(2)
        return 2 * EARTH_RADIUS_KM * asin(sqrt(h))
    }
}
