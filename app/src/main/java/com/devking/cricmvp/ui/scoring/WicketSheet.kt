package com.devking.cricmvp.ui.scoring

import androidx.annotation.StringRes
import com.devking.cricmvp.R
import com.devking.cricmvp.domain.engine.WicketRules
import com.devking.cricmvp.domain.model.ScoringMode
import com.devking.cricmvp.domain.model.WicketDetail
import com.devking.cricmvp.domain.model.WicketType

/**
 * Record a wicket: what kind of ball it was, how out, who is out (run outs), runs completed
 * (run outs) and the fielder.
 *
 * The "how out" list comes from WicketRules.allowed(...): on a no-ball only a run out, on a wide
 * stumped or run out, and LBW disappears under the "No LBW" house rule. With one-tip-one-hand
 * on, a "One-tip catch" chip appears; it's recorded as CAUGHT so it counts as a catch everywhere.
 */
class WicketSheet : PickerSheet() {

    override fun setDefaults() {
        picks[BALL] = LEGAL
    }

    override fun buildSections() {
        binding.title.setText(R.string.sheet_wicket_title)
        val config = state.config ?: return
        val innings = state.innings ?: return

        section(
            BALL,
            R.string.sheet_wicket_ball,
            listOf(LEGAL to getString(R.string.ball_legal), WIDE to getString(R.string.ball_wide), NO_BALL to getString(R.string.ball_no_ball)),
            refresh = true,
        )

        val allowed = WicketRules.allowed(config, isWide = picks[BALL] == WIDE, isNoBall = picks[BALL] == NO_BALL)
        val typeOptions = buildList {
            for (type in allowed) {
                add(type.ordinal.toLong() to getString(labelOf(type)))
                if (type == WicketType.CAUGHT && config.oneTipOneHand) add(ONE_TIP to getString(R.string.wicket_one_tip))
            }
        }
        // A kind of ball can rule out the chosen dismissal (e.g. switching to no-ball): clear it.
        if (picks[TYPE] != null && typeOptions.none { it.first == picks[TYPE] }) picks.remove(TYPE)
        section(TYPE, R.string.sheet_how_out, typeOptions, refresh = true)

        val type = chosenType()
        if (type == WicketType.RUN_OUT) {
            if (picks[WHO] == null) innings.strikerId?.let { picks[WHO] = it }
            val atCrease = listOfNotNull(innings.strikerId, innings.nonStrikerId)
            section(WHO, R.string.sheet_who_out, atCrease.map { it to state.name(it) })
            if (picks[RUNS] == null) picks[RUNS] = 0
            section(RUNS, R.string.sheet_runs_completed, (0L..3L).map { it to it.toString() })
        }
        if (type == WicketType.CAUGHT || type == WicketType.RUN_OUT || type == WicketType.STUMPED) {
            val fielders = state.team(innings.battingTeam.other())
            section(FIELDER, R.string.sheet_fielder, fielders.map { it.id to it.name })
        }
        // Pro mode: which stump was hit (bowled) or would have been (LBW). Optional, not needed to confirm.
        if (config.scoringMode == ScoringMode.PRO && hasStump(type)) {
            section(STUMP, R.string.sheet_which_stump, WicketDetail.entries.map { it.ordinal.toLong() to getString(stumpLabel(it)) })
        }
    }

    private fun hasStump(type: WicketType?) = type == WicketType.BOWLED || type == WicketType.LBW

    private fun chosenType(): WicketType? = when (val id = picks[TYPE]) {
        null -> null
        ONE_TIP -> WicketType.CAUGHT
        else -> WicketType.entries[id.toInt()]
    }

    override fun isComplete() = chosenType() != null

    override fun onConfirm() {
        val type = chosenType() ?: return
        viewModel.recordWicket(
            type = type,
            dismissedId = picks[WHO],
            // A fielder picked earlier stays in `picks` if the type changes to, say, Bowled: drop it then.
            fielderId = picks[FIELDER].takeIf { type == WicketType.CAUGHT || type == WicketType.RUN_OUT || type == WicketType.STUMPED },
            runsCompleted = if (type == WicketType.RUN_OUT) (picks[RUNS] ?: 0).toInt() else 0,
            wide = picks[BALL] == WIDE,
            noBall = picks[BALL] == NO_BALL,
            detail = picks[STUMP]?.let { WicketDetail.entries[it.toInt()] }.takeIf { hasStump(type) },
        )
    }

    @StringRes
    private fun stumpLabel(detail: WicketDetail): Int = when (detail) {
        WicketDetail.OFF_STUMP -> R.string.stump_off
        WicketDetail.MIDDLE_STUMP -> R.string.stump_middle
        WicketDetail.LEG_STUMP -> R.string.stump_leg
    }

    @StringRes
    private fun labelOf(type: WicketType): Int = when (type) {
        WicketType.BOWLED -> R.string.wicket_bowled
        WicketType.CAUGHT -> R.string.wicket_caught
        WicketType.LBW -> R.string.wicket_lbw
        WicketType.RUN_OUT -> R.string.wicket_run_out
        WicketType.STUMPED -> R.string.wicket_stumped
        WicketType.HIT_WICKET -> R.string.wicket_hit_wicket
    }

    private companion object {
        const val BALL = "ball"
        const val TYPE = "type"
        const val WHO = "who"
        const val RUNS = "runs"
        const val FIELDER = "fielder"
        const val STUMP = "stump"
        const val LEGAL = 0L
        const val WIDE = 1L
        const val NO_BALL = 2L
        const val ONE_TIP = 100L
    }
}
