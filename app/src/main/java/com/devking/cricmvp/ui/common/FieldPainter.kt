package com.devking.cricmvp.ui.common

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import androidx.core.content.ContextCompat
import com.devking.cricmvp.R

/**
 * Draws a cricket ground seen from above: outfield, the 30-yard circle, the pitch and the rope.
 * Shared by the zone picker and the wagon wheel so both show the same field.
 *
 * MVVM role: a VIEW helper. It only draws; it knows nothing about matches or shots.
 * The pitch is vertical with the bowler at the top, matching ZoneGeometry.
 */
class FieldPainter(context: Context) {

    private val density = context.resources.displayMetrics.density

    // KOTLIN NOTE - `Paint(Paint.ANTI_ALIAS_FLAG).apply { ... }` creates the object and sets its
    // properties in one expression. Java: Paint p = new Paint(...); p.setColor(...); ...
    private val grass = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ContextCompat.getColor(context, R.color.field_grass) }
    private val inner = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ContextCompat.getColor(context, R.color.field_grass_inner) }
    private val pitch = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ContextCompat.getColor(context, R.color.field_pitch) }
    private val rope = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = ContextCompat.getColor(context, R.color.white)
        alpha = 230
    }
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = ContextCompat.getColor(context, R.color.white)
        alpha = 110
    }
    private val pitchRect = RectF()

    /** Draw the ground as a circle of radius [r] around ([cx], [cy]). */
    fun draw(canvas: Canvas, cx: Float, cy: Float, r: Float) {
        // Thin lines on a small wheel, thicker on the big picker: scale with the radius.
        val stroke = (r / 70f).coerceIn(density, 2.5f * density)
        rope.strokeWidth = stroke
        ring.strokeWidth = stroke * 0.8f
        ring.pathEffect = DashPathEffect(floatArrayOf(stroke * 3, stroke * 3), 0f)

        canvas.drawCircle(cx, cy, r, grass)
        canvas.drawCircle(cx, cy, r * INNER_RING, inner)
        canvas.drawCircle(cx, cy, r * INNER_RING, ring)
        canvas.drawCircle(cx, cy, r - stroke / 2, rope)

        val halfW = r * PITCH_HALF_WIDTH
        val halfH = r * PITCH_HALF_LENGTH
        pitchRect.set(cx - halfW, cy - halfH, cx + halfW, cy + halfH)
        canvas.drawRoundRect(pitchRect, halfW / 3, halfW / 3, pitch)
    }

    companion object {
        const val INNER_RING = 0.5f        // the 30-yard circle, as a share of the radius
        const val PITCH_HALF_WIDTH = 0.045f
        const val PITCH_HALF_LENGTH = 0.15f
    }
}
