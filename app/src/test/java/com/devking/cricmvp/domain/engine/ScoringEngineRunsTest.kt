package com.devking.cricmvp.domain.engine

import com.devking.cricmvp.domain.model.BatterLine
import com.devking.cricmvp.domain.model.BowlerLine
import com.devking.cricmvp.domain.model.InningsState
import com.devking.cricmvp.domain.model.Phase
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Unit tests for runs, extras, overs and strike rotation.
 * They run on your computer's JVM in milliseconds (no emulator), because
 * ScoringEngine is plain Kotlin with no Android code.
 *
 * Every test: openers are 1 (on strike) and 2, opening bowler is 11.
 *
 * KOTLIN NOTE - backtick function names: `fun \`single rotates strike\`()` is legal for
 * test names in JVM tests; we use normal camelCase here to match the plan's test names.
 */
class ScoringEngineRunsTest {

    private fun start() = TestLogBuilder().openers()

    // Small helpers so assertions read clearly.
    // KOTLIN NOTE - `first { ... }` returns the first list element matching the lambda.
    // `it` is the implicit name of a lambda's single parameter.
    private fun InningsState.batter(id: Long): BatterLine = batting.first { it.playerId == id }
    private fun InningsState.bowler(id: Long): BowlerLine = bowling.first { it.playerId == id }

    @Test
    fun sixDotBallsCompleteOverSwapStrikeAndNeedBowler() {
        val state = start().dots(6).state()
        val innings = state.current!!

        assertEquals(6, innings.legalBalls)
        assertEquals("1.0", formatOvers(innings.legalBalls))
        assertEquals(2L, innings.strikerId)
        assertEquals(Phase.NEEDS_BOWLER, state.phase)
        assertEquals(11L, innings.lastOverBowlerId)
        assertEquals(1, innings.bowler(11).maidens)
    }

    @Test
    fun singleRotatesStrike() {
        val innings = start().ball(runsOffBat = 1).state().current!!

        assertEquals(1, innings.runs)
        assertEquals(2L, innings.strikerId)
        assertEquals(1, innings.batter(1).runs)
        assertEquals(1, innings.batter(1).balls)
    }

    @Test
    fun boundaryFourDoesNotRotateAndCountsFour() {
        val innings = start().ball(runsOffBat = 4, isBoundary = true).state().current!!

        assertEquals(4, innings.runs)
        assertEquals(1L, innings.strikerId)
        assertEquals(1, innings.batter(1).fours)
    }

    @Test
    fun allRunFourCountsRunsButNotFour() {
        val innings = start().ball(runsOffBat = 4, isBoundary = false).state().current!!

        assertEquals(4, innings.batter(1).runs)
        assertEquals(0, innings.batter(1).fours)
        assertEquals(1L, innings.strikerId) // 4 runs ran = even = no change of strike
    }

    @Test
    fun wideAddsOneNotLegalNotFaced() {
        val innings = start().ball(isWide = true).state().current!!

        assertEquals(1, innings.runs)
        assertEquals(0, innings.legalBalls)
        assertEquals(0, innings.batter(1).balls)
        assertEquals(1, innings.bowler(11).runsConceded)
        assertEquals(1, innings.extras.wides)
    }

    @Test
    fun wideWithTwoRunsIsThreeWidesNoRotation() {
        val innings = start().ball(isWide = true, byes = 2).state().current!!

        assertEquals(3, innings.runs)
        assertEquals(3, innings.extras.wides)
        assertEquals(0, innings.extras.byes)
        assertEquals(3, innings.bowler(11).runsConceded)
        assertEquals(1L, innings.strikerId)
    }

    @Test
    fun noBallFourCreditsBatterFiveRunsFacedNotLegal() {
        val innings = start().ball(isNoBall = true, runsOffBat = 4, isBoundary = true).state().current!!

        assertEquals(5, innings.runs)
        assertEquals(4, innings.batter(1).runs)
        assertEquals(1, innings.batter(1).balls)
        assertEquals(0, innings.legalBalls)
        assertEquals(5, innings.bowler(11).runsConceded)
        assertEquals(1, innings.extras.noBalls)
    }

    @Test
    fun noBallPlusOneByeRotates() {
        val innings = start().ball(isNoBall = true, byes = 1).state().current!!

        assertEquals(2, innings.runs)
        assertEquals(1, innings.extras.noBalls)
        assertEquals(1, innings.extras.byes)
        assertEquals(2L, innings.strikerId)
    }

    @Test
    fun byesNotChargedToBowler() {
        val innings = start().ball(byes = 2).state().current!!

        assertEquals(2, innings.runs)
        assertEquals(0, innings.bowler(11).runsConceded)
        assertEquals(1, innings.batter(1).balls)
        assertEquals(0, innings.batter(1).runs)
    }

    @Test
    fun formatOversExamples() {
        assertEquals("0.0", formatOvers(0))
        assertEquals("0.5", formatOvers(5))
        assertEquals("1.0", formatOvers(6))
        assertEquals("4.3", formatOvers(27))
    }
}
