package com.devking.cricmvp.domain.engine

import com.devking.cricmvp.domain.model.EventType
import com.devking.cricmvp.domain.model.MatchResult
import com.devking.cricmvp.domain.model.Phase
import com.devking.cricmvp.domain.model.Team
import com.devking.cricmvp.domain.model.WicketType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Innings end, target and match result.
 * Team A (1, 2, 3) bats first; Team B (11, 12, 13) chases.
 */
class ScoringEngineResultTest {

    /** 1-over match where Team A scores 10 (a four, a six, four dots). */
    private fun aScoresTen(lastManStands: Boolean = false) =
        TestLogBuilder(TestLogBuilder.threeASide(overs = 1, lastManStands = lastManStands))
            .openers()
            .ball(runsOffBat = 4, isBoundary = true)
            .ball(runsOffBat = 6, isBoundary = true)
            .dots(4)

    /** Team B's openers: 11 on strike, 12, bowled by 1. */
    private fun TestLogBuilder.chase() = secondInnings().openers(striker = 11, nonStriker = 12, bowler = 1)

    @Test
    fun allOutAtPlayersMinusOneEndsInnings() {
        val state = TestLogBuilder().openers()
            .ball(wicketType = WicketType.BOWLED, dismissedPlayerId = 1)
            .event(EventType.NEW_BATTER, 3, onStrike = true)
            .ball(wicketType = WicketType.BOWLED, dismissedPlayerId = 3)
            .state()

        assertTrue(state.current!!.isComplete)
        assertEquals(Phase.INNINGS_BREAK, state.phase)
    }

    @Test
    fun oversCompleteEndsInnings() {
        val state = TestLogBuilder().openers().dots(6).bowler(12).dots(6).state()

        assertEquals(12, state.current!!.legalBalls)
        assertTrue(state.current!!.isComplete)
        assertEquals(Phase.INNINGS_BREAK, state.phase)
    }

    @Test
    fun secondInningsTargetIsFirstRunsPlusOne() {
        val state = aScoresTen().chase().state()

        assertEquals(10, state.innings[0].runs)
        assertEquals(11, state.current!!.target)
        assertEquals(Team.B, state.current!!.battingTeam)
        assertEquals(Phase.IN_PLAY, state.phase)
    }

    @Test
    fun chaseWinsByWickets() {
        val state = aScoresTen().chase()
            .ball(wicketType = WicketType.BOWLED, dismissedPlayerId = 11)
            .event(EventType.NEW_BATTER, 13, onStrike = true)
            .ball(runsOffBat = 6, isBoundary = true)
            .ball(runsOffBat = 6, isBoundary = true)
            .state()

        assertEquals(MatchResult(winner = Team.B, marginRuns = null, marginWickets = 1), state.result)
        assertEquals(Phase.COMPLETED, state.phase)
    }

    @Test
    fun defendWinsByRuns() {
        val state = aScoresTen().chase()
            .ball(runsOffBat = 6, isBoundary = true)
            .dots(5)
            .state()

        assertEquals(MatchResult(winner = Team.A, marginRuns = 4, marginWickets = null), state.result)
        assertEquals(Phase.COMPLETED, state.phase)
    }

    @Test
    fun equalScoresTie() {
        val state = aScoresTen().chase()
            .ball(runsOffBat = 4, isBoundary = true)
            .ball(runsOffBat = 6, isBoundary = true)
            .dots(4)
            .state()

        assertEquals(MatchResult(winner = null, marginRuns = null, marginWickets = null), state.result)
        assertEquals(Phase.COMPLETED, state.phase)
    }

    @Test
    fun noResultWhileSecondInningsInProgress() {
        val state = aScoresTen().chase().ball(runsOffBat = 1).state()

        assertNull(state.result)
    }

    @Test
    fun lastManStandsWinByWicketsCountsFromPlayers() {
        val state = TestLogBuilder(TestLogBuilder.threeASide(overs = 1, lastManStands = true))
            .openers()
            .ball(runsOffBat = 4, isBoundary = true)
            .dots(5)
            .chase()
            .ball(wicketType = WicketType.BOWLED, dismissedPlayerId = 11)
            .event(EventType.NEW_BATTER, 13, onStrike = true)
            .ball(runsOffBat = 6, isBoundary = true)
            .state()

        // All out = 3 wickets with last man stands; 1 lost -> won by 2 wickets.
        assertEquals(MatchResult(winner = Team.B, marginRuns = null, marginWickets = 2), state.result)
    }

    @Test
    fun tinyMatchTwoPlayersAllOutAfterOneWicket() {
        val state = TestLogBuilder(TestLogBuilder.threeASide(overs = 1, players = 2))
            .openers()
            .ball(wicketType = WicketType.BOWLED, dismissedPlayerId = 1)
            .state()

        assertEquals(Phase.INNINGS_BREAK, state.phase)
    }

    @Test
    fun tinyMatchLastManStandsTwoPlayers() {
        val builder = TestLogBuilder(TestLogBuilder.threeASide(overs = 1, players = 2, lastManStands = true))
            .openers()
            .ball(wicketType = WicketType.BOWLED, dismissedPlayerId = 1)

        val alone = builder.state()
        assertEquals(Phase.IN_PLAY, alone.phase)
        assertEquals(2L, alone.current!!.strikerId)

        val over = builder.ball(wicketType = WicketType.BOWLED, dismissedPlayerId = 2).state()
        assertEquals(Phase.INNINGS_BREAK, over.phase)
    }
}
