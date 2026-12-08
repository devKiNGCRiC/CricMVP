package com.devking.cricmvp.ui.scoring

import com.devking.cricmvp.R

/**
 * After a wicket or retirement: who comes in, and to which end.
 * The end is pre-selected from the engine (`vacantEndIsStrike`), which follows the current Laws:
 * the new batter takes the empty end. The scorer can change it (e.g. the batters crossed).
 */
class NewBatterSheet : PickerSheet() {

    override fun setDefaults() {
        state.availableBatters().firstOrNull()?.let { picks[BATTER] = it.id }
        val strike = state.innings?.vacantEndIsStrike ?: true
        picks[END] = if (strike) STRIKE_END else NON_STRIKE_END
    }

    override fun buildSections() {
        binding.title.setText(R.string.sheet_batter_title)
        section(BATTER, R.string.sheet_batter_title, state.availableBatters().map { it.id to it.name })
        section(
            END,
            R.string.sheet_batter_end,
            listOf(STRIKE_END to getString(R.string.end_strike), NON_STRIKE_END to getString(R.string.end_non_strike)),
        )
        offerUndo()
    }

    override fun isComplete() = picks[BATTER] != null && picks[END] != null

    override fun onConfirm() = viewModel.chooseBatter(picks.getValue(BATTER), onStrike = picks[END] == STRIKE_END)

    private companion object {
        const val BATTER = "batter"
        const val END = "end"
        const val STRIKE_END = 1L
        const val NON_STRIKE_END = 0L
    }
}
