package com.devking.cricmvp.ui.scoring

import com.devking.cricmvp.domain.model.Delivery
import com.devking.cricmvp.domain.model.WicketType
import org.junit.Assert.assertEquals
import org.junit.Test

/** The short text on each "this over" chip, and which colour family it gets. */
class BallLabelTest {

    private val dot = Delivery(innings = 1, sequence = 1, strikerId = 1, nonStrikerId = 2, bowlerId = 11)

    @Test
    fun dotBallIsADot() = assertEquals("•" to BallKind.DOT, dot.label())

    @Test
    fun runsShowTheNumber() = assertEquals("2" to BallKind.RUNS, dot.copy(runsOffBat = 2).label())

    @Test
    fun boundariesGetTheirOwnKind() {
        assertEquals("4" to BallKind.FOUR, dot.copy(runsOffBat = 4, isBoundary = true).label())
        assertEquals("6" to BallKind.SIX, dot.copy(runsOffBat = 6, isBoundary = true).label())
        assertEquals("4" to BallKind.RUNS, dot.copy(runsOffBat = 4).label()) // all run, not a boundary
    }

    @Test
    fun extrasShowTypeAndRuns() {
        assertEquals("wd" to BallKind.EXTRA, dot.copy(isWide = true).label())
        assertEquals("wd+2" to BallKind.EXTRA, dot.copy(isWide = true, byes = 2).label())
        assertEquals("nb+4" to BallKind.EXTRA, dot.copy(isNoBall = true, runsOffBat = 4, isBoundary = true).label())
        assertEquals("1b" to BallKind.RUNS, dot.copy(byes = 1).label())
        assertEquals("2lb" to BallKind.RUNS, dot.copy(legByes = 2).label())
    }

    @Test
    fun wicketWins() {
        assertEquals("W" to BallKind.WICKET, dot.copy(wicketType = WicketType.BOWLED).label())
        assertEquals("W+1" to BallKind.WICKET, dot.copy(wicketType = WicketType.RUN_OUT, runsOffBat = 1).label())
    }
}
