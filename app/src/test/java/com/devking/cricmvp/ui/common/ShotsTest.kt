package com.devking.cricmvp.ui.common

import com.devking.cricmvp.domain.engine.TestLogBuilder
import com.devking.cricmvp.domain.model.ShotZone
import com.devking.cricmvp.domain.model.WicketType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShotsTest {

    @Test
    fun shotsGoToTheStrikerWithTheirRuns() {
        val log = TestLogBuilder().openers() // 1 on strike, 2 at the other end
            .ball(runsOffBat = 4, isBoundary = true, shotZone = ShotZone.COVER)
            .ball(runsOffBat = 1, shotZone = ShotZone.MID_WICKET) // 2 now on strike
            .ball(runsOffBat = 6, isBoundary = true, shotZone = ShotZone.SQUARE_LEG)
            .log()

        val shots = log.shotsByBatter()

        assertEquals(listOf(ShotZone.COVER to 4, ShotZone.MID_WICKET to 1), shots[1L])
        assertEquals(listOf(ShotZone.SQUARE_LEG to 6), shots[2L])
    }

    @Test
    fun ballsWithoutAZoneAreLeftOut() {
        val log = TestLogBuilder().openers()
            .ball(runsOffBat = 2) // skipped in the picker, or a Basic match
            .ball(runsOffBat = 1, isNoBall = true) // no zone either
            .log()

        assertTrue(log.shotsByBatter().isEmpty())
    }

    @Test
    fun aCatchKeepsItsZoneWithZeroRuns() {
        val log = TestLogBuilder().openers()
            .ball(wicketType = WicketType.CAUGHT, dismissedPlayerId = 1, fielderId = 12, shotZone = ShotZone.POINT)
            .log()

        assertEquals(listOf(ShotZone.POINT to 0), log.shotsByBatter()[1L])
    }

    @Test
    fun bothInningsAreIncluded() {
        val log = TestLogBuilder().openers()
            .ball(runsOffBat = 4, isBoundary = true, shotZone = ShotZone.COVER)
            .secondInnings().openers(striker = 11, nonStriker = 12, bowler = 1)
            .ball(runsOffBat = 3, shotZone = ShotZone.FINE_LEG)
            .log()

        val shots = log.shotsByBatter()

        assertEquals(listOf(ShotZone.COVER to 4), shots[1L])
        assertEquals(listOf(ShotZone.FINE_LEG to 3), shots[11L])
    }
}
