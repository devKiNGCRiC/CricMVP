package com.devking.cricmvp.domain.engine

/*
 * KOTLIN NOTE - TOP-LEVEL FUNCTIONS: these functions live directly in the file, not inside
 * a class. Java needs a utility class with static methods (OversUtils.formatOvers(27)).
 * In Kotlin you just import and call formatOvers(27).
 */

/** 27 legal balls -> "4.3" (4 overs and 3 balls). Cricket overs are NOT decimals. */
fun formatOvers(legalBalls: Int): String = "${legalBalls / 6}.${legalBalls % 6}"
// KOTLIN NOTE - string templates: "${expression}" puts a value inside a string.
// Java: (legalBalls / 6) + "." + (legalBalls % 6)

/** Runs per over. Returns 0.0 before any legal ball, instead of dividing by zero. */
fun runRate(runs: Int, legalBalls: Int): Double =
    if (legalBalls == 0) 0.0 else runs * 6.0 / legalBalls
// KOTLIN NOTE - `if` is an expression in Kotlin (it returns a value), so it replaces
// Java's ternary operator `legalBalls == 0 ? 0.0 : runs * 6.0 / legalBalls`.
