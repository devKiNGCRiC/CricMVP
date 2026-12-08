package com.devking.cricmvp.domain.potm

import com.devking.cricmvp.domain.model.Team

/**
 * One player's Player of the Match points, kept as separate parts so the result screen (and the
 * player cards) can show exactly where every point came from. Nothing is hidden in a single number.
 *
 * MVVM role: MODEL. Plain data produced by PotmCalculator and drawn by the result screen.
 */
data class PlayerPoints(
    val playerId: Long,
    val team: Team?,          // which side they played for (null only if they never appeared)
    val runs: Double,         // +1 per run
    val boundaryBonus: Double, // +1 per four, +2 per six, on top of the runs
    val tempo: Double,        // scoring faster (or slower) than this match's par rate
    val wickets: Double,      // +20 per wicket credited to the bowler
    val economy: Double,      // conceding fewer (or more) runs than par
    val fielding: Double,     // +8 per catch, run out or stumping
    val dismissals: Int,      // wickets + fielding dismissals: the second tie-break
) {
    // KOTLIN NOTE - a property with a getter and no stored field: computed on every read.
    // Java: public double getTotal() { return runs + ...; }
    val total: Double get() = runs + boundaryBonus + tempo + wickets + economy + fielding
}
