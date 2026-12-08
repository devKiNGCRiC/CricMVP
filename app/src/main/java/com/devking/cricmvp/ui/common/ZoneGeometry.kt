package com.devking.cricmvp.ui.common

import com.devking.cricmvp.domain.model.ShotZone
import kotlin.math.atan2
import kotlin.math.floor

/**
 * Where each of the 8 shot zones sits on a drawn field. Shared by the zone picker (touch ->
 * zone) and the wagon wheel (zone -> direction of a ray), so both always agree.
 *
 * The picture: the pitch is vertical, the bowler is at the TOP, and a right-handed batter at the
 * centre faces up the screen. A right-hander's off side is then on the RIGHT:
 *
 *                 MID_ON | MID_OFF          (towards the bowler)
 *          MID_WICKET    |     COVER
 *        - - - - - - - - + - - - - - - - -  (square of the wicket)
 *          SQUARE_LEG    |     POINT
 *               FINE_LEG | THIRD_MAN        (behind the batter)
 *
 * Angles are in degrees, clockwise from straight up (towards the bowler), 0 until 360.
 * Each zone is a 45 degree slice; mid-off is 0..45, cover 45..90, and so on round the clock.
 *
 * MVVM role: a pure helper for custom VIEWS. No Android imports, so it is unit-tested on the JVM.
 * The app has no batting-hand setting yet, so everyone is drawn as a right-hander.
 */
object ZoneGeometry {

    private const val SLICE = 45f

    /** Zones in clockwise order, starting at straight up. */
    private val clockwise = listOf(
        ShotZone.MID_OFF, ShotZone.COVER, ShotZone.POINT, ShotZone.THIRD_MAN,
        ShotZone.FINE_LEG, ShotZone.SQUARE_LEG, ShotZone.MID_WICKET, ShotZone.MID_ON,
    )

    /** The centre of [zone]'s slice, e.g. 22.5 for mid-off, 112.5 for point. */
    fun angleFor(zone: ShotZone): Float = clockwise.indexOf(zone) * SLICE + SLICE / 2

    /** The angle of a point [dx], [dy] away from the centre, in screen pixels (y grows downwards). */
    fun angleOf(dx: Float, dy: Float): Float {
        // atan2(x, -y) measures from "up", clockwise. Java: Math.atan2 works the same way.
        val degrees = Math.toDegrees(atan2(dx.toDouble(), -dy.toDouble())).toFloat()
        return (degrees + 360f) % 360f
    }

    /** The zone a touch at [dx], [dy] from the centre falls in. Distance doesn't matter. */
    fun zoneAt(dx: Float, dy: Float): ShotZone {
        val index = floor(angleOf(dx, dy) / SLICE).toInt().coerceIn(0, clockwise.lastIndex)
        return clockwise[index]
    }

    /** The start angle of [zone]'s slice, for drawing the highlighted wedge. */
    fun startAngleFor(zone: ShotZone): Float = angleFor(zone) - SLICE / 2

    const val SLICE_DEGREES = SLICE
}
