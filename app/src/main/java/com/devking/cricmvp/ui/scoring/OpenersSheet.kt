package com.devking.cricmvp.ui.scoring

import com.devking.cricmvp.R
import com.devking.cricmvp.domain.model.Player

/**
 * Pick the two opening batters and the opening bowler, for innings 1 or innings 2.
 * The first two batters and first bowler are pre-selected, so a quick match starts in one tap.
 */
class OpenersSheet : PickerSheet() {

    private val batters: List<Player> get() = state.nextBattingTeam?.let { state.team(it) }.orEmpty()
    private val bowlers: List<Player> get() = state.nextBattingTeam?.let { state.team(it.other()) }.orEmpty()

    override fun setDefaults() {
        batters.getOrNull(0)?.let { picks[STRIKER] = it.id }
        batters.getOrNull(1)?.let { picks[NON_STRIKER] = it.id }
        bowlers.firstOrNull()?.let { picks[BOWLER] = it.id }
    }

    override fun buildSections() {
        binding.title.setText(R.string.sheet_openers_title)
        val striker = picks[STRIKER]
        section(STRIKER, R.string.sheet_striker, batters.map { it.id to it.name }, refresh = true)
        // The non-striker can't be the batter already chosen to face.
        if (picks[NON_STRIKER] == striker) picks.remove(NON_STRIKER)
        section(NON_STRIKER, R.string.sheet_non_striker, batters.filter { it.id != striker }.map { it.id to it.name })
        section(BOWLER, R.string.sheet_opening_bowler, bowlers.map { it.id to it.name })
    }

    override fun isComplete() =
        picks[STRIKER] != null && picks[NON_STRIKER] != null && picks[BOWLER] != null && picks[STRIKER] != picks[NON_STRIKER]

    override fun onConfirm() {
        // KOTLIN NOTE - `getValue(key)` = get, but throws if missing; isComplete() already checked.
        viewModel.chooseOpeners(picks.getValue(STRIKER), picks.getValue(NON_STRIKER), picks.getValue(BOWLER))
    }

    private companion object {
        const val STRIKER = "striker"
        const val NON_STRIKER = "nonStriker"
        const val BOWLER = "bowler"
    }
}
