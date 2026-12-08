package com.devking.cricmvp.ui.scoring

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.os.Bundle
import android.util.AttributeSet
import android.util.TypedValue
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import androidx.customview.widget.ExploreByTouchHelper
import com.devking.cricmvp.R
import com.devking.cricmvp.domain.model.ShotZone
import com.devking.cricmvp.ui.common.FieldPainter
import com.devking.cricmvp.ui.common.ZoneGeometry
import com.devking.cricmvp.ui.common.labelRes
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/**
 * The field split into 8 named zones. Tap a zone to say where the shot went.
 *
 * Touch: pressing lights up the zone under the finger, sliding moves the light, lifting picks it.
 * The pitch in the middle is a dead spot, so a tap there picks nothing.
 *
 * Accessibility: a custom drawing is invisible to TalkBack, so ExploreByTouchHelper exposes the
 * 8 zones as "virtual views": each one is announced by name and can be double-tapped.
 * (Material: every touch target must be reachable without sight; Android accessibility guide.)
 *
 * MVVM role: a custom VIEW. It reports the pick through [onZonePicked]; the sheet passes it on.
 */
class ZonePickerView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : View(context, attrs, defStyleAttr) {

    /** Called once when the user picks a zone. */
    var onZonePicked: ((ShotZone) -> Unit)? = null

    private val field = FieldPainter(context)
    private var pressed: ShotZone? = null

    private val divider = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = ContextCompat.getColor(context, R.color.white)
        alpha = 90
        strokeWidth = resources.displayMetrics.density
    }
    private val highlight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.saffron)
        alpha = 150
    }
    // Declared before `label`: property initializers run top to bottom, like Java field initializers.
    private val maxLabelSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 14f, resources.displayMetrics)

    private val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.white)
        textAlign = Paint.Align.CENTER
        textSize = maxLabelSize
        typeface = ResourcesCompat.getFont(context, R.font.hind_semibold)
    }
    private val oval = RectF()

    private val a11y = ZoneAccessibility()

    init {
        ViewCompat.setAccessibilityDelegate(this, a11y)
        contentDescription = context.getString(R.string.a11y_zone_picker)
    }

    // ---------------------------------------------------------------- geometry

    private val radius get() = min(width - paddingLeft - paddingRight, height - paddingTop - paddingBottom) / 2f
    private val cx get() = paddingLeft + (width - paddingLeft - paddingRight) / 2f
    private val cy get() = paddingTop + (height - paddingTop - paddingBottom) / 2f

    /** The zone under ([x], [y]), or null outside the field or on the pitch. */
    private fun zoneAtPoint(x: Float, y: Float): ShotZone? {
        val dx = x - cx
        val dy = y - cy
        val distance = hypot(dx, dy)
        if (distance > radius || distance < radius * DEAD_CENTRE) return null
        return ZoneGeometry.zoneAt(dx, dy)
    }

    /** Where a zone's name is written: on its centre line, a little outside the 30-yard circle. */
    private fun labelPoint(zone: ShotZone): Pair<Float, Float> {
        val angle = Math.toRadians(ZoneGeometry.angleFor(zone).toDouble())
        val r = radius * LABEL_AT
        return (cx + sin(angle) * r).toFloat() to (cy - cos(angle) * r).toFloat()
    }

    // ---------------------------------------------------------------- drawing

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = resolveSize(suggestedMinimumWidth, widthMeasureSpec)
        val h = resolveSize(suggestedMinimumHeight, heightMeasureSpec)
        val size = if (MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.UNSPECIFIED) w else min(w, h)
        setMeasuredDimension(size, size)
    }

    /** Smaller field (landscape), smaller names, so "Square leg" stays inside the rope. */
    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        label.textSize = min(maxLabelSize, radius * LABEL_SIZE)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val r = radius
        if (r <= 0f) return
        field.draw(canvas, cx, cy, r)

        pressed?.let { zone ->
            oval.set(cx - r, cy - r, cx + r, cy + r)
            // Canvas angles start at 3 o'clock; ours start at 12 o'clock, hence the -90.
            canvas.drawArc(oval, ZoneGeometry.startAngleFor(zone) - 90f, ZoneGeometry.SLICE_DEGREES, true, highlight)
        }

        for (i in 0 until 8) {
            val angle = Math.toRadians((i * ZoneGeometry.SLICE_DEGREES).toDouble())
            val inner = r * DEAD_CENTRE
            canvas.drawLine(
                cx + (sin(angle) * inner).toFloat(), cy - (cos(angle) * inner).toFloat(),
                cx + (sin(angle) * r).toFloat(), cy - (cos(angle) * r).toFloat(),
                divider,
            )
        }

        for (zone in ShotZone.entries) {
            val (x, y) = labelPoint(zone)
            // Centre the text on the point vertically, not on its baseline.
            canvas.drawText(context.getString(zone.labelRes()), x, y - (label.ascent() + label.descent()) / 2, label)
        }
    }

    // ---------------------------------------------------------------- touch

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> setPressedZone(zoneAtPoint(event.x, event.y))
            MotionEvent.ACTION_UP -> {
                val zone = zoneAtPoint(event.x, event.y)
                setPressedZone(null)
                if (zone != null) {
                    performClick()
                    pick(zone)
                }
            }
            MotionEvent.ACTION_CANCEL -> setPressedZone(null)
        }
        return true
    }

    // Lint asks for this so accessibility services that "click" the view are handled too.
    override fun performClick(): Boolean = super.performClick()

    private fun setPressedZone(zone: ShotZone?) {
        if (zone == pressed) return
        pressed = zone
        invalidate()
    }

    private fun pick(zone: ShotZone) {
        onZonePicked?.invoke(zone)
        a11y.sendEventForVirtualView(zone.ordinal, android.view.accessibility.AccessibilityEvent.TYPE_VIEW_CLICKED)
    }

    override fun dispatchHoverEvent(event: MotionEvent): Boolean =
        a11y.dispatchHoverEvent(event) || super.dispatchHoverEvent(event)

    override fun dispatchKeyEvent(event: KeyEvent): Boolean =
        a11y.dispatchKeyEvent(event) || super.dispatchKeyEvent(event)

    override fun onFocusChanged(gainFocus: Boolean, direction: Int, previouslyFocusedRect: Rect?) {
        super.onFocusChanged(gainFocus, direction, previouslyFocusedRect)
        a11y.onFocusChanged(gainFocus, direction, previouslyFocusedRect)
    }

    /**
     * The 8 zones as TalkBack items. Virtual view id = the zone's ordinal.
     * KOTLIN NOTE - `inner class` can read the outer View's members (radius, labelPoint...).
     * A plain nested class could not; Java's non-static inner class works the same way.
     */
    private inner class ZoneAccessibility : ExploreByTouchHelper(this@ZonePickerView) {

        override fun getVirtualViewAt(x: Float, y: Float): Int = zoneAtPoint(x, y)?.ordinal ?: INVALID_ID

        override fun getVisibleVirtualViews(virtualViewIds: MutableList<Int>) {
            ShotZone.entries.forEach { virtualViewIds += it.ordinal }
        }

        override fun onPopulateNodeForVirtualView(virtualViewId: Int, node: AccessibilityNodeInfoCompat) {
            val zone = ShotZone.entries[virtualViewId]
            val (x, y) = labelPoint(zone)
            val half = (radius * 0.18f).toInt().coerceAtLeast(1)
            node.contentDescription = context.getString(zone.labelRes())
            node.setBoundsInParent(Rect(x.toInt() - half, y.toInt() - half, x.toInt() + half, y.toInt() + half))
            node.addAction(AccessibilityNodeInfoCompat.ACTION_CLICK)
        }

        override fun onPerformActionForVirtualView(virtualViewId: Int, action: Int, arguments: Bundle?): Boolean {
            if (action != AccessibilityNodeInfoCompat.ACTION_CLICK) return false
            pick(ShotZone.entries[virtualViewId])
            return true
        }
    }

    private companion object {
        const val DEAD_CENTRE = 0.14f // inside this share of the radius (the pitch) a tap picks nothing
        const val LABEL_AT = 0.74f    // labels sit at this share of the radius
        const val LABEL_SIZE = 0.1f   // label text size as a share of the radius (capped at 14sp)
    }
}
