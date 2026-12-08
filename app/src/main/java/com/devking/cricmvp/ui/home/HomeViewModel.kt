package com.devking.cricmvp.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.devking.cricmvp.CricMvpApp
import com.devking.cricmvp.R
import com.devking.cricmvp.data.MatchStore
import com.devking.cricmvp.data.db.entities.MatchEntity
import com.devking.cricmvp.domain.model.MatchStatus
import com.devking.cricmvp.ui.common.StringProvider
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** One card in the history list, already turned into display text. */
data class MatchRow(
    val id: Long,
    val teamA: String,
    val teamB: String,
    val scoreA: String?,   // e.g. "45/3 (6.0)"; null if that team hasn't batted
    val scoreB: String?,
    val result: String,    // "Tigers won by 4 runs", "In progress", "Abandoned"
    val createdAt: Long,   // epoch millis; the adapter formats it for the user's locale
    val status: MatchStatus,
)

data class HomeUiState(
    val loading: Boolean = true,
    val rows: List<MatchRow> = emptyList(),
    val resume: MatchRow? = null, // the match still being scored, shown as a banner
)

/**
 * Home screen's ViewModel: the match history plus the "resume" banner.
 *
 * MVVM role: turns database rows (MatchEntity) into display rows. The Fragment only draws them.
 * Room's Flow re-emits whenever the matches table changes, so finishing, abandoning or deleting
 * a match updates this list with no refresh code at all.
 *
 * The newest IN_PROGRESS match becomes the "resume" banner and leaves the list, so it isn't shown
 * twice. HomeFragment asks the user to finish it before starting another, so normally there's
 * only one; any older unfinished match (from before that guard) stays in the list and still opens.
 */
class HomeViewModel(
    private val store: MatchStore,
    private val strings: StringProvider,
) : ViewModel() {

    /*
     * KOTLIN/COROUTINES NOTE - `stateIn` turns a cold Flow (runs only while collected) into a
     * StateFlow (always has a current value). `SharingStarted.Eagerly` starts collecting now, so
     * the list is ready before the Fragment subscribes and survives rotation inside the ViewModel.
     * Java/RxJava analogy: observable.replay(1).autoConnect().
     */
    val uiState: StateFlow<HomeUiState> = store.observeHistory()
        .map { entities ->
            val all = entities.map { it.toRow() } // already newest first (see MatchDao.observeHistory)
            val resume = all.firstOrNull { it.status == MatchStatus.IN_PROGRESS }
            HomeUiState(loading = false, rows = all.filter { it.id != resume?.id }, resume = resume)
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, HomeUiState())

    fun delete(matchId: Long) {
        // Room cascades the delete to players, balls and events (foreign keys in the entities).
        viewModelScope.launch { store.delete(matchId) }
    }

    private fun MatchEntity.toRow() = MatchRow(
        id = id,
        teamA = teamAName,
        teamB = teamBName,
        scoreA = teamAScoreText,
        scoreB = teamBScoreText,
        result = when (status) {
            MatchStatus.IN_PROGRESS -> strings.get(R.string.result_in_progress)
            MatchStatus.ABANDONED -> strings.get(R.string.result_abandoned)
            MatchStatus.COMPLETED -> resultText ?: strings.get(R.string.result_tied)
        },
        createdAt = createdAt,
        status = status,
    )

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as CricMvpApp
                HomeViewModel(
                    store = app.container.matchStore,
                    strings = StringProvider { id, args -> app.getString(id, *args) },
                )
            }
        }
    }
}
