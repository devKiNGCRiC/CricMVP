package com.devking.cricmvp.domain.engine

import com.devking.cricmvp.domain.model.Delivery
import com.devking.cricmvp.domain.model.EventType
import com.devking.cricmvp.domain.model.InningsEvent
import com.devking.cricmvp.domain.model.LogItem
import com.devking.cricmvp.domain.model.WicketType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What one tap on Undo removes from the log.
 * Rule: the last item, but a "new batter" or "new bowler" choice that was FORCED by the
 * ball before it (a wicket, or the end of an over) is undone together with that ball.
 */
class UndoPlannerTest {

    private fun start() = TestLogBuilder().openers()

    /** Short description of each item, so failures print readably: "ball", "NEW_BATTER 3"... */
    private fun describe(items: List<LogItem>): List<String> = items.map {
        when (it) {
            is Delivery -> "ball"
            is InningsEvent -> "${it.type} ${it.playerId}"
        }
    }

    @Test
    fun undoOnEmptyLogReturnsNothing() {
        assertTrue(UndoPlanner.itemsToUndo(emptyList()).isEmpty())
    }

    @Test
    fun undoPlainBallRemovesOnlyThatBall() {
        val log = start().ball(runsOffBat = 1).ball(runsOffBat = 2).log()

        val undo = UndoPlanner.itemsToUndo(log)

        assertEquals(listOf(log.last()), undo)
    }

    @Test
    fun undoWicketRemovesBallAndNewBatterTogether() {
        val log = start()
            .ball(wicketType = WicketType.BOWLED, dismissedPlayerId = 1)
            .event(EventType.NEW_BATTER, 3, onStrike = true)
            .log()

        assertEquals(listOf("ball", "NEW_BATTER 3"), describe(UndoPlanner.itemsToUndo(log)))
    }

    @Test
    fun undoLastBallOfOverRemovesBallAndNewBowler() {
        val log = start().dots(6).bowler(12).log()

        assertEquals(listOf("ball", "NEW_BOWLER 12"), describe(UndoPlanner.itemsToUndo(log)))
    }

    @Test
    fun undoWicketOnLastBallRemovesBallBatterAndBowler() {
        val log = start()
            .dots(5)
            .ball(wicketType = WicketType.BOWLED, dismissedPlayerId = 1)
            .event(EventType.NEW_BATTER, 3, onStrike = false)
            .bowler(12)
            .log()

        assertEquals(listOf("ball", "NEW_BATTER 3", "NEW_BOWLER 12"), describe(UndoPlanner.itemsToUndo(log)))
    }

    @Test
    fun undoMidOverBowlerChangeRemovesOnlyTheChange() {
        // Bowler 11 got injured after 2 balls; 12 finishes the over. The 2nd ball didn't force it.
        val log = start().dots(2).bowler(12).log()

        assertEquals(listOf("NEW_BOWLER 12"), describe(UndoPlanner.itemsToUndo(log)))
    }

    @Test
    fun undoAtStartOfInnings2RemovesOnlyOpenerEvents() {
        val log = TestLogBuilder(TestLogBuilder.threeASide(overs = 1))
            .openers()
            .dots(6)
            .secondInnings()
            .openers(striker = 11, nonStriker = 12, bowler = 1)
            .log()

        val undo = UndoPlanner.itemsToUndo(log)

        assertEquals(listOf("NEW_BATTER 11", "NEW_BATTER 12", "NEW_BOWLER 1"), describe(undo))
        assertTrue(undo.all { it.innings == 2 })
    }

    @Test
    fun undoRetiredHurtAlone() {
        val log = start().ball(runsOffBat = 1).event(EventType.RETIRED_HURT, 2).log()

        assertEquals(listOf("RETIRED_HURT 2"), describe(UndoPlanner.itemsToUndo(log)))
    }

    @Test
    fun undoNewBatterAfterRetirementRemovesBoth() {
        val log = start()
            .event(EventType.RETIRED_HURT, 1)
            .event(EventType.NEW_BATTER, 3, onStrike = true)
            .log()

        assertEquals(listOf("RETIRED_HURT 1", "NEW_BATTER 3"), describe(UndoPlanner.itemsToUndo(log)))
    }
}
