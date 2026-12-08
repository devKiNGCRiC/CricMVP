package com.devking.cricmvp.ui.newmatch

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.devking.cricmvp.CricMvpApp
import com.devking.cricmvp.data.MatchStore
import com.devking.cricmvp.domain.model.ScoringMode
import com.devking.cricmvp.domain.model.Team
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel for the New Match screen.
 *
 * MVVM role: holds the screen's STATE and its LOGIC; the Fragment only draws and forwards taps.
 * A ViewModel survives screen rotation (the Fragment and its views are recreated, this object
 * is not), so typed names aren't lost when the phone turns.
 *
 * It depends on MatchStore (an interface), not on Room, so it could be tested with a fake.
 */
class NewMatchViewModel(private val store: MatchStore) : ViewModel() {

    /*
     * KOTLIN NOTE - STATEFLOW: a value holder that others can observe.
     *  - `_form` is MUTABLE and private: only this ViewModel changes it.
     *  - `form` is the read-only view the Fragment collects. Every new value is pushed to it.
     * Java/Android equivalent: MutableLiveData + exposing it as LiveData.
     * The leading underscore is the usual Kotlin naming for this "backing property" pair.
     */
    private val _form = MutableStateFlow(NewMatchForm())
    val form: StateFlow<NewMatchForm> = _form.asStateFlow()

    private val _errors = MutableStateFlow<List<FormError>>(emptyList())
    val errors: StateFlow<List<FormError>> = _errors.asStateFlow()

    /*
     * One-time events (like "go to the scoring screen") must happen ONCE, even if the screen
     * rotates. A Channel delivers each value to one collector exactly once; a StateFlow would
     * re-deliver its last value after rotation and navigate twice.
     */
    private val _matchCreated = Channel<Long>(Channel.BUFFERED)
    val matchCreated: Flow<Long> = _matchCreated.receiveAsFlow()

    private var creating = false

    // ---------- Form edits (each makes a new copy of the immutable form) ----------
    // KOTLIN NOTE - `_form.update { it.copy(...) }` atomically replaces the value with a changed copy.

    /*
     * Every edit goes through here. Once errors are on screen (after a Start tap), re-check on each
     * edit so a message disappears the moment its problem is fixed. Before the first Start tap we
     * stay quiet: no red text while the user is still filling the form.
     * KOTLIN NOTE - `change: (NewMatchForm) -> NewMatchForm` is a FUNCTION TYPE parameter
     * (Java: a Function<NewMatchForm, NewMatchForm> or UnaryOperator). Callers pass a lambda.
     */
    private fun edit(change: (NewMatchForm) -> NewMatchForm) {
        _form.update(change)
        if (_errors.value.isNotEmpty()) _errors.value = NewMatchValidator.validate(_form.value)
    }

    fun setTeamAName(name: String) = edit { it.copy(teamAName = name) }
    fun setTeamBName(name: String) = edit { it.copy(teamBName = name) }
    fun setBattingFirst(team: Team) = edit { it.copy(battingFirst = team) }
    fun setScoringMode(mode: ScoringMode) = edit { it.copy(scoringMode = mode) }
    fun setLastManStands(on: Boolean) = edit { it.copy(lastManStands = on) }
    fun setNoLbw(on: Boolean) = edit { it.copy(noLbw = on) }
    fun setOneTipOneHand(on: Boolean) = edit { it.copy(oneTipOneHand = on) }

    fun changeOvers(delta: Int) = edit {
        // coerceIn keeps the value inside the allowed range (Java: Math.max(min, Math.min(max, v)))
        it.copy(overs = (it.overs + delta).coerceIn(NewMatchValidator.MIN_OVERS, NewMatchValidator.MAX_OVERS))
    }

    fun changePlayers(delta: Int) = edit {
        val size = (it.playersPerTeam + delta).coerceIn(NewMatchValidator.MIN_PLAYERS, NewMatchValidator.MAX_PLAYERS)
        it.copy(
            playersPerTeam = size,
            teamANames = NewMatchValidator.resizeNames(it.teamANames, size),
            teamBNames = NewMatchValidator.resizeNames(it.teamBNames, size),
        )
    }

    fun setPlayerName(team: Team, index: Int, name: String) = edit {
        // KOTLIN NOTE - `toMutableList().also { it[index] = name }`: copy, change one item, keep the copy.
        when (team) {
            Team.A -> it.copy(teamANames = it.teamANames.toMutableList().also { list -> list[index] = name })
            Team.B -> it.copy(teamBNames = it.teamBNames.toMutableList().also { list -> list[index] = name })
        }
    }

    /** Validate, save the match, then tell the screen to open scoring. */
    fun startMatch() {
        if (creating) return // ignore a double tap while saving
        val current = _form.value
        val problems = NewMatchValidator.validate(current)
        _errors.value = problems
        if (problems.isNotEmpty()) return

        creating = true
        /*
         * KOTLIN NOTE - COROUTINES: `viewModelScope.launch { }` starts a coroutine, a lightweight
         * background task tied to this ViewModel. If the user leaves the screen and the ViewModel
         * is cleared, the coroutine is cancelled automatically. Inside it we can call `suspend`
         * functions (createMatch) without blocking the UI thread.
         * Java: an ExecutorService + a Handler to get back to the main thread, plus manual cancelling.
         */
        viewModelScope.launch {
            try {
                val matchId = store.createMatch(
                    config = current.toConfig(),
                    teamANames = NewMatchValidator.normalizeNames(current.teamANames, Team.A),
                    teamBNames = NewMatchValidator.normalizeNames(current.teamBNames, Team.B),
                )
                _matchCreated.send(matchId)
            } finally {
                creating = false
            }
        }
    }

    companion object {
        /*
         * A ViewModel with constructor parameters needs a FACTORY telling Android how to build it.
         * `viewModelFactory { initializer { ... } }` is the Lifecycle library's short way.
         * `this[APPLICATION_KEY]` gives the Application, from which we take the shared MatchStore.
         */
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as CricMvpApp
                NewMatchViewModel(app.container.matchStore)
            }
        }
    }
}
