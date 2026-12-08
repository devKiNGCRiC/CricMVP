package com.devking.cricmvp.ui.scorecard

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
import com.devking.cricmvp.domain.engine.runRate
import com.devking.cricmvp.domain.model.InningsState
import com.devking.cricmvp.domain.model.ScoringMode
import com.devking.cricmvp.ui.common.Shot
import com.devking.cricmvp.ui.common.StringProvider
import com.devking.cricmvp.ui.common.shotsByBatter
import com.devking.cricmvp.ui.common.toText
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.util.Locale

data class BattingRow(
    val name: String,
    val howOut: String,      // "c Ravi b Amit", "not out"
    val runs: Int,
    val balls: Int,
    val fours: Int,
    val sixes: Int,
    val strikeRate: String,  // "142.9", or "–" before facing a ball
    val notOut: Boolean,
    val shots: List<Shot> = emptyList(), // Pro mode: where each shot went, for the wagon wheel
)

data class BowlingRow(
    val name: String,
    val overs: String,       // "3.2"
    val maidens: Int,
    val runs: Int,
    val wickets: Int,
    val economy: String,     // "7.50", or "–" before a legal ball
)

/** Everything one scorecard tab shows. */
data class InningsCard(
    val teamName: String,
    val total: String,               // "45/3 (6.0 ov)"
    val extras: String,              // "4 (wd 2, nb 1, b 1, lb 0)"
    val batting: List<BattingRow>,   // in batting order
    val yetToBat: List<String>,
    val fallOfWickets: List<String>, // "1-12 (Rohit, 2.3)"
    val bowling: List<BowlingRow>,   // in bowling order
)

data class ScorecardUiState(
    val loading: Boolean = true,
    val teamA: String = "",
    val teamB: String = "",
    val result: String = "",
    val innings: List<InningsCard> = emptyList(),
    val isPro: Boolean = false, // Pro matches show a wagon wheel for each batter
)

/**
 * The full scorecard of one match, one tab per innings.
 *
 * MVVM role: replays the ball-by-ball log with the same ScoringEngine the scoring screen uses, and
 * formats every number into text, so ScorecardFragment only puts strings into views.
 * Because the scorecard is rebuilt from the log, it can never disagree with what was scored.
 *
 * The open tab lives in SavedStateHandle, so rotation AND process death both bring the user
 * back to the innings they were reading.
 */
class ScorecardViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val store: MatchStore,
    private val strings: StringProvider,
) : ViewModel() {

    private val matchId: Long = checkNotNull(savedStateHandle["matchId"])

    val selectedTab: Int get() = savedStateHandle[KEY_TAB] ?: 0

    fun selectTab(index: Int) {
        savedStateHandle[KEY_TAB] = index
    }

    val uiState: StateFlow<ScorecardUiState> = store.observeMatch(matchId)
        .map { build(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ScorecardUiState())

    private fun build(snap: MatchSnapshot): ScorecardUiState {
        val state = ScoringEngine.replay(snap.config, snap.players, snap.log)
        val names = snap.players.associate { it.id to it.name }
        // A lambda stored in a val: `name(id)` looks up a player's name, or "" if unknown.
        val name: (Long?) -> String = { id -> names[id].orEmpty() }
        val shots = snap.log.shotsByBatter()
        return ScorecardUiState(
            loading = false,
            teamA = snap.config.teamAName,
            teamB = snap.config.teamBName,
            result = snap.resultText ?: state.result.toText(strings, snap.config, snap.status),
            isPro = snap.config.scoringMode == ScoringMode.PRO,
            innings = state.innings.map { innings ->
                val batted = innings.batting.map { it.playerId }.toSet()
                card(
                    innings = innings,
                    teamName = snap.config.teamName(innings.battingTeam),
                    yetToBat = snap.players
                        .filter { it.team == innings.battingTeam && it.id !in batted }
                        .map { it.name },
                    name = name,
                    shots = shots,
                )
            },
        )
    }

    private fun card(
        innings: InningsState,
        teamName: String,
        yetToBat: List<String>,
        name: (Long?) -> String,
        shots: Map<Long, List<Shot>>,
    ) =
        InningsCard(
            teamName = teamName,
            total = strings.get(R.string.scorecard_total, innings.runs, innings.wickets, formatOvers(innings.legalBalls)),
            extras = with(innings.extras) {
                // KOTLIN NOTE - `with(x) { ... }` runs the block with x as `this`, so `total` and
                // `wides` mean innings.extras.total and innings.extras.wides.
                strings.get(R.string.scorecard_extras_detail, total, wides, noBalls, byes, legByes)
            },
            batting = innings.batting.map { line ->
                BattingRow(
                    name = name(line.playerId),
                    howOut = line.dismissalText(strings, name),
                    runs = line.runs,
                    balls = line.balls,
                    fours = line.fours,
                    sixes = line.sixes,
                    strikeRate = if (line.balls == 0) strings.get(R.string.scorecard_no_stat)
                    else decimal(line.runs * 100.0 / line.balls, places = 1),
                    notOut = !line.isOut,
                    shots = shots[line.playerId].orEmpty(),
                )
            },
            yetToBat = yetToBat,
            fallOfWickets = innings.fallOfWickets.map { fow ->
                strings.get(R.string.scorecard_fow_item, fow.wicketNumber, fow.score, name(fow.playerId), formatOvers(fow.legalBalls))
            },
            bowling = innings.bowling.map { line ->
                BowlingRow(
                    name = name(line.playerId),
                    overs = formatOvers(line.legalBalls),
                    maidens = line.maidens,
                    runs = line.runsConceded,
                    wickets = line.wickets,
                    economy = if (line.legalBalls == 0) strings.get(R.string.scorecard_no_stat)
                    else decimal(runRate(line.runsConceded, line.legalBalls), places = 2),
                )
            },
        )

    // Locale.ROOT keeps the decimal point a ".", the cricket convention, in every language.
    private fun decimal(value: Double, places: Int) = String.format(Locale.ROOT, "%.${places}f", value)

    companion object {
        private const val KEY_TAB = "tab"

        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as CricMvpApp
                ScorecardViewModel(
                    savedStateHandle = createSavedStateHandle(),
                    store = app.container.matchStore,
                    strings = StringProvider { id, args -> app.getString(id, *args) },
                )
            }
        }
    }
}
