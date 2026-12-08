package com.devking.cricmvp.domain.engine

import com.devking.cricmvp.domain.model.WicketType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which dismissals the wicket sheet offers, per the Laws of Cricket and house rules. */
class WicketRulesTest {

    private val normal = TestLogBuilder.threeASide()

    @Test
    fun legalBallAllowsEveryType() {
        assertEquals(WicketType.entries.toList(), WicketRules.allowed(normal, isWide = false, isNoBall = false))
    }

    @Test
    fun noBallAllowsOnlyRunOut() {
        assertEquals(listOf(WicketType.RUN_OUT), WicketRules.allowed(normal, isWide = false, isNoBall = true))
    }

    @Test
    fun wideAllowsStumpedAndRunOut() {
        assertEquals(
            listOf(WicketType.RUN_OUT, WicketType.STUMPED),
            WicketRules.allowed(normal, isWide = true, isNoBall = false),
        )
    }

    @Test
    fun noLbwRemovesLbw() {
        val allowed = WicketRules.allowed(normal.copy(noLbw = true), isWide = false, isNoBall = false)

        assertFalse(WicketType.LBW in allowed)
        assertTrue(WicketType.BOWLED in allowed)
    }
}
