package com.devking.cricmvp.ui.scoring

import com.devking.cricmvp.R

/** End of an over: pick who bowls next. The last over's bowler is left out (Laws: no two in a row). */
class BowlerSheet : PickerSheet() {

    override fun buildSections() {
        binding.title.setText(R.string.sheet_bowler_title)
        val innings = state.innings ?: return
        val last = innings.lastOverBowlerId
        help(last?.let { getString(R.string.sheet_bowler_help, state.name(it)) })
        val options = state.team(innings.battingTeam.other()).filter { it.id != last }
        section(BOWLER, R.string.sheet_bowler_title, options.map { it.id to it.name })
        offerUndo()
    }

    override fun isComplete() = picks[BOWLER] != null

    override fun onConfirm() = viewModel.chooseBowler(picks.getValue(BOWLER))

    private companion object {
        const val BOWLER = "bowler"
    }
}
