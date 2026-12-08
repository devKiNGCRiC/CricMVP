package com.devking.cricmvp.ui.common

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.devking.cricmvp.R
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A wagon wheel: the field from above with one line per shot, from the batter to where it went.
 *
 *  - Fours and sixes run all the way to the rope (yellow and saffron, like the ball chips).
 *  - Ones, twos and threes are shorter the fewer runs they made (white).
 *  - A catch (0 runs with a zone) is red and ends with a dot, where the fielder took it.
 *
 * Shots in the same zone fan out a little, so five cover drives show as five lines, not one.
 * Used on the scorecard (one per batter) and, small, on Pro player cards.
 *
 * MVVM role: a custom VIEW. It is given ready data with [setShots] and only draws.
 *
 * KOTLIN NOTE - `@JvmOverloads constructor(...)` makes Kotlin generate the 1-, 2- and 3-argument
 * Java constructors that Android calls when it inflates a View from XML. Without it you'd write
 * all three by hand, as in Java.
 */
class WagonWheelView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : View(context, attrs, defStyleAttr) {

    private val field = FieldPainter(context)
    private var shots: List<Shot> = emptyList()

    private val density = resources.displayMetrics.density
    private val rayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val four = ContextCompat.getColor(context, R.color.ball_four)
    private val six = ContextCompat.getColor(context, R.color.ball_six)
    private val caught = ContextCompat.getColor(context, R.color.ball_wicket)
    private val other = ContextCompat.getColor(context, R.color.white)

    /** Draw these shots, in the order played. Each is (zone, runs off the bat). */
    fun setShots(shots: List<Shot>) {
        this.shots = shots
        invalidate()
    }

    /** Always square: as wide as it is allowed to be, and that tall. */
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = resolveSize(suggestedMinimumWidth, widthMeasureSpec)
        val h = resolveSize(suggestedMinimumHeight, heightMeasureSpec)
        val size = if (MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.UNSPECIFIED) w else min(w, h)
        setMeasuredDimension(size, size)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val r = min(width - paddingLeft - paddingRight, height - paddingTop - paddingBottom) / 2f
        if (r <= 0f) return
        val cx = paddingLeft + (width - paddingLeft - paddingRight) / 2f
        val cy = paddingTop + (height - paddingTop - paddingBottom) / 2f
        field.draw(canvas, cx, cy, r)

        // The batter stands at the bottom end of the pitch, so lines start there, not at the centre.
        val batterY = r * FieldPainter.PITCH_HALF_LENGTH * 0.8f
        rayPaint.strokeWidth = (r / 30f).coerceIn(1.6f * density, 3.5f * density)
        val dotRadius = rayPaint.strokeWidth * 1.4f

        // KOTLIN NOTE - `groupBy { it.first }` makes zone -> its shots; the fan-out needs each
        // shot's position within its own zone.
        for ((zone, inZone) in shots.groupBy { it.first }) {
            inZone.forEachIndexed { i, (_, runs) ->
                val spread = if (inZone.size == 1) 0f else (i / (inZone.size - 1f) * 2f - 1f) * MAX_FAN
                val angle = Math.toRadians((ZoneGeometry.angleFor(zone) + spread).toDouble())
                val dx = sin(angle).toFloat()
                val dy = -cos(angle).toFloat()
                // How far along the line, from the batter, to reach `reach * r` from the centre.
                val reach = reachFor(runs) * r
                val b = dy * batterY
                val t = -b + sqrt(b * b - batterY * batterY + reach * reach)
                val endX = cx + dx * t
                val endY = cy + batterY + dy * t

                rayPaint.color = colorFor(runs)
                canvas.drawLine(cx, cy + batterY, endX, endY, rayPaint)
                if (runs == 0) {
                    dotPaint.color = caught
                    canvas.drawCircle(endX, endY, dotRadius, dotPaint)
                }
            }
        }
    }

    private fun colorFor(runs: Int): Int = when (runs) {
        0 -> caught
        4 -> four
        6 -> six
        else -> other
    }

    /** How far out a shot ends, as a share of the radius. Boundaries touch the rope. */
    private fun reachFor(runs: Int): Float = when (runs) {
        0 -> 0.62f
        1 -> 0.38f
        2 -> 0.54f
        3 -> 0.7f
        4, 6 -> 0.97f
        else -> 0.82f
    }

    private companion object {
        const val MAX_FAN = 16f // degrees either side of the zone's centre line
    }
}
