package com.devking.cricmvp.domain.model

/**
 * The settings chosen on the New Match screen. They never change during a match.
 *
 * KOTLIN NOTE - `data class`: one line replaces a whole Java POJO. From the constructor
 * properties Kotlin generates: getters, equals(), hashCode(), toString() and copy().
 *   Java equivalent: a class with 9 private final fields, a constructor, 9 getters,
 *   equals/hashCode/toString... about 80 lines.
 * `val` properties are read-only, so a MatchConfig is IMMUTABLE: safe to share anywhere.
 * To "change" one, you make a modified copy: config.copy(oversPerInnings = 10)
 */
data class MatchConfig(
    val teamAName: String,
    val teamBName: String,
    val battingFirst: Team,
    val oversPerInnings: Int,
    val playersPerTeam: Int,
    val scoringMode: ScoringMode,
    val lastManStands: Boolean,
    val noLbw: Boolean,
    val oneTipOneHand: Boolean,
) {
    // A property computed from other properties (no field stored; evaluated each time it's read).
    val ballsPerInnings: Int get() = oversPerInnings * 6

    /**
     * Wickets that end an innings. With "last man stands" the last batter bats alone,
     * so every player must be out; otherwise you need a partner, so it's one fewer.
     */
    val allOutWickets: Int get() = if (lastManStands) playersPerTeam else playersPerTeam - 1

    fun teamName(team: Team): String = if (team == Team.A) teamAName else teamBName
}

/** A player in ONE match. Players don't carry across matches in v1. */
data class Player(
    val id: Long,
    val team: Team,
    val name: String,
)
