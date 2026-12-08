package com.devking.cricmvp.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import com.devking.cricmvp.data.db.entities.BallEntity
import com.devking.cricmvp.data.db.entities.InningsEventEntity
import com.devking.cricmvp.data.db.entities.MatchEntity
import com.devking.cricmvp.data.db.entities.PlayerEntity
import com.devking.cricmvp.domain.model.ShotZone
import kotlinx.coroutines.flow.Flow

/**
 * DAO = Data Access Object: every SQL statement the app runs, in one place.
 * Room checks each @Query against the tables AT COMPILE TIME, so a typo in a column
 * name is a build error, not a crash on a user's phone.
 *
 * Two kinds of functions:
 *  - `suspend fun`  : runs once, off the main thread (insert, delete, one-off reads).
 *  - `fun ...: Flow`: an observable query. Room re-runs it whenever the table changes and
 *                     emits the new result. This is how the scoring screen updates by itself
 *                     after a ball is saved: nobody has to "refresh" it.
 *
 * KOTLIN NOTE - `suspend`: a function that can pause (e.g. while SQLite writes to disk)
 * WITHOUT blocking the thread it was called from. It can only be called from a coroutine
 * or another suspend function. Java needs callbacks, Futures or a background Executor for this.
 *
 * It's an `abstract class` (not an interface) so @Transaction functions can have a body
 * that calls the other queries. Room generates the subclass that implements the rest.
 */
@Dao
abstract class MatchDao {

    // ---------- Matches and players ----------

    @Insert
    abstract suspend fun insertMatch(match: MatchEntity): Long

    @Insert
    abstract suspend fun insertPlayers(players: List<PlayerEntity>)

    /**
     * @Transaction: both inserts succeed together or neither does, so we can never end up
     * with a match that has no players. `open` lets Room's generated subclass wrap it.
     */
    @Transaction
    open suspend fun insertMatchWithPlayers(match: MatchEntity, players: List<PlayerEntity>): Long {
        val matchId = insertMatch(match)
        // KOTLIN NOTE - `copy(matchId = ...)` makes a changed copy of an immutable data class.
        insertPlayers(players.map { it.copy(matchId = matchId) })
        return matchId
    }

    @Query("SELECT * FROM matches WHERE id = :matchId")
    abstract fun observeMatch(matchId: Long): Flow<MatchEntity?>

    @Query("SELECT * FROM players WHERE matchId = :matchId ORDER BY team, listOrder")
    abstract fun observePlayers(matchId: Long): Flow<List<PlayerEntity>>

    @Query("SELECT * FROM matches ORDER BY createdAt DESC, id DESC")
    abstract fun observeHistory(): Flow<List<MatchEntity>>

    @Query("SELECT id FROM matches WHERE status = 'IN_PROGRESS' ORDER BY createdAt DESC, id DESC LIMIT 1")
    abstract suspend fun inProgressMatchId(): Long?

    // ---------- The log: balls and events ----------

    @Query("SELECT * FROM balls WHERE matchId = :matchId ORDER BY innings, sequence")
    abstract fun observeBalls(matchId: Long): Flow<List<BallEntity>>

    @Query("SELECT * FROM innings_events WHERE matchId = :matchId ORDER BY innings, sequence")
    abstract fun observeEvents(matchId: Long): Flow<List<InningsEventEntity>>

    @Query("SELECT COUNT(*) FROM balls WHERE matchId = :matchId")
    abstract suspend fun countBalls(matchId: Long): Int

    /** Highest sequence used so far in this innings, across BOTH tables (0 if none). */
    @Query(
        """
        SELECT MAX(seq) FROM (
            SELECT COALESCE(MAX(sequence), 0) AS seq FROM balls WHERE matchId = :matchId AND innings = :innings
            UNION ALL
            SELECT COALESCE(MAX(sequence), 0) AS seq FROM innings_events WHERE matchId = :matchId AND innings = :innings
        )
        """,
    )
    abstract suspend fun maxSequence(matchId: Long, innings: Int): Int

    @Insert
    abstract suspend fun insertBall(ball: BallEntity): Long

    @Insert
    abstract suspend fun insertEvent(event: InningsEventEntity): Long

    /** Give the ball the next sequence number and save it, as one atomic step. */
    @Transaction
    open suspend fun appendBall(ball: BallEntity): Long {
        val next = maxSequence(ball.matchId, ball.innings) + 1
        return insertBall(ball.copy(sequence = next))
    }

    @Transaction
    open suspend fun appendEvent(event: InningsEventEntity): Long {
        val next = maxSequence(event.matchId, event.innings) + 1
        return insertEvent(event.copy(sequence = next))
    }

    /** Pro mode: where the shot went, filled in just after the ball was saved. */
    @Query("UPDATE balls SET shotZone = :zone WHERE id = :ballId AND matchId = :matchId")
    abstract suspend fun setShotZone(matchId: Long, ballId: Long, zone: ShotZone)

    @Query("DELETE FROM balls WHERE id IN (:ids)")
    abstract suspend fun deleteBalls(ids: List<Long>)

    @Query("DELETE FROM innings_events WHERE id IN (:ids)")
    abstract suspend fun deleteEvents(ids: List<Long>)

    // ---------- Match status ----------

    @Query("UPDATE matches SET status = 'IN_PROGRESS', resultText = NULL, potmPlayerId = NULL WHERE id = :matchId")
    abstract suspend fun reopen(matchId: Long)

    /** Undo: delete the chosen log rows and make sure the match is open again, atomically. */
    @Transaction
    open suspend fun undo(matchId: Long, ballIds: List<Long>, eventIds: List<Long>) {
        if (ballIds.isNotEmpty()) deleteBalls(ballIds)
        if (eventIds.isNotEmpty()) deleteEvents(eventIds)
        reopen(matchId)
    }

    @Query("UPDATE matches SET teamAScoreText = :teamA, teamBScoreText = :teamB WHERE id = :matchId")
    abstract suspend fun updateScoreTexts(matchId: Long, teamA: String?, teamB: String?)

    @Query("UPDATE matches SET status = 'COMPLETED', resultText = :resultText, potmPlayerId = :potmPlayerId WHERE id = :matchId")
    abstract suspend fun complete(matchId: Long, resultText: String, potmPlayerId: Long?)

    @Query("UPDATE matches SET status = 'ABANDONED', potmPlayerId = NULL WHERE id = :matchId")
    abstract suspend fun abandon(matchId: Long)

    /** Players, balls and events go too, thanks to ON DELETE CASCADE. */
    @Query("DELETE FROM matches WHERE id = :matchId")
    abstract suspend fun deleteMatch(matchId: Long)
}
