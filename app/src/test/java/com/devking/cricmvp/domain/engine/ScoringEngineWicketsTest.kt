package com.devking.cricmvp.domain.engine

import com.devking.cricmvp.domain.model.BatterLine
import com.devking.cricmvp.domain.model.BowlerLine
import com.devking.cricmvp.domain.model.EventType
import com.devking.cricmvp.domain.model.InningsState
import com.devking.cricmvp.domain.model.Phase
import com.devking.cricmvp.domain.model.WicketType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Wickets, the new batter's end, retirements and "last man stands".
 * Default match: 3-a-side, 2 overs. Openers 1 (on strike) and 2, bowler 11.
 */
class ScoringEngineWicketsTest {

    private fun start(config: com.devking.cricmvp.domain.model.MatchConfig = TestLogBuilder.threeASide()) =
        TestLogBuilder(config).openers()

    private fun InningsState.batter(id: Long): BatterLine = batting.first { it.playerId == id }
    private fun InningsState.bowler(id: Long): BowlerLine = bowling.first { it.playerId == id }

    @Test
    fun caughtCreditsBowlerAndFielderVacatesStrikerEnd() {
        val state = start()
            .ball(wicketType = WicketType.CAUGHT, dismissedPlayerId = 1, fielderId = 12)
            .state()
        val innings = state.current!!

        assertEquals(1, innings.wickets)
        assertEquals(1, innings.bowler(11).wickets)
        assertEquals(12L, innings.batter(1).dismissal!!.fielderId)
        assertEquals(Phase.NEEDS_BATTER, state.phase)
        assertEquals(true, innings.vacantEndIsStrike)
    }

    @Test
    fun caughtOnLastBallOfOverVacantEndIsNonStrike() {
        val innings = start()
            .dots(5)
            .ball(wicketType = WicketType.CAUGHT, dismissedPlayerId = 1, fielderId = 12)
            .state().current!!

        // Over ended, so the batters "change ends": the vacant end is now the non-striker's.
        assertEquals(false, innings.vacantEndIsStrike)
        assertEquals(2L, innings.strikerId)
    }

    @Test
    fun runOutNonStrikerAfterOneRun() {
        val innings = start()
            .ball(runsOffBat = 1, wicketType = WicketType.RUN_OUT, dismissedPlayerId = 2, fielderId = 13)
            .state().current!!

        assertEquals(1, innings.runs)
        assertEquals(1, innings.batter(1).runs)
        assertEquals(0, innings.bowler(11).wickets) // run outs aren't credited to the bowler
        // After one run, batter 2 was heading to the striker's end, so that end is empty.
        assertEquals(true, innings.vacantEndIsStrike)
        assertEquals(1L, innings.nonStrikerId)
    }

    @Test
    fun newBatterOnStrikeFillsVacantEnd() {
        val state = start()
            .ball(wicketType = WicketType.BOWLED, dismissedPlayerId = 1)
            .event(EventType.NEW_BATTER, 3, onStrike = true)
            .state()

        assertEquals(3L, state.current!!.strikerId)
        assertEquals(2L, state.current!!.nonStrikerId)
        assertEquals(Phase.IN_PLAY, state.phase)
    }

    @Test
    fun retiredHurtIsNotWicketAndCanReturn() {
        val builder = start()
            .ball(runsOffBat = 2)
            .event(EventType.RETIRED_HURT, 1)

        val afterRetiring = builder.state()
        assertEquals(0, afterRetiring.current!!.wickets)
        assertEquals(EventType.RETIRED_HURT, afterRetiring.current!!.batter(1).retired)
        assertEquals(Phase.NEEDS_BATTER, afterRetiring.phase)

        val afterReturn = builder
            .event(EventType.NEW_BATTER, 3, onStrike = true)
            .ball(wicketType = WicketType.BOWLED, dismissedPlayerId = 3)
            .event(EventType.NEW_BATTER, 1, onStrike = true)
            .state().current!!

        assertNull(afterReturn.batter(1).retired)
        assertEquals(2, afterReturn.batter(1).runs) // continues the same innings
        assertEquals(1L, afterReturn.strikerId)
    }

    @Test
    fun retiredOutCountsAsWicketNotBowler() {
        val state = start().event(EventType.RETIRED_OUT, 1).state()
        val innings = state.current!!

        assertEquals(1, innings.wickets)
        assertEquals(0, innings.bowler(11).wickets)
        assertEquals(0, innings.legalBalls)
        assertTrue(innings.batter(1).isOut)
        assertEquals(Phase.NEEDS_BATTER, state.phase)
    }

    @Test
    fun lastManStandsLoneBatterNoRotation() {
        val builder = start(TestLogBuilder.threeASide(lastManStands = true))
            .ball(wicketType = WicketType.BOWLED, dismissedPlayerId = 1)
            .event(EventType.NEW_BATTER, 3, onStrike = true)
            .ball(wicketType = WicketType.BOWLED, dismissedPlayerId = 3)

        val alone = builder.state()
        assertEquals(2L, alone.current!!.strikerId)
        assertNull(alone.current!!.nonStrikerId)
        assertEquals(Phase.IN_PLAY, alone.phase) // no new batter needed

        val afterSingle = builder.ball(runsOffBat = 1).state().current!!
        assertEquals(2L, afterSingle.strikerId) // nobody to swap with

        val afterOver = builder.dots(3).state().current!!
        assertEquals(6, afterOver.legalBalls)
        assertEquals(2L, afterOver.strikerId) // still on strike at the end of the over

        val allOut = builder.bowler(12).ball(wicketType = WicketType.BOWLED, dismissedPlayerId = 2).state()
        assertEquals(3, allOut.current!!.wickets)
        assertTrue(allOut.current!!.isComplete)
    }
}
