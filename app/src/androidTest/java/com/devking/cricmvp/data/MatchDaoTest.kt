package com.devking.cricmvp.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.devking.cricmvp.data.db.AppDatabase
import com.devking.cricmvp.domain.model.Delivery
import com.devking.cricmvp.domain.model.EventType
import com.devking.cricmvp.domain.model.InningsEvent
import com.devking.cricmvp.domain.model.MatchConfig
import com.devking.cricmvp.domain.model.MatchStatus
import com.devking.cricmvp.domain.model.ScoringMode
import com.devking.cricmvp.domain.model.ShotZone
import com.devking.cricmvp.domain.model.Team
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * INSTRUMENTED test: runs on the emulator against a real SQLite database
 * (kept in memory, so each test starts empty and nothing is left on the device).
 * Run with: ./gradlew connectedDebugAndroidTest  (an emulator must be running)
 *
 * KOTLIN NOTE - `runTest { }` (kotlinx-coroutines-test) runs a coroutine inside a test,
 * so we can call `suspend` functions like repository.createMatch(...).
 * `flow.first()` collects a Flow until its first value and returns it.
 */
@RunWith(AndroidJUnit4::class)
class MatchDaoTest {

    private lateinit var db: AppDatabase
    private lateinit var repository: MatchRepository

    private val config = MatchConfig(
        teamAName = "Tigers", teamBName = "Warriors", battingFirst = Team.A,
        oversPerInnings = 5, playersPerTeam = 3, scoringMode = ScoringMode.BASIC,
        lastManStands = false, noLbw = true, oneTipOneHand = false,
    )

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        repository = MatchRepository(db.matchDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun newMatch(): Long = repository.createMatch(
        config,
        teamANames = listOf("Rohit", "Virat", "Surya"),
        teamBNames = listOf("Bumrah", "Jadeja", "Kuldeep"),
    )

    @Test
    fun createMatchStoresPlayersInOrder() = runTest {
        val id = newMatch()

        val snapshot = repository.observeMatch(id).first()

        assertEquals(config, snapshot.config)
        assertEquals(MatchStatus.IN_PROGRESS, snapshot.status)
        assertEquals(listOf("Rohit", "Virat", "Surya"), snapshot.players.filter { it.team == Team.A }.map { it.name })
        assertEquals(listOf("Bumrah", "Jadeja", "Kuldeep"), snapshot.players.filter { it.team == Team.B }.map { it.name })
        assertEquals(id, repository.inProgressMatchId())
    }

    @Test
    fun logRoundTripKeepsOrderAcrossBallsAndEvents() = runTest {
        val id = newMatch()
        val players = repository.observeMatch(id).first().players
        val (rohit, virat) = players.take(2)            // KOTLIN NOTE - destructuring: two vals from a list
        val bumrah = players.first { it.team == Team.B }

        repository.addEvent(id, InningsEvent(1, 0, EventType.NEW_BATTER, rohit.id, onStrike = true))
        repository.addEvent(id, InningsEvent(1, 0, EventType.NEW_BATTER, virat.id))
        repository.addEvent(id, InningsEvent(1, 0, EventType.NEW_BOWLER, bumrah.id))
        repository.addDelivery(id, Delivery(1, 0, rohit.id, virat.id, bumrah.id, runsOffBat = 4, isBoundary = true))
        repository.addDelivery(id, Delivery(1, 0, rohit.id, virat.id, bumrah.id, isWide = true))
        repository.addDelivery(id, Delivery(1, 0, rohit.id, virat.id, bumrah.id, runsOffBat = 1))

        val log = repository.observeMatch(id).first().log

        assertEquals(listOf(1, 2, 3, 4, 5, 6), log.map { it.sequence })
        assertEquals(listOf("E", "E", "E", "B", "B", "B"), log.map { if (it is Delivery) "B" else "E" })
        val wide = log[4] as Delivery
        assertEquals(true, wide.isWide)
    }

    @Test
    fun undoReopensCompletedMatch() = runTest {
        val id = newMatch()
        val players = repository.observeMatch(id).first().players
        repository.addEvent(id, InningsEvent(1, 0, EventType.NEW_BATTER, players[0].id, onStrike = true))
        repository.complete(id, resultText = "Tigers won by 4 runs", potmPlayerId = players[0].id)

        val last = repository.observeMatch(id).first().log.last()
        repository.undo(id, listOf(last))

        val snapshot = repository.observeMatch(id).first()
        assertEquals(MatchStatus.IN_PROGRESS, snapshot.status)
        assertNull(snapshot.resultText)
        assertNull(snapshot.potmPlayerId)
        assertEquals(0, snapshot.log.size)
    }

    @Test
    fun deleteCascadesToBalls() = runTest {
        val id = newMatch()
        val p = repository.observeMatch(id).first().players
        repository.addDelivery(id, Delivery(1, 0, p[0].id, p[1].id, p[3].id))
        assertEquals(1, db.matchDao().countBalls(id))

        repository.delete(id)

        assertEquals(0, db.matchDao().countBalls(id))
        assertNull(repository.inProgressMatchId())
    }

    @Test
    fun setShotZoneUpdatesOnlyThatBall() = runTest {
        val id = newMatch()
        val p = repository.observeMatch(id).first().players
        repository.addDelivery(id, Delivery(1, 0, p[0].id, p[1].id, p[3].id, runsOffBat = 4, isBoundary = true))
        repository.addDelivery(id, Delivery(1, 0, p[0].id, p[1].id, p[3].id, runsOffBat = 1))
        val (four, single) = repository.observeMatch(id).first().log.map { it as Delivery }

        repository.setShotZone(id, four.id, ShotZone.COVER)

        val log = repository.observeMatch(id).first().log.map { it as Delivery }
        assertEquals(ShotZone.COVER, log.first { it.id == four.id }.shotZone)
        assertNull(log.first { it.id == single.id }.shotZone)
    }
}
