package com.devking.cricmvp.ui.home

import android.text.format.DateUtils
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.widget.TextViewCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.devking.cricmvp.R
import com.devking.cricmvp.databinding.ItemMatchBinding
import com.devking.cricmvp.domain.model.MatchStatus
import com.google.android.material.color.MaterialColors

/**
 * Draws the Home history list, one outlined card per match.
 *
 * MVVM role: part of the VIEW. It gets ready-made MatchRow objects and only binds them to views.
 *
 * ListAdapter + DiffUtil: on every new list it compares old and new rows on a background thread
 * and animates only what changed (a deleted card slides out; nothing else redraws).
 * The Java equivalent is the same class; only the syntax differs.
 *
 * KOTLIN NOTE - `(MatchRow) -> Unit` is a function type: "takes a MatchRow, returns nothing".
 * Java would need an interface such as `interface OnMatchClick { void onClick(MatchRow row); }`.
 */
class MatchHistoryAdapter(
    private val onClick: (MatchRow) -> Unit,
    private val onDelete: (MatchRow) -> Unit,
) : ListAdapter<MatchRow, MatchHistoryAdapter.Holder>(Diff) {

    /*
     * KOTLIN NOTE - `inner class` can read the outer class's members (onClick, onDelete).
     * A plain nested `class` in Kotlin is like a Java STATIC nested class and can't; Java's
     * default (non-static) inner class is what Kotlin calls `inner`.
     */
    inner class Holder(private val binding: ItemMatchBinding) : RecyclerView.ViewHolder(binding.root) {

        fun bind(row: MatchRow): Unit = with(binding) {
            val context = root.context
            date.text = DateUtils.formatDateTime(
                context, row.createdAt,
                DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH or DateUtils.FORMAT_SHOW_TIME,
            )
            // KOTLIN NOTE - `or` is the bitwise OR (Java's `|`). Kotlin spells bit operators as words.
            teamA.text = row.teamA
            teamB.text = row.teamB
            showScore(scoreA, row.scoreA)
            showScore(scoreB, row.scoreB)
            result.text = row.result

            val finished = row.status == MatchStatus.COMPLETED
            paintStatusStrip(row.status)
            result.setTextColor(
                if (finished) MaterialColors.getColor(root, com.google.android.material.R.attr.colorSecondary)
                else MaterialColors.getColor(root, com.google.android.material.R.attr.colorOnSurfaceVariant),
            )

            root.setOnClickListener { onClick(row) }
            root.setOnLongClickListener { onDelete(row); true }
            // Long-press is invisible to screen-reader users, so also offer "Delete match" as a
            // named accessibility action (TalkBack lists it in its actions menu).
            ViewCompat.addAccessibilityAction(root, context.getString(R.string.a11y_delete_match)) { _, _ ->
                onDelete(row); true
            }
        }

        /** A real score in the big Teko figures; "Yet to bat" as quiet body text, so it never outshouts a score. */
        private fun showScore(view: TextView, score: String?) {
            val context = view.context
            TextViewCompat.setTextAppearance(
                view,
                if (score != null) R.style.TextAppearance_CricMVP_TitleLarge else R.style.TextAppearance_CricMVP_BodyMedium,
            )
            view.setTextColor(
                MaterialColors.getColor(
                    view,
                    if (score != null) com.google.android.material.R.attr.colorOnSurface
                    else com.google.android.material.R.attr.colorOnSurfaceVariant,
                ),
            )
            view.text = score ?: context.getString(R.string.home_yet_to_bat)
        }

        // Green strip = finished, saffron = still in progress, grey = abandoned.
        private fun ItemMatchBinding.paintStatusStrip(status: MatchStatus) {
            val color = when {
                status == MatchStatus.COMPLETED -> R.color.india_green
                status == MatchStatus.IN_PROGRESS -> R.color.saffron
                else -> R.color.line_strong
            }
            statusStrip.setBackgroundColor(ContextCompat.getColor(root.context, color))
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemMatchBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        holder.bind(getItem(position))
    }

    /*
     * KOTLIN NOTE - `object Diff : ...` is a SINGLETON declared in one line.
     * Java: a static final instance of an anonymous DiffUtil.ItemCallback subclass.
     */
    private object Diff : DiffUtil.ItemCallback<MatchRow>() {
        override fun areItemsTheSame(old: MatchRow, new: MatchRow) = old.id == new.id
        // MatchRow is a data class, so `==` compares every field (Java: a hand-written equals()).
        override fun areContentsTheSame(old: MatchRow, new: MatchRow) = old == new
    }
}
