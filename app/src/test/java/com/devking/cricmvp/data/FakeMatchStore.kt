package com.devking.cricmvp.data

import com.devking.cricmvp.data.db.entities.MatchEntity
import com.devking.cricmvp.domain.model.Delivery
import com.devking.cricmvp.domain.model.InningsEvent
import com.devking.cricmvp.domain.model.LogItem
import com.devking.cricmvp.domain.model.MatchConfig
import com.devking.cricmvp.domain.model.MatchStatus
import com.devking.cricmvp.domain.model.Player
import com.devking.cricmvp.domain.model.ShotZone
import com.devking.cricmvp.domain.model.Team
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull

/**
 * TEST DOUBLE: an in-memory MatchStore, so ViewModel tests run on the JVM without Room.
 * It records calls (createdMatches, completeCalls...) so tests can check what the ViewModel did.
 * Supports one match at a time, which is all a ViewModel test needs.
 */
class FakeMatchStore : MatchStore {

    val createdMatches = mutableListOf<Pair<MatchConfig, List<String>>>()
    val completeCalls = mutableListOf<Pair<String, Long?>>()
    val undoCalls = mutableListOf<List<LogItem>>()
    var addCalls = 0
    val deletedIds = mutableListOf<Long>()

    /** What the Home screen's history list shows; tests set it directly. */
    val history = MutableStateFlow<List<MatchEntity>>(emptyList())

    private val snapshot = MutableStateFlow<MatchSnapshot?>(null)
    private var nextId = 1L

    /** Like Room's AUTOINCREMENT: log ids only grow, and an undone id is never given out again. */
    private var nextItemId = 1L

    /** Seed a match directly (for scoring tests). Player ids: team A 1..n, team B 11..(10+n). */
    fun seed(config: MatchConfig, matchId: Long = 1, log: List<LogItem> = emptyList()) {
        val players = (1..config.playersPerTeam).map { Player(it.toLong(), Team.A, "A$it") } +
            (1..config.playersPerTeam).map { Player(10L + it, Team.B, "B$it") }
        snapshot.value = MatchSnapshot(matchId, config, MatchStatus.IN_PROGRESS, players, log, null, null)
        nextItemId = maxOf(nextItemId, (log.maxOfOrNull { if (it is Delivery) it.id else (it as InningsEvent).id } ?: 0L) + 1, log.size + 1L)
    }

    val current: MatchSnapshot? get() = snapshot.value

    override suspend fun createMatch(config: MatchConfig, teamANames: List<String>, teamBNames: List<String>): Long {
        createdMatches += config to (teamANames + teamBNames)
        // KOTLIN NOTE - `a to b` creates a Pair(a, b).
        return nextId++
    }

    override fun observeMatch(matchId: Long): Flow<MatchSnapshot> = snapshot.filterNotNull()

    override fun observeHistory(): Flow<List<MatchEntity>> = history

    override suspend fun inProgressMatchId(): Long? = snapshot.value?.matchId

    override suspend fun addDelivery(matchId: Long, delivery: Delivery) {
        addCalls++
        append(delivery)
    }

    override suspend fun addEvent(matchId: Long, event: InningsEvent) {
        addCalls++
        append(event)
    }

    private fun append(item: LogItem) {
        val s = snapshot.value ?: return
        val next = (s.log.filter { it.innings == item.innings }.maxOfOrNull { it.sequence } ?: 0) + 1
        val withSequence = when (item) {
            is Delivery -> item.copy(sequence = next, id = nextItemId++)
            is InningsEvent -> item.copy(sequence = next, id = nextItemId++)
        }
        snapshot.value = s.copy(log = s.log + withSequence)
    }

    override suspend fun undo(matchId: Long, items: List<LogItem>) {
        undoCalls += items
        val s = snapshot.value ?: return
        snapshot.value = s.copy(log = s.log - items.toSet(), status = MatchStatus.IN_PROGRESS, resultText = null, potmPlayerId = null)
    }

    /** True = setShotZone calls are recorded but not applied yet (a slow database write). */
    var holdZoneWrites = false

    override suspend fun setShotZone(matchId: Long, ballId: Long, zone: ShotZone) {
        if (holdZoneWrites) return
        val s = snapshot.value ?: return
        snapshot.value = s.copy(log = s.log.map { if (it is Delivery && it.id == ballId) it.copy(shotZone = zone) else it })
    }

    override suspend fun updateScoreTexts(matchId: Long, teamA: String?, teamB: String?) = Unit

    override suspend fun complete(matchId: Long, resultText: String, potmPlayerId: Long?) {
        completeCalls += resultText to potmPlayerId
        snapshot.value = snapshot.value?.copy(status = MatchStatus.COMPLETED, resultText = resultText, potmPlayerId = potmPlayerId)
    }

    override suspend fun abandon(matchId: Long) {
        snapshot.value = snapshot.value?.copy(status = MatchStatus.ABANDONED)
    }

    override suspend fun delete(matchId: Long) {
        deletedIds += matchId
        history.value = history.value.filter { it.id != matchId }
        if (snapshot.value?.matchId == matchId) snapshot.value = null
    }
}
