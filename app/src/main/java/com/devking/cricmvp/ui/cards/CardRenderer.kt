package com.devking.cricmvp.ui.cards

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.text.TextPaint
import android.util.DisplayMetrics
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.view.ContextThemeWrapper
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.graphics.createBitmap
import androidx.core.view.isVisible
import com.devking.cricmvp.R
import com.devking.cricmvp.databinding.ViewCardStatBinding
import com.devking.cricmvp.databinding.ViewPlayerCardBinding
import com.devking.cricmvp.domain.model.Team
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Turns a PlayerCardData into a 1080 x 1350 PNG and shares it.
 *
 * How the drawing works: we inflate view_player_card.xml OFF screen (never attached to a window),
 * measure and lay it out at an exact pixel size, then call `view.draw(canvas)` on a Canvas backed
 * by a Bitmap. That is how Android draws every screen anyway; we just point it at a bitmap.
 *
 * Why a fixed 480 dpi context: the layout is designed at 360 x 450 dp. At 480 dpi (density 3.0)
 * that is exactly 1080 x 1350 px, and with fontScale 1.0 the text can't overflow on a phone whose
 * user picked "huge" text. So every phone produces the identical image.
 *
 * MVVM role: a VIEW helper. No state; `object` because one instance is enough.
 */
object CardRenderer {
    const val WIDTH_PX = 1080
    const val HEIGHT_PX = 1350
    private const val CARD_DPI = DisplayMetrics.DENSITY_XXHIGH // 480 dpi -> 360 dp = 1080 px

    /** Draw [data] to a bitmap. [scale] < 1 makes a lighter preview (0.5 -> 540 x 675) for the pager. */
    fun render(context: Context, data: PlayerCardData, scale: Float = 1f): Bitmap {
        val cardContext = fixedDensity(context)
        val binding = ViewPlayerCardBinding.inflate(LayoutInflater.from(cardContext))
        bind(binding, data, cardContext)
        shrinkToFit(binding, cardContext)

        val root = binding.root
        root.measure(
            View.MeasureSpec.makeMeasureSpec(WIDTH_PX, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(HEIGHT_PX, View.MeasureSpec.EXACTLY),
        )
        root.layout(0, 0, WIDTH_PX, HEIGHT_PX)

        val bitmap = createBitmap((WIDTH_PX * scale).toInt(), (HEIGHT_PX * scale).toInt()) // androidx KTX: ARGB_8888 by default
        // KOTLIN NOTE - `Canvas(bitmap).apply { ... }`: configure the new object inside the block.
        Canvas(bitmap).apply {
            scale(scale, scale)
            root.draw(this)
        }
        return bitmap
    }

    /**
     * Save the card to cache/cards/card_<id>.png and open the system share sheet.
     * The file is handed over through FileProvider as a content:// URI with read permission only,
     * which is how Android lets another app (WhatsApp, Instagram...) read one private file safely.
     */
    suspend fun share(context: Context, bitmap: Bitmap, data: PlayerCardData) {
        // Writing a ~1 MB PNG takes a moment: do it on the IO thread pool, not the UI thread.
        // KOTLIN NOTE - `withContext(Dispatchers.IO) { }` runs the block on a background thread,
        // suspends until it finishes, and returns its last value; then we are back on the main
        // thread. Java: an ExecutorService plus a callback/Handler to come back to the UI.
        val file = withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "cards").apply { mkdirs() }
            File(dir, "card_${data.playerId}.png").also { file ->
                // KOTLIN NOTE - `use { }` closes the stream afterwards, even on error.
                // Java: try-with-resources, try (FileOutputStream out = ...) { ... }
                file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri(null, uri) // lets the chooser show a preview thumbnail
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, context.getString(R.string.share_card_chooser, data.name)))
    }

    private fun fixedDensity(context: Context): Context {
        val config = Configuration(context.resources.configuration).apply {
            densityDpi = CARD_DPI
            fontScale = 1f
        }
        // createConfigurationContext gives a context with no theme, so wrap it in the app theme.
        return ContextThemeWrapper(context.createConfigurationContext(config), R.style.Theme_CricMVP)
    }

    /**
     * Nothing may fall off the bottom of the card. Measure the content at its natural height; while
     * it is taller than the card, shrink the headline (the only flexible element), down to 48sp.
     * This covers every combination at once: a wagon wheel, a 2-line result, a long name.
     */
    private fun shrinkToFit(b: ViewPlayerCardBinding, context: Context) {
        val minPx = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 48f, context.resources.displayMetrics)
        val width = View.MeasureSpec.makeMeasureSpec(WIDTH_PX, View.MeasureSpec.EXACTLY)
        val natural = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        while (true) {
            b.content.measure(width, natural)
            val size = b.headline.textSize
            if (b.content.measuredHeight <= HEIGHT_PX || size <= minPx) return
            b.headline.setTextSize(TypedValue.COMPLEX_UNIT_PX, maxOf(minPx, size - 4f))
        }
    }

    /** The largest size from [maxPx] down to [minPx], in 1 px steps, at which [text] fits [widthPx]. */
    private fun fitTextSize(view: TextView, text: String, widthPx: Float, minPx: Float, maxPx: Float): Float {
        // KOTLIN NOTE - `TextPaint(view.paint)` copies the paint (font, letter spacing) so
        // measuring at trial sizes never changes the real view. Java: new TextPaint(view.getPaint()).
        val paint = TextPaint(view.paint)
        var size = maxPx
        while (size > minPx) {
            paint.textSize = size
            if (paint.measureText(text) <= widthPx) return size
            size -= 1f
        }
        return minPx
    }

    private fun bind(b: ViewPlayerCardBinding, data: PlayerCardData, context: Context) {
        val accent = ContextCompat.getColor(
            context,
            when {
                data.isPotm -> R.color.ball_four
                data.team == Team.A -> R.color.saffron
                else -> R.color.india_green_light
            },
        )
        b.cardRoot.setBackgroundResource(
            when {
                data.isPotm -> R.drawable.card_bg_potm
                data.team == Team.A -> R.drawable.card_bg_a
                else -> R.drawable.card_bg_b
            },
        )
        // Fit the headline in code, not with XML auto-size: auto-size does not support a
        // wrap_content height, and it measured the line at 100sp while drawing it smaller,
        // which pushed the footer off the card. "16* (3)" stays huge, "120* (64)" shrinks.
        val res = context.resources
        val maxPx = res.getDimension(
            if (data.isPotm) R.dimen.card_headline_max_potm else R.dimen.card_headline_max,
        )
        val minPx = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 48f, res.displayMetrics)
        val innerWidthPx = res.getDimension(R.dimen.card_width) - 2 * res.getDimension(R.dimen.card_padding_h)
        b.headline.setTextSize(TypedValue.COMPLEX_UNIT_PX, fitTextSize(b.headline, data.headline, innerWidthPx, minPx, maxPx))

        // The Player of the Match card: gold frame + ribbon top-left, team under the name.
        // Everyone else: team name top-left in the side's colour.
        b.potmFrame.isVisible = data.isPotm
        b.ribbon.isVisible = data.isPotm
        b.topSpace.isVisible = data.isPotm
        b.teamTop.isVisible = !data.isPotm
        b.team.isVisible = data.isPotm
        // Pro matches: a mini wagon wheel of this player's shots (bowlers who didn't bat have none).
        b.wheel.isVisible = data.shots.isNotEmpty()
        b.wheel.setShots(data.shots)
        b.teamTop.text = data.teamName
        b.teamTop.setTextColor(accent)
        b.team.text = data.teamName

        b.points.text = context.getString(R.string.card_points, data.points)
        b.headline.text = data.headline
        b.caption.text = data.caption
        b.caption.setTextColor(accent)
        b.name.text = data.name
        b.result.text = data.result
        b.matchLine.text = data.matchLine

        // Breakdown for the POTM (3 per row), otherwise the stats strip (one row of up to 4).
        val cells = if (data.isPotm) data.breakdown else data.stats
        val perRow = if (data.isPotm) 3 else 4
        b.strip.removeAllViews()
        // KOTLIN NOTE - `chunked(3)` splits a list into lists of 3 (the last may be shorter).
        cells.chunked(perRow).forEachIndexed { index, rowCells ->
            val row = android.widget.LinearLayout(context).apply {
                orientation = android.widget.LinearLayout.HORIZONTAL
                if (index > 0) setPadding(0, (10 * context.resources.displayMetrics.density).toInt(), 0, 0)
            }
            rowCells.forEach { cell ->
                ViewCardStatBinding.inflate(LayoutInflater.from(context), row, true).apply {
                    value.text = cell.value
                    label.text = cell.label
                    if (data.isPotm) value.setTextColor(accent)
                }
            }
            // Pad short rows with empty cells so columns line up across rows.
            repeat(perRow - rowCells.size) {
                row.addView(Space(context), android.widget.LinearLayout.LayoutParams(0, 0, 1f))
            }
            b.strip.addView(row, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
    }

    private class Space(context: Context) : View(context)
}
