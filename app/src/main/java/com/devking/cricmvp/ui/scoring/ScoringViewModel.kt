package com.devking.cricmvp.ui.scoring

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
import com.devking.cricmvp.domain.engine.UndoPlanner
import com.devking.cricmvp.domain.engine.WicketRules
import com.devking.cricmvp.domain.engine.formatOvers
import com.devking.cricmvp.domain.potm.PotmCalculator
import com.devking.cricmvp.domain.model.Delivery
import com.devking.cricmvp.domain.model.EventType
import com.devking.cricmvp.domain.model.InningsEvent
import com.devking.cricmvp.domain.model.InningsState
import com.devking.cricmvp.domain.model.LogItem
import com.devking.cricmvp.domain.model.MatchState
import com.devking.cricmvp.domain.model.MatchStatus
import com.devking.cricmvp.domain.model.Phase
import com.devking.cricmvp.domain.model.Team
import com.devking.cricmvp.domain.model.WicketType
import com.devking.cricmvp.ui.common.StringProvider
import com.devking.cricmvp.ui.common.toText
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * ViewModel for the Scoring screen: turns taps into log items and the log into a scoreboard.
 *
 * MVVM flow, one ball:
 *   tap "4" -> recordRuns(4, true) -> store.addDelivery(...) -> Room saves a row
 *   -> observeMatch() emits the new log -> ScoringEngine.replay(...) -> new ScoringUiState
 *   -> the Fragment redraws.
 * The ViewModel never adds runs itself. It only appends to the log; the engine does the maths.
 */
class ScoringViewModel(
    savedStateHandle: SavedStateHandle,
    private val store: MatchStore,
    private val strings: StringProvider,
) : ViewModel() {

    /*
     * Navigation puts the `matchId` argument into the SavedStateHandle for us.
     * KOTLIN NOTE - `checkNotNull(x)` throws IllegalStateException if x is null, otherwise returns
     * it as non-null. `savedStateHandle["matchId"]` is operator `get`: Java's handle.get("matchId").
     */
    val matchId: Long = checkNotNull(savedStateHandle["matchId"])

    private val _uiState = MutableStateFlow(ScoringUiState())
    val uiState: StateFlow<ScoringUiState> = _uiState.asStateFlow()

    /** One-time events for the screen (leave after abandoning). */
    private val _leave = Channel<Unit>(Channel.BUFFERED)
    val leave: Flow<Unit> = _leave.receiveAsFlow()

    /** Fires once, the moment this screen finishes the match, to open the result screen. */
    private val _showResult = Channel<Unit>(Channel.BUFFERED)
    val showResult: Flow<Unit> = _showResult.receiveAsFlow()

    private var snapshot: MatchSnapshot? = null
    private val latest = MutableStateFlow<MatchSnapshot?>(null) // the newest snapshot, for act() to wait on
    private var lastScoreTexts: Pair<String?, String?>? = null
    private var completedLog: List<LogItem>? = null

    init {
        viewModelScope.launch {
            store.observeMatch(matchId).collect { snap -> onSnapshot(snap) }
        }
    }

    private suspend fun onSnapshot(snap: MatchSnapshot) {
        snapshot = snap
        val state = ScoringEngine.replay(snap.config, snap.players, snap.log)
        _uiState.update {
            it.copy(
                loading = false,
                config = snap.config,
                players = snap.players,
                match = state,
                status = snap.status,
                resultText = snap.resultText,
                logSize = snap.log.size,
            )
        }
        latest.value = snap

        // Keep the history list's "45/3 (5.2)" up to date. Only write when it changed: every
        // write makes Room emit again, so writing unconditionally would loop forever.
        val texts = scoreTexts(state)
        if (texts != lastScoreTexts) {
            lastScoreTexts = texts
            store.updateScoreTexts(matchId, texts.first, texts.second)
        }

        // The engine says the match is over, but the database still says in progress: finish it.
        // `completedLog` stops a second call if Room emits the same log again before the status changes.
        if (state.phase == Phase.COMPLETED && snap.status == MatchStatus.IN_PROGRESS && completedLog != snap.log) {
            completedLog = snap.log
            val text = state.result.toText(strings, snap.config, MatchStatus.COMPLETED)
            // Store the Player of the Match with the result, so Home and the cards don't recompute it.
            val potm = PotmCalculator.playerOfTheMatch(state, snap.log, snap.players)
            store.complete(matchId, text, potm)
            // Only here, at the moment of finishing: opening an old finished match must not jump away.
            _showResult.send(Unit)
        }
    }

    private fun scoreTexts(state: MatchState): Pair<String?, String?> {
        fun textFor(team: Team): String? = state.innings.firstOrNull { it.battingTeam == team && it.legalBallsOrRuns() }
            ?.let { "${it.runs}/${it.wickets} (${formatOvers(it.legalBalls)})" }
        return textFor(Team.A) to textFor(Team.B)
    }

    private fun InningsState.legalBallsOrRuns() = legalBalls > 0 || runs > 0 || wickets > 0

    // ------------------------------------------------------------------------------------------
    // Actions. Each one goes through `act`, which makes them SINGLE-FLIGHT: while one tap is being
    // saved, other taps are ignored. Without this a quick double tap on "1" would record two balls.
    // ------------------------------------------------------------------------------------------

    /**
     * Run [block] once nothing else is saving, and only if [allowed] says the current phase fits.
     *
     * [block] returns the log size the database should reach (or null: nothing to wait for).
     * `isBusy` stays true until a snapshot with that size has arrived, so the next tap always sees
     * the new state. Example: after the 6th ball the next tap must see "pick a bowler", not the
     * old over; and choosing openers writes 3 events, so we wait for all 3, not just the first.
     *
     * KOTLIN NOTE - `block: suspend (MatchSnapshot, InningsState) -> Int?` is a parameter whose
     * type is a suspending function. Callers pass a lambda, which may call other suspend functions.
     */
    private fun act(allowed: (ScoringUiState) -> Boolean, block: suspend (MatchSnapshot, InningsState) -> Int?) {
        val ui = _uiState.value
        val snap = snapshot ?: return
        val innings = ui.innings ?: return
        if (ui.isBusy || !allowed(ui)) return
        _uiState.update { it.copy(isBusy = true) }
        viewModelScope.launch {
            try {
                val expectedLogSize = block(snap, innings) ?: return@launch
                withTimeoutOrNull(SAVE_TIMEOUT_MS) { latest.first { it?.log?.size == expectedLogSize } }
            } finally {
                _uiState.update { it.copy(isBusy = false) }
            }
        }
    }

    private val inPlay: (ScoringUiState) -> Boolean = { it.status == MatchStatus.IN_PROGRESS && it.phase == Phase.IN_PLAY }

    private fun ball(innings: InningsState) = Delivery(
        innings = innings.number,
        sequence = 0, // the database assigns the real sequence number
        strikerId = checkNotNull(innings.strikerId),
        nonStrikerId = innings.nonStrikerId,
        bowlerId = checkNotNull(innings.bowlerId),
    )

    fun recordRuns(runs: Int, boundary: Boolean) = act(inPlay) { snap, innings ->
        store.addDelivery(snap.matchId, ball(innings).copy(runsOffBat = runs, isBoundary = boundary))
        snap.log.size + 1
    }

    fun recordExtra(wide: Boolean, noBall: Boolean, byes: Int, legByes: Int, runsOffBat: Int) = act(inPlay) { snap, innings ->
        val boundary = noBall && (runsOffBat == 4 || runsOffBat == 6)
        store.addDelivery(
            snap.matchId,
            ball(innings).copy(
                isWide = wide, isNoBall = noBall, byes = byes, legByes = legByes,
                runsOffBat = runsOffBat, isBoundary = boundary,
            ),
        )
        snap.log.size + 1
    }

    /**
     * A wicket. [runsCompleted] only matters for a run out: runs finished before the throw hit.
     * On a wide those runs are wides (Laws of Cricket), otherwise they count to the batter.
     */
    fun recordWicket(
        type: WicketType,
        dismissedId: Long?,
        fielderId: Long?,
        runsCompleted: Int,
        wide: Boolean,
        noBall: Boolean,
    ) = act(inPlay) { snap, innings ->
        if (type !in WicketRules.allowed(snap.config, wide, noBall)) return@act null
        // KOTLIN NOTE - `return@act null` leaves only this lambda (a "labelled return"), not recordWicket.
        store.addDelivery(
            snap.matchId,
            ball(innings).copy(
                isWide = wide,
                isNoBall = noBall,
                runsOffBat = if (wide) 0 else runsCompleted,
                byes = if (wide) runsCompleted else 0,
                wicketType = type,
                dismissedPlayerId = if (type == WicketType.RUN_OUT) dismissedId ?: innings.strikerId else innings.strikerId,
                fielderId = fielderId,
            ),
        )
        snap.log.size + 1
    }

    /** Openers for innings 1, or for innings 2 when the break is showing. */
    fun chooseOpeners(strikerId: Long, nonStrikerId: Long, bowlerId: Long) = act(
        { it.status == MatchStatus.IN_PROGRESS && (it.phase == Phase.NEEDS_OPENERS || it.phase == Phase.INNINGS_BREAK) },
    ) { snap, innings ->
        if (strikerId == nonStrikerId) return@act null
        val number = if (_uiState.value.phase == Phase.INNINGS_BREAK) innings.number + 1 else innings.number
        store.addEvent(snap.matchId, InningsEvent(number, 0, EventType.NEW_BATTER, strikerId, onStrike = true))
        store.addEvent(snap.matchId, InningsEvent(number, 0, EventType.NEW_BATTER, nonStrikerId, onStrike = false))
        store.addEvent(snap.matchId, InningsEvent(number, 0, EventType.NEW_BOWLER, bowlerId))
        snap.log.size + 3
    }

    fun chooseBowler(id: Long) = act({ it.phase == Phase.NEEDS_BOWLER }) { snap, innings ->
        if (id == innings.lastOverBowlerId) return@act null // same bowler can't bowl two overs in a row
        store.addEvent(snap.matchId, InningsEvent(innings.number, 0, EventType.NEW_BOWLER, id))
        snap.log.size + 1
    }

    fun chooseBatter(id: Long, onStrike: Boolean) = act({ it.phase == Phase.NEEDS_BATTER }) { snap, innings ->
        store.addEvent(snap.matchId, InningsEvent(innings.number, 0, EventType.NEW_BATTER, id, onStrike))
        snap.log.size + 1
    }

    /** Retire a batter at the crease. Hurt = may return later; out = counts as a wicket. */
    fun retire(playerId: Long, out: Boolean) = act(
        { it.status == MatchStatus.IN_PROGRESS && (it.phase == Phase.IN_PLAY || it.phase == Phase.NEEDS_BOWLER) },
    ) { snap, innings ->
        if (playerId != innings.strikerId && playerId != innings.nonStrikerId) return@act null
        val type = if (out) EventType.RETIRED_OUT else EventType.RETIRED_HURT
        store.addEvent(snap.matchId, InningsEvent(innings.number, 0, type, playerId))
        snap.log.size + 1
    }

    /** Undo the last step: one ball, or a wicket together with the batter chosen after it. */
    fun undo() = act({ it.canUndo }) { snap, _ ->
        val items = UndoPlanner.itemsToUndo(snap.log)
        if (items.isEmpty()) return@act null
        store.undo(snap.matchId, items)
        snap.log.size - items.size
    }

    fun abandon() = act({ it.status == MatchStatus.IN_PROGRESS }) { snap, _ ->
        store.abandon(snap.matchId)
        _leave.send(Unit)
        null
    }

    companion object {
        private const val SAVE_TIMEOUT_MS = 3_000L

        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as CricMvpApp
                ScoringViewModel(
                    savedStateHandle = createSavedStateHandle(),
                    store = app.container.matchStore,
                    // Application context: lives as long as the app, so holding it here can't leak a screen.
                    strings = StringProvider { id, args -> app.getString(id, *args) },
                )
            }
        }
    }
}
