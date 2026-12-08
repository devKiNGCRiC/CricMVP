package com.devking.cricmvp.ui.newmatch

import com.devking.cricmvp.domain.model.MatchConfig
import com.devking.cricmvp.domain.model.ScoringMode
import com.devking.cricmvp.domain.model.Team

/**
 * Everything typed or chosen on the New Match screen, as one immutable value.
 * The ViewModel holds the current NewMatchForm; every change makes a new copy.
 *
 * Gully defaults: 6 overs, 6 a side, no LBW (rarely an umpire to judge it).
 */
data class NewMatchForm(
    val teamAName: String = "",
    val teamBName: String = "",
    val overs: Int = 6,
    val playersPerTeam: Int = 6,
    val battingFirst: Team = Team.A,
    val scoringMode: ScoringMode = ScoringMode.BASIC,
    val lastManStands: Boolean = false,
    val noLbw: Boolean = true,
    val oneTipOneHand: Boolean = false,
    val teamANames: List<String> = List(6) { "" },
    val teamBNames: List<String> = List(6) { "" },
    // KOTLIN NOTE - `List(6) { "" }` creates a list of 6 items, each from the lambda (here "").
) {
    /** Turn a validated form into the domain's MatchConfig (names trimmed). */
    fun toConfig() = MatchConfig(
        teamAName = teamAName.trim(),
        teamBName = teamBName.trim(),
        battingFirst = battingFirst,
        oversPerInnings = overs,
        playersPerTeam = playersPerTeam,
        scoringMode = scoringMode,
        lastManStands = lastManStands,
        noLbw = noLbw,
        oneTipOneHand = oneTipOneHand,
    )
}

/** What can be wrong with the form. The screen maps each one to a message in strings.xml. */
enum class FormError { TEAM_A_BLANK, TEAM_B_BLANK, SAME_TEAM_NAMES, OVERS_OUT_OF_RANGE, PLAYERS_OUT_OF_RANGE }

/**
 * Pure validation rules, kept out of the Fragment and the ViewModel so they're unit-tested
 * on the JVM. Player names are never an error: a blank name becomes "Player 3", so the
 * scorer can start a match in seconds and fix names later.
 */
object NewMatchValidator {
    const val MIN_OVERS = 1
    const val MAX_OVERS = 50
    const val MIN_PLAYERS = 2
    const val MAX_PLAYERS = 11

    fun validate(form: NewMatchForm): List<FormError> {
        /*
         * KOTLIN NOTE - `buildList { add(...) }` creates a List by running the block with a
         * mutable list as `this`, then returns it read-only. Java: new ArrayList<>(), add..., return.
         */
        return buildList {
            val a = form.teamAName.trim()
            val b = form.teamBName.trim()
            if (a.isEmpty()) add(FormError.TEAM_A_BLANK)
            if (b.isEmpty()) add(FormError.TEAM_B_BLANK)
            if (a.isNotEmpty() && a.equals(b, ignoreCase = true)) add(FormError.SAME_TEAM_NAMES)
            // KOTLIN NOTE - ranges: `x !in 1..50` is "x < 1 || x > 50". `..` builds an inclusive range.
            if (form.overs !in MIN_OVERS..MAX_OVERS) add(FormError.OVERS_OUT_OF_RANGE)
            if (form.playersPerTeam !in MIN_PLAYERS..MAX_PLAYERS) add(FormError.PLAYERS_OUT_OF_RANGE)
        }
    }

    /**
     * Trim names and replace blanks with "Player N" (N = position in the list, from 1).
     * `team` is kept in the signature so names could be team-specific later; v1 doesn't need it.
     */
    @Suppress("UNUSED_PARAMETER")
    fun normalizeNames(names: List<String>, team: Team): List<String> =
        names.mapIndexed { index, raw ->
            val name = raw.trim()
            if (name.isEmpty()) "Player ${index + 1}" else name
        }

    /** Grow (with blanks) or shrink a names list when "players per team" changes. */
    fun resizeNames(names: List<String>, size: Int): List<String> =
        List(size) { index -> names.getOrElse(index) { "" } }
}
