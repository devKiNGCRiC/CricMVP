package com.devking.cricmvp.ui.scorecard

import com.devking.cricmvp.R
import com.devking.cricmvp.domain.model.BatterLine
import com.devking.cricmvp.domain.model.Delivery
import com.devking.cricmvp.domain.model.EventType
import com.devking.cricmvp.domain.model.WicketType
import com.devking.cricmvp.ui.common.StringProvider
import org.junit.Assert.assertEquals
import org.junit.Test

/** The scorecard's "how out" column, in standard scorebook shorthand. */
class DismissalTextTest {

    private val english = mapOf(
        R.string.dismissal_not_out to "not out",
        R.string.dismissal_retired_hurt to "retired hurt",
        R.string.dismissal_retired_out to "retired out",
        R.string.dismissal_bowled to "b %1\$s",
        R.string.dismissal_caught to "c %1\$s b %2\$s",
        R.string.dismissal_caught_and_bowled to "c & b %1\$s",
        R.string.dismissal_caught_unknown to "caught b %1\$s",
        R.string.dismissal_lbw to "lbw b %1\$s",
        R.string.dismissal_run_out to "run out (%1\$s)",
        R.string.dismissal_run_out_unknown to "run out",
        R.string.dismissal_stumped to "st %1\$s b %2\$s",
        R.string.dismissal_stumped_unknown to "stumped b %1\$s",
        R.string.dismissal_hit_wicket to "hit wicket b %1\$s",
    )
    private val strings = StringProvider { resId, args -> english.getValue(resId).format(*args) }
    private val names = mapOf(11L to "Amit", 12L to "Ravi")
    private val name: (Long?) -> String = { names[it].orEmpty() }

    private fun outBy(type: WicketType, fielder: Long? = null) = BatterLine(
        playerId = 1, runs = 12, balls = 9, fours = 1, sixes = 0, retired = null,
        dismissal = Delivery(1, 5, strikerId = 1, nonStrikerId = 2, bowlerId = 11, wicketType = type, fielderId = fielder),
    )

    private fun text(line: BatterLine) = line.dismissalText(strings, name)

    @Test
    fun notOut() = assertEquals("not out", text(outBy(WicketType.BOWLED).copy(dismissal = null)))

    @Test
    fun retirements() {
        assertEquals("retired hurt", text(outBy(WicketType.BOWLED).copy(dismissal = null, retired = EventType.RETIRED_HURT)))
        assertEquals("retired out", text(outBy(WicketType.BOWLED).copy(dismissal = null, retired = EventType.RETIRED_OUT)))
    }

    @Test
    fun bowledAndLbw() {
        assertEquals("b Amit", text(outBy(WicketType.BOWLED)))
        assertEquals("lbw b Amit", text(outBy(WicketType.LBW)))
        assertEquals("hit wicket b Amit", text(outBy(WicketType.HIT_WICKET)))
    }

    @Test
    fun caught() {
        assertEquals("c Ravi b Amit", text(outBy(WicketType.CAUGHT, fielder = 12)))
        assertEquals("c & b Amit", text(outBy(WicketType.CAUGHT, fielder = 11)))
        assertEquals("caught b Amit", text(outBy(WicketType.CAUGHT)))
    }

    @Test
    fun runOutNamesOnlyTheFielder() {
        assertEquals("run out (Ravi)", text(outBy(WicketType.RUN_OUT, fielder = 12)))
        assertEquals("run out", text(outBy(WicketType.RUN_OUT)))
    }

    @Test
    fun stumped() {
        assertEquals("st Ravi b Amit", text(outBy(WicketType.STUMPED, fielder = 12)))
        assertEquals("stumped b Amit", text(outBy(WicketType.STUMPED)))
    }
}
