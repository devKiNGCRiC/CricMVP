package com.devking.cricmvp.ui.result

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.devking.cricmvp.CricMvpApp
import com.devking.cricmvp.R
import com.devking.cricmvp.data.MatchSnapshot
import com.devking.cricmvp.data.MatchStore
import com.devking.cricmvp.domain.engine.ScoringEngine
import com.devking.cricmvp.domain.engine.formatOvers
import com.devking.cricmvp.domain.model.MatchState
import com.devking.cricmvp.domain.model.MatchStatus
import com.devking.cricmvp.domain.potm.PlayerPoints
import com.devking.cricmvp.domain.potm.PotmCalculator
import com.devking.cricmvp.ui.common.StringProvider
import com.devking.cricmvp.ui.common.toText
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.util.Locale
import kotlin.math.abs
import kotlin.math.round

/** One line of the points breakdown, e.g. (Runs, "+30"). */
data class PointsRow(@StringRes val label: Int, val value: String)

data class PotmCard(
    val playerId: Long,
    val name: String,
    val team: String,
    val figures: String,        // "30 off 20, 2 for 10 in 2.0 ov"
    val total: String,          // "39"
    val rows: List<PointsRow>,  // only the parts that scored
)

/** A runner-up: name, team and points. */
data class Performer(val name: String, val team: String, val total: String)

data class ResultUiState(
    val loading: Boolean = true,
    val teamA: String = "",
    val teamB: String = "",
    val result: String = "",
    val scores: List<String> = emptyList(), // "Hojai Tigers 17/1 (2.0 ov)", in batting order
    val potm: PotmCard? = null,             // null for an abandoned match
    val others: List<Performer> = emptyList(),
)

/**
 * The result screen's ViewModel: who won, and who was the Player of the Match, with every point
 * of the formula shown so nobody has to take the choice on trust.
 *
 * MVVM role: replays the log (ScoringEngine), scores the players (PotmCalculator) and turns all of
 * it into text. The Player of the Match id saved with the result wins; if an older match has none
 * saved, it's worked out here with the same calculator.
 */
class ResultViewModel(
    savedStateHandle: SavedStateHandle,
    private val store: MatchStore,
    private val strings: StringProvider,
) : ViewModel() {

    private val matchId: Long = checkNotNull(savedStateHandle["matchId"])

    val uiState: StateFlow<ResultUiState> = store.observeMatch(matchId)
        .map { build(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ResultUiState())

    private fun build(snap: MatchSnapshot): ResultUiState {
        val state = ScoringEngine.replay(snap.config, snap.players, snap.log)
        val names = snap.players.associate { it.id to it.name }
        val points = PotmCalculator.calculate(state, snap.log)
        val potmId = if (snap.status != MatchStatus.COMPLETED) null
        else snap.potmPlayerId ?: PotmCalculator.playerOfTheMatch(state, snap.log, snap.players)
        val teamOf = { p: PlayerPoints -> p.team?.let { snap.config.teamName(it) }.orEmpty() }

        return ResultUiState(
            loading = false,
            teamA = snap.config.teamAName,
            teamB = snap.config.teamBName,
            result = snap.resultText ?: state.result.toText(strings, snap.config, snap.status),
            scores = state.innings.map {
                strings.get(R.string.result_innings_line, snap.config.teamName(it.battingTeam), it.runs, it.wickets, formatOvers(it.legalBalls))
            },
            potm = points.firstOrNull { it.playerId == potmId }?.let { p ->
                PotmCard(
                    playerId = p.playerId,
                    name = names[p.playerId].orEmpty(),
                    team = teamOf(p),
                    figures = figures(state, p.playerId),
                    total = formatPoints(p.total),
                    rows = p.breakdownRows(),
                )
            },
            // Runners-up: the next three with points above zero (0 off 0 isn't "in the running").
            others = points.filter { it.playerId != potmId && it.total >= 0.05 }.take(3).map {
                Performer(names[it.playerId].orEmpty(), teamOf(it), formatPoints(it.total))
            },
        )
    }

    /** The plain cricket figures behind the points: "30 off 20, 2 for 10 in 2.0 ov, 1 in the field". */
    private fun figures(state: MatchState, id: Long): String {
        val bat = state.innings.flatMap { it.batting }.filter { it.playerId == id }
        val bowl = state.innings.flatMap { it.bowling }.filter { it.playerId == id }
        val parts = buildList {
            if (bat.isNotEmpty()) add(strings.get(R.string.figures_batting, bat.sumOf { it.runs }, bat.sumOf { it.balls }))
            if (bowl.isNotEmpty()) add(
                strings.get(R.string.figures_bowling, bowl.sumOf { it.wickets }, bowl.sumOf { it.runsConceded }, formatOvers(bowl.sumOf { it.legalBalls })),
            )
        }
        return parts.joinToString(", ")
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as CricMvpApp
                ResultViewModel(
                    savedStateHandle = createSavedStateHandle(),
                    store = app.container.matchStore,
                    strings = StringProvider { id, args -> app.getString(id, *args) },
                )
            }
        }
    }
}

/**
 * The points breakdown, skipping parts that round to zero (a bowler doesn't need "Runs 0").
 * Shared by the result screen and the gold Player of the Match card, so they always agree.
 */
fun PlayerPoints.breakdownRows(limit: Int = Int.MAX_VALUE): List<PointsRow> {
    val parts = listOf(
        R.string.points_runs to runs,
        R.string.points_boundaries to boundaryBonus,
        R.string.points_tempo to tempo,
        R.string.points_wickets to wickets,
        R.string.points_economy to economy,
        R.string.points_fielding to fielding,
    ).filter { (_, value) -> formatPoints(value) != "0" }
    // With a limit (the share card has room for 3): keep the parts that moved the total most,
    // by size, so a big minus counts too; then show them in the usual order.
    val kept = parts.sortedByDescending { (_, value) -> abs(value) }.take(limit).toSet()
    // KOTLIN NOTE - `{ (label, value) -> }` destructures each Pair right in the lambda's parameter list.
    return parts.filter { it in kept }.map { (label, value) -> PointsRow(label, formatPoints(value, signed = true)) }
}

/**
 * Points as people read them: one decimal at most, none when whole ("39", "4.5"), a real minus
 * sign "−" (U+2212, not a hyphen), and "+" in front when [signed] (for the breakdown rows).
 * Locale.ROOT keeps the decimal point a "." like every other cricket figure in the app.
 */
fun formatPoints(value: Double, signed: Boolean = false): String {
    val tenths = round(value * 10) / 10
    if (tenths == 0.0) return "0" // also turns -0.0 into a plain 0
    val magnitude = abs(tenths)
    val digits = if (magnitude % 1.0 == 0.0) magnitude.toLong().toString() else String.format(Locale.ROOT, "%.1f", magnitude)
    val sign = when {
        tenths < 0 -> "−"
        signed -> "+"
        else -> ""
    }
    return sign + digits
}
