package com.devking.cricmvp.domain.model

/*
 * The OUTPUT of ScoringEngine.replay(): everything the screens need, already calculated.
 * All of these are immutable data classes. The UI never edits them; it records a new ball,
 * the log changes, and the engine produces a brand-new MatchState.
 */

/** One batter's line on the scorecard. */
data class BatterLine(
    val playerId: Long,
    val runs: Int,
    val balls: Int,
    val fours: Int,
    val sixes: Int,
    val dismissal: Delivery?,  // the ball they got out on; null = not out
    val retired: EventType?,   // RETIRED_HURT or RETIRED_OUT, else null
) {
    val isOut: Boolean get() = dismissal != null || retired == EventType.RETIRED_OUT
}

/** One bowler's line: O-M-R-W plus extras they gave away. */
data class BowlerLine(
    val playerId: Long,
    val legalBalls: Int,
    val runsConceded: Int,
    val wickets: Int,
    val maidens: Int,
    val wides: Int,
    val noBalls: Int,
)

data class Extras(
    val wides: Int,
    val noBalls: Int,
    val byes: Int,
    val legByes: Int,
) {
    val total: Int get() = wides + noBalls + byes + legByes
}

data class FallOfWicket(
    val wicketNumber: Int,
    val score: Int,
    val playerId: Long,
    val legalBalls: Int,
)

/** Everything about one innings, as of the last log item. */
data class InningsState(
    val number: Int,
    val battingTeam: Team,
    val runs: Int,
    val wickets: Int,
    val legalBalls: Int,
    val extras: Extras,
    val strikerId: Long?,
    val nonStrikerId: Long?,
    val bowlerId: Long?,          // null between overs, until the next bowler is picked
    val lastOverBowlerId: Long?,  // can't bowl the next over
    val batting: List<BatterLine>,  // in batting order
    val bowling: List<BowlerLine>,  // in bowling order
    val fallOfWickets: List<FallOfWicket>,
    val currentOver: List<Delivery>,
    val target: Int?,             // innings 2 only
    val isComplete: Boolean,
    /** After a wicket: is the empty end the striker's end? (default for the new batter) */
    val vacantEndIsStrike: Boolean?,
)

/** winner == null means a tie. Exactly one of marginRuns / marginWickets is set for a win. */
data class MatchResult(
    val winner: Team?,
    val marginRuns: Int?,
    val marginWickets: Int?,
)

data class MatchState(
    val innings: List<InningsState>,
    val phase: Phase,
    val result: MatchResult?,
) {
    /**
     * KOTLIN NOTE - `lastOrNull()` returns the last element, or null if the list is empty
     * (where Java's list.get(size - 1) would throw). The `?` in `InningsState?` makes the
     * caller deal with "no innings yet".
     */
    val current: InningsState? get() = innings.lastOrNull()
}
