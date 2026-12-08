package com.devking.cricmvp.ui.common

import com.devking.cricmvp.domain.model.ShotZone
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

/**
 * The field as the zone picker draws it: bowler at the top, a right-handed batter facing up the
 * screen, so the off side (point, cover) is on the RIGHT and the leg side on the LEFT.
 * Screen y grows downwards, so "towards the bowler" is a negative dy.
 */
class ZoneGeometryTest {

    /** A point [radius] away from the centre, in the direction of [angle] (degrees clockwise from up). */
    private fun pointAt(angle: Float, radius: Float = 100f): Pair<Float, Float> {
        val rad = Math.toRadians(angle.toDouble())
        return (sin(rad) * radius).toFloat() to (-cos(rad) * radius).toFloat()
    }

    @Test
    fun everyZoneCentreMapsBackToItsZone() {
        for (zone in ShotZone.entries) {
            val (dx, dy) = pointAt(ZoneGeometry.angleFor(zone))
            assertEquals(zone, ZoneGeometry.zoneAt(dx, dy))
        }
    }

    @Test
    fun zoneCentresAre45DegreesApartAndAllDifferent() {
        val angles = ShotZone.entries.map { ZoneGeometry.angleFor(it) }.sorted()
        assertEquals(8, angles.distinct().size)
        angles.zipWithNext { a, b -> assertEquals(45f, b - a, 0.001f) }
        angles.forEach { assert(it in 0f..360f) }
    }

    @Test
    fun straightDownTheGroundSplitsMidOffAndMidOn() {
        assertEquals(ShotZone.MID_OFF, ZoneGeometry.zoneAt(10f, -100f)) // up and a little right
        assertEquals(ShotZone.MID_ON, ZoneGeometry.zoneAt(-10f, -100f)) // up and a little left
    }

    @Test
    fun offSideIsOnTheRightForARightHander() {
        assertEquals(ShotZone.COVER, ZoneGeometry.zoneAt(100f, -30f))
        assertEquals(ShotZone.POINT, ZoneGeometry.zoneAt(100f, 30f))
        assertEquals(ShotZone.THIRD_MAN, ZoneGeometry.zoneAt(30f, 100f)) // behind, off side
    }

    @Test
    fun legSideIsOnTheLeft() {
        assertEquals(ShotZone.MID_WICKET, ZoneGeometry.zoneAt(-100f, -30f))
        assertEquals(ShotZone.SQUARE_LEG, ZoneGeometry.zoneAt(-100f, 30f))
        assertEquals(ShotZone.FINE_LEG, ZoneGeometry.zoneAt(-30f, 100f)) // behind, leg side
    }

    @Test
    fun distanceFromTheCentreDoesNotMatter() {
        for (zone in ShotZone.entries) {
            val angle = ZoneGeometry.angleFor(zone)
            for (radius in listOf(5f, 50f, 500f)) {
                val (dx, dy) = pointAt(angle, radius)
                assertEquals(zone, ZoneGeometry.zoneAt(dx, dy))
            }
        }
    }
}
