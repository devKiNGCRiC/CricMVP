package com.devking.cricmvp.ui.scoring

import com.devking.cricmvp.domain.model.Delivery
import com.devking.cricmvp.domain.model.InningsState
import com.devking.cricmvp.domain.model.MatchConfig
import com.devking.cricmvp.domain.model.MatchState
import com.devking.cricmvp.domain.model.MatchStatus
import com.devking.cricmvp.domain.model.Phase
import com.devking.cricmvp.domain.model.Player
import com.devking.cricmvp.domain.model.Team

/**
 * Everything the Scoring screen draws, in one immutable object.
 *
 * MVVM role: the ViewModel builds a new one after every change; the Fragment only reads it.
 * The heavy lifting (score, overs, who is on strike) is already done by ScoringEngine and sits in
 * `match`. The helpers below just answer small questions the screen and sheets keep asking.
 */
data class ScoringUiState(
    val loading: Boolean = true,
    val config: MatchConfig? = null,
    val players: List<Player> = emptyList(),
    val match: MatchState? = null,
    val status: MatchStatus = MatchStatus.IN_PROGRESS,
    val resultText: String? = null,
    val logSize: Int = 0,         // changes on every saved ball/event; used to open each sheet once
    val isBusy: Boolean = false,  // true while a tap is being saved
    val zoneBall: Delivery? = null, // Pro mode: the ball waiting for "where did it go?"
) {
    /** Id of the ball waiting for its zone, or null when nothing is being asked. */
    val zoneFor: Long? get() = zoneBall?.id

    val phase: Phase? get() = match?.phase
    val innings: InningsState? get() = match?.current
    val canUndo: Boolean get() = logSize > 0 && status != MatchStatus.ABANDONED

    /** The run buttons work only when a ball can actually be bowled. */
    val canScore: Boolean get() = !isBusy && status == MatchStatus.IN_PROGRESS && phase == Phase.IN_PLAY

    fun name(id: Long?): String = players.firstOrNull { it.id == id }?.name.orEmpty()

    fun team(team: Team): List<Player> = players.filter { it.team == team }

    /** The side batting next: the current one, or the other one during the innings break. */
    val nextBattingTeam: Team?
        get() {
            val now = innings ?: return null
            return if (phase == Phase.INNINGS_BREAK) now.battingTeam.other() else now.battingTeam
        }

    /** Batters who can still come in: not out, and not already at the crease. Retired hurt may return. */
    fun availableBatters(): List<Player> {
        val now = innings ?: return emptyList()
        val outIds = now.batting.filter { it.isOut }.map { it.playerId }.toSet()
        val atCrease = setOfNotNull(now.strikerId, now.nonStrikerId)
        return team(now.battingTeam).filter { it.id !in outIds && it.id !in atCrease }
    }
}
