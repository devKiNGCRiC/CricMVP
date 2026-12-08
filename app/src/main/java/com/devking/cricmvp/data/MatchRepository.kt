package com.devking.cricmvp.data

import com.devking.cricmvp.data.db.MatchDao
import com.devking.cricmvp.data.db.entities.MatchEntity
import com.devking.cricmvp.data.db.entities.PlayerEntity
import com.devking.cricmvp.data.db.toConfig
import com.devking.cricmvp.data.db.toDomain
import com.devking.cricmvp.data.db.toEntity
import com.devking.cricmvp.domain.model.Delivery
import com.devking.cricmvp.domain.model.InningsEvent
import com.devking.cricmvp.domain.model.LogItem
import com.devking.cricmvp.domain.model.MatchConfig
import com.devking.cricmvp.domain.model.MatchStatus
import com.devking.cricmvp.domain.model.Player
import com.devking.cricmvp.domain.model.ShotZone
import com.devking.cricmvp.domain.model.Team
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull

/** Everything about one match that a screen needs, already converted to domain models. */
data class MatchSnapshot(
    val matchId: Long,
    val config: MatchConfig,
    val status: MatchStatus,
    val players: List<Player>,
    val log: List<LogItem>,
    val resultText: String?,
    val potmPlayerId: Long?,
)

/**
 * What ViewModels can do with match data. It's an INTERFACE so ViewModel unit tests can
 * pass a simple fake (FakeMatchStore) instead of a real database.
 * (The "D" in SOLID: depend on an abstraction, not on Room directly.)
 */
interface MatchStore {
    suspend fun createMatch(config: MatchConfig, teamANames: List<String>, teamBNames: List<String>): Long
    fun observeMatch(matchId: Long): Flow<MatchSnapshot>
    fun observeHistory(): Flow<List<MatchEntity>>
    suspend fun inProgressMatchId(): Long?
    suspend fun addDelivery(matchId: Long, delivery: Delivery)
    suspend fun addEvent(matchId: Long, event: InningsEvent)
    suspend fun undo(matchId: Long, items: List<LogItem>)
    suspend fun setShotZone(matchId: Long, ballId: Long, zone: ShotZone)
    suspend fun updateScoreTexts(matchId: Long, teamA: String?, teamB: String?)
    suspend fun complete(matchId: Long, resultText: String, potmPlayerId: Long?)
    suspend fun abandon(matchId: Long)
    suspend fun delete(matchId: Long)
}

/**
 * The REPOSITORY: the single door between the app and its data.
 * MVVM role: ViewModels talk to this, never to Room directly. If we ever add cloud sync,
 * only this class changes; the screens and the scoring engine don't.
 *
 * KOTLIN NOTE - `class MatchRepository(private val dao: MatchDao)`: `private val` in the
 * constructor declares AND stores the field in one go.
 * Java: private final MatchDao dao; public MatchRepository(MatchDao dao) { this.dao = dao; }
 */
class MatchRepository(
    private val dao: MatchDao,
    private val clock: () -> Long = System::currentTimeMillis,
    // KOTLIN NOTE - function type `() -> Long`: a parameter that is a function returning Long.
    // `System::currentTimeMillis` is a function reference. Tests could pass { 1000L } instead.
) : MatchStore {

    override suspend fun createMatch(
        config: MatchConfig,
        teamANames: List<String>,
        teamBNames: List<String>,
    ): Long {
        val match = MatchEntity(
            createdAt = clock(),
            teamAName = config.teamAName,
            teamBName = config.teamBName,
            battingFirst = config.battingFirst,
            oversPerInnings = config.oversPerInnings,
            playersPerTeam = config.playersPerTeam,
            scoringMode = config.scoringMode,
            lastManStands = config.lastManStands,
            noLbw = config.noLbw,
            oneTipOneHand = config.oneTipOneHand,
            status = MatchStatus.IN_PROGRESS,
        )
        // KOTLIN NOTE - `mapIndexed { index, name -> }` is map() that also gives the position.
        val players = teamANames.mapIndexed { i, name -> PlayerEntity(matchId = 0, team = Team.A, name = name, listOrder = i) } +
            teamBNames.mapIndexed { i, name -> PlayerEntity(matchId = 0, team = Team.B, name = name, listOrder = i) }
        return dao.insertMatchWithPlayers(match, players)
    }

    /**
     * One Flow that emits a fresh MatchSnapshot whenever ANY of the 4 tables changes.
     * `combine` waits for all four flows to have a value, then calls the lambda again
     * every time one of them emits.
     */
    override fun observeMatch(matchId: Long): Flow<MatchSnapshot> = combine(
        dao.observeMatch(matchId).filterNotNull(), // a deleted match simply stops emitting
        dao.observePlayers(matchId),
        dao.observeBalls(matchId),
        dao.observeEvents(matchId),
    ) { match, players, balls, events ->
        val log: List<LogItem> = (balls.map { it.toDomain() } + events.map { it.toDomain() })
            .sortedWith(compareBy({ it.innings }, { it.sequence }))
        MatchSnapshot(
            matchId = match.id,
            config = match.toConfig(),
            status = match.status,
            players = players.map { it.toDomain() },
            log = log,
            resultText = match.resultText,
            potmPlayerId = match.potmPlayerId,
        )
    }

    override fun observeHistory(): Flow<List<MatchEntity>> = dao.observeHistory()

    override suspend fun inProgressMatchId(): Long? = dao.inProgressMatchId()

    // The sequence number passed in is ignored: the DAO assigns the next one inside a transaction.
    override suspend fun addDelivery(matchId: Long, delivery: Delivery) {
        dao.appendBall(delivery.toEntity(matchId))
    }

    override suspend fun addEvent(matchId: Long, event: InningsEvent) {
        dao.appendEvent(event.toEntity(matchId))
    }

    override suspend fun undo(matchId: Long, items: List<LogItem>) {
        /*
         * KOTLIN NOTE - `filterIsInstance<Delivery>()` keeps only the Delivery items AND gives
         * back a List<Delivery>, so `.id` is available without casting.
         */
        val ballIds = items.filterIsInstance<Delivery>().map { it.id }
        val eventIds = items.filterIsInstance<InningsEvent>().map { it.id }
        dao.undo(matchId, ballIds, eventIds)
    }

    override suspend fun updateScoreTexts(matchId: Long, teamA: String?, teamB: String?) =
        dao.updateScoreTexts(matchId, teamA, teamB)

    override suspend fun complete(matchId: Long, resultText: String, potmPlayerId: Long?) =
        dao.complete(matchId, resultText, potmPlayerId)

    override suspend fun setShotZone(matchId: Long, ballId: Long, zone: ShotZone) =
        dao.setShotZone(matchId, ballId, zone)

    override suspend fun abandon(matchId: Long) = dao.abandon(matchId)

    override suspend fun delete(matchId: Long) = dao.deleteMatch(matchId)
}
