package com.devking.cricmvp.ui.cards

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.devking.cricmvp.CricMvpApp
import com.devking.cricmvp.data.MatchSnapshot
import com.devking.cricmvp.data.MatchStore
import com.devking.cricmvp.domain.engine.ScoringEngine
import com.devking.cricmvp.domain.model.MatchStatus
import com.devking.cricmvp.domain.model.ScoringMode
import com.devking.cricmvp.domain.potm.PotmCalculator
import com.devking.cricmvp.ui.common.StringProvider
import com.devking.cricmvp.ui.common.shotsByBatter
import com.devking.cricmvp.ui.common.toText
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class PlayerCardsUiState(
    val loading: Boolean = true,
    val teamA: String = "",
    val teamB: String = "",
    val cards: List<PlayerCardData> = emptyList(),
)

/**
 * The cards screen's ViewModel: replays the match, scores it, and builds one PlayerCardData per
 * player with `buildCards` (pure, unit-tested). The page being looked at survives rotation and
 * process death through SavedStateHandle.
 */
class PlayerCardsViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val store: MatchStore,
    private val strings: StringProvider,
) : ViewModel() {

    private val matchId: Long = checkNotNull(savedStateHandle["matchId"])

    var page: Int
        get() = savedStateHandle[KEY_PAGE] ?: 0
        set(value) { savedStateHandle[KEY_PAGE] = value }
    // KOTLIN NOTE - a property with a custom getter AND setter: reading/writing `page` goes through
    // the SavedStateHandle. Java: getPage() / setPage(int) methods.

    val uiState: StateFlow<PlayerCardsUiState> = store.observeMatch(matchId)
        .map { build(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, PlayerCardsUiState())

    private fun build(snap: MatchSnapshot): PlayerCardsUiState {
        val state = ScoringEngine.replay(snap.config, snap.players, snap.log)
        val points = PotmCalculator.calculate(state, snap.log)
        val potmId = if (snap.status != MatchStatus.COMPLETED) null
        else snap.potmPlayerId ?: PotmCalculator.playerOfTheMatch(state, snap.log, snap.players)
        val result = snap.resultText ?: state.result.toText(strings, snap.config, snap.status)
        return PlayerCardsUiState(
            loading = false,
            teamA = snap.config.teamAName,
            teamB = snap.config.teamBName,
            cards = buildCards(
                state, snap.players, points, potmId, snap.config, result, strings,
                shots = if (snap.config.scoringMode == ScoringMode.PRO) snap.log.shotsByBatter() else emptyMap(),
            ),
        )
    }

    companion object {
        private const val KEY_PAGE = "page"

        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as CricMvpApp
                PlayerCardsViewModel(
                    savedStateHandle = createSavedStateHandle(),
                    store = app.container.matchStore,
                    strings = StringProvider { id, args -> app.getString(id, *args) },
                )
            }
        }
    }
}
