package com.devking.cricmvp.ui.scoring

import com.devking.cricmvp.domain.model.Delivery

/** Colour family of a "this over" chip. The Fragment maps each to a colour. */
enum class BallKind { DOT, RUNS, FOUR, SIX, EXTRA, WICKET }

/**
 * Short scorer's notation for one ball: "•", "2", "4", "wd+1", "nb+4", "1b", "2lb", "W", "W+1".
 * Plain Kotlin (no Android), so it's unit-tested.
 *
 * KOTLIN NOTE - returning `text to kind` gives a Pair<String, BallKind>; callers can unpack it
 * with `val (text, kind) = ball.label()` (destructuring).
 */
fun Delivery.label(): Pair<String, BallKind> {
    val ran = runsOffBat + byes + legByes
    return when {
        wicketType != null -> (if (ran > 0) "W+$ran" else "W") to BallKind.WICKET
        isWide -> (if (byes > 0) "wd+$byes" else "wd") to BallKind.EXTRA
        isNoBall -> (if (ran > 0) "nb+$ran" else "nb") to BallKind.EXTRA
        byes > 0 -> "${byes}b" to BallKind.RUNS
        legByes > 0 -> "${legByes}lb" to BallKind.RUNS
        isBoundary && runsOffBat == 4 -> "4" to BallKind.FOUR
        isBoundary && runsOffBat == 6 -> "6" to BallKind.SIX
        runsOffBat > 0 -> "$runsOffBat" to BallKind.RUNS
        else -> "•" to BallKind.DOT
    }
}
