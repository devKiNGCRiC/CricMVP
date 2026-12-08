package com.devking.cricmvp.domain.engine

import com.devking.cricmvp.domain.model.Delivery
import com.devking.cricmvp.domain.model.EventType
import com.devking.cricmvp.domain.model.InningsEvent
import com.devking.cricmvp.domain.model.LogItem

/**
 * Decides what ONE tap on Undo removes from the ball-by-ball log.
 *
 * Usually that's just the last item. But some choices are forced by the ball before them:
 *  - a wicket forces "who's the new batter?"
 *  - the last ball of an over forces "who bowls next?"
 *  - retiring a batter forces "who comes in?"
 * Undoing only the choice would leave the scorer staring at the same question again,
 * so the forced choice and its cause are removed together.
 *
 * The planner only DECIDES; the repository deletes the rows, and the engine replays
 * the shorter log. This split keeps the rule unit-testable with no database.
 */
object UndoPlanner {

    /** Items to delete, in log order. Empty when there's nothing to undo. */
    fun itemsToUndo(log: List<LogItem>): List<LogItem> {
        val ordered = log.sortedWith(compareBy({ it.innings }, { it.sequence }))
        // KOTLIN NOTE - `?: return emptyList()`: if the log is empty, lastOrNull() is null
        // and we leave the function right away.
        val last = ordered.lastOrNull() ?: return emptyList()

        // A retirement on its own is undone by itself.
        if (last is InningsEvent && last.type.isRetirement()) return listOf(last)

        // Walk back over the trailing "new batter / new bowler" choices.
        var index = ordered.lastIndex
        while (index >= 0 && ordered[index].isNewPlayerChoice() && ordered[index].innings == last.innings) {
            index--
        }
        val choices = ordered.subList(index + 1, ordered.size)
        if (choices.isEmpty()) return listOf(last) // the last item is a ball

        // What came just before those choices, in the same innings?
        val cause = ordered.getOrNull(index)?.takeIf { it.innings == last.innings }
        /*
         * KOTLIN NOTE - `takeIf { condition }` returns the value if the condition is true,
         * otherwise null. Combined with `?.`, `cause` is null if there's no item before the
         * choices OR it belongs to the previous innings (openers of innings 2).
         */
        val forced = when (cause) {
            is Delivery -> cause.wicketType != null || endsAnOver(ordered, cause)
            is InningsEvent -> cause.type.isRetirement()
            null -> false
        }
        // KOTLIN NOTE - `listOf(x) + list` builds a new list; `+` works on collections.
        return if (forced) listOf(cause!!) + choices else choices
    }

    /** Was this the 6th, 12th, 18th... legal ball of its innings? */
    private fun endsAnOver(ordered: List<LogItem>, ball: Delivery): Boolean {
        if (!ball.isLegal) return false
        val legalSoFar = ordered.count {
            it is Delivery && it.innings == ball.innings && it.sequence <= ball.sequence && it.isLegal
        }
        return legalSoFar % 6 == 0
    }

    /*
     * KOTLIN NOTE - EXTENSION FUNCTIONS: `fun LogItem.isNewPlayerChoice()` adds a method to
     * LogItem without editing that class. Inside, `this` is the LogItem. Call it as
     * item.isNewPlayerChoice(). Java has no equivalent; you'd write a static helper
     * isNewPlayerChoice(item). `private` keeps these helpers inside this file.
     */
    private fun LogItem.isNewPlayerChoice(): Boolean =
        this is InningsEvent && (type == EventType.NEW_BATTER || type == EventType.NEW_BOWLER)

    private fun EventType.isRetirement(): Boolean =
        this == EventType.RETIRED_HURT || this == EventType.RETIRED_OUT
}
