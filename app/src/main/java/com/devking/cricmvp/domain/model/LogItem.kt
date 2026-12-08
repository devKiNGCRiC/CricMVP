package com.devking.cricmvp.domain.model

/**
 * One entry in a match's ball-by-ball log: either a Delivery or an InningsEvent.
 * THE LOG IS THE SINGLE SOURCE OF TRUTH. The score, scorecard and Player of the Match
 * are all calculated by replaying it (see ScoringEngine).
 *
 * KOTLIN NOTE - `sealed interface`: an interface whose implementations are all known
 * at compile time (they must be in this module). So a `when (item)` that handles
 * `is Delivery` and `is InningsEvent` is complete, and needs no `else`. If we add a
 * third kind of LogItem, every such `when` becomes a compile error until it handles it.
 * Java 17 has the same idea: `sealed interface LogItem permits Delivery, InningsEvent`.
 *
 * `val innings: Int` inside an interface = every implementation must provide this property.
 */
sealed interface LogItem {
    val innings: Int   // 1 or 2
    val sequence: Int  // order within the innings; balls and events share one counter
}

/**
 * One ball bowled (legal or not).
 *
 * Runs on this delivery = runsOffBat + byes + legByes + 1 (if wide) + 1 (if no-ball).
 * On a wide, `byes` holds runs the batters ran; the Laws count those as wides.
 *
 * KOTLIN NOTE - `override val` implements the interface property in the constructor.
 * Default values (`= 0`, `= false`, `= null`) mean callers only pass what's relevant.
 * `Long?` = may be null (e.g. no fielder for a bowled dismissal).
 */
data class Delivery(
    override val innings: Int,
    override val sequence: Int,
    val strikerId: Long,
    val nonStrikerId: Long?,          // null while the last man bats alone (last man stands)
    val bowlerId: Long,
    val runsOffBat: Int = 0,          // 0..7 (7 allows overthrows)
    val isBoundary: Boolean = false,  // true only when the ball reached the rope (4 or 6)
    val isWide: Boolean = false,
    val isNoBall: Boolean = false,
    val byes: Int = 0,
    val legByes: Int = 0,
    val wicketType: WicketType? = null,
    val dismissedPlayerId: Long? = null,
    val fielderId: Long? = null,
    val shotZone: ShotZone? = null,       // Pro mode only
    val wicketDetail: WicketDetail? = null, // Pro mode only
    val id: Long = 0,                     // database id; 0 until saved
) : LogItem {
    val isLegal: Boolean get() = !isWide && !isNoBall
}

/**
 * Something that happens between balls: a batter comes in, a bowler starts an over,
 * or a batter retires. `onStrike` (NEW_BATTER only) records which end the batter took.
 */
data class InningsEvent(
    override val innings: Int,
    override val sequence: Int,
    val type: EventType,
    val playerId: Long,
    val onStrike: Boolean = false,
    val id: Long = 0,
) : LogItem
