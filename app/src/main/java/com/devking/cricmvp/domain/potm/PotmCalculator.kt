package com.devking.cricmvp.domain.potm

import com.devking.cricmvp.domain.model.Delivery
import com.devking.cricmvp.domain.model.LogItem
import com.devking.cricmvp.domain.model.MatchState
import com.devking.cricmvp.domain.model.Phase
import com.devking.cricmvp.domain.model.Player
import com.devking.cricmvp.domain.model.Team
import com.devking.cricmvp.domain.model.WicketType
import kotlin.math.roundToLong

/**
 * Picks the Player of the Match with a points formula anyone can check.
 *
 * FAIRNESS PRINCIPLE: judge each performance against THIS match, not against fixed numbers.
 * A gully match can be 4 overs on a slow concrete pitch or 20 overs on a small ground, so
 * "30 off 20" means different things in each. The par is the match's own scoring rate,
 * runs per ball = all runs / all legal balls (both innings):
 *
 * - Batting tempo   = 0.5 x (runs - balls faced x par)    -> faster than par earns points
 * - Bowling economy = 1.0 x (balls bowled x par - runs)   -> cheaper than par earns points
 *
 * Both only count from 6 balls (one over) up, so one lucky hit or one wild ball can't swing it.
 * Runs, boundaries, wickets and fielding are flat points on top (see the constants).
 *
 * Ties: the player from the winning team, then the most wickets + catches/run outs/stumpings,
 * then the lower player id (so the answer never changes between two runs).
 *
 * MVVM role: DOMAIN. Pure Kotlin, no Android, fully unit-tested (PotmCalculatorTest).
 * It reads the replayed MatchState for runs and balls, and the raw log for fielders, because the
 * scorecard lines don't record who took a catch.
 */
object PotmCalculator {
    const val PER_RUN = 1.0
    const val PER_FOUR = 1.0
    const val PER_SIX = 2.0
    const val TEMPO_WEIGHT = 0.5
    const val PER_WICKET = 20.0
    const val ECONOMY_WEIGHT = 1.0
    const val PER_FIELDING_DISMISSAL = 8.0
    const val MIN_BALLS = 6

    private val FIELDING_TYPES = setOf(WicketType.CAUGHT, WicketType.RUN_OUT, WicketType.STUMPED)

    /** Total runs / total legal balls over both innings; 0.0 before any legal ball. */
    fun matchRunsPerBall(state: MatchState): Double {
        val balls = state.innings.sumOf { it.legalBalls }
        return if (balls == 0) 0.0 else state.innings.sumOf { it.runs }.toDouble() / balls
    }

    /** Points for everyone who batted, bowled or fielded, best first (ties broken as described above). */
    fun calculate(state: MatchState, log: List<LogItem>): List<PlayerPoints> {
        val par = matchRunsPerBall(state)

        // A mutable builder per player; `getOrPut` creates it the first time we meet that player.
        // KOTLIN NOTE - `class` inside a function body is a LOCAL class, visible only here.
        class Tally(val team: Team) {
            var runs = 0.0; var bonus = 0.0; var tempo = 0.0
            var wickets = 0.0; var economy = 0.0; var fielding = 0.0; var dismissals = 0
        }
        val tallies = linkedMapOf<Long, Tally>()

        for (innings in state.innings) {
            val fieldingTeam = innings.battingTeam.other()
            for (line in innings.batting) {
                val t = tallies.getOrPut(line.playerId) { Tally(innings.battingTeam) }
                t.runs += line.runs * PER_RUN
                t.bonus += line.fours * PER_FOUR + line.sixes * PER_SIX
                if (line.balls >= MIN_BALLS) t.tempo += TEMPO_WEIGHT * (line.runs - line.balls * par)
            }
            for (line in innings.bowling) {
                val t = tallies.getOrPut(line.playerId) { Tally(fieldingTeam) }
                t.wickets += line.wickets * PER_WICKET
                t.dismissals += line.wickets
                if (line.legalBalls >= MIN_BALLS) t.economy += ECONOMY_WEIGHT * (line.legalBalls * par - line.runsConceded)
            }
        }

        // Fielders: catches, run outs and stumpings straight from the ball-by-ball log.
        // `filterIsInstance<Delivery>()` keeps only balls (not new-batter/bowler events) and casts them.
        for (ball in log.filterIsInstance<Delivery>()) {
            val fielder = ball.fielderId ?: continue
            if (ball.wicketType !in FIELDING_TYPES) continue
            val team = state.innings.getOrNull(ball.innings - 1)?.battingTeam?.other() ?: continue
            val t = tallies.getOrPut(fielder) { Tally(team) }
            t.fielding += PER_FIELDING_DISMISSAL
            t.dismissals += 1
        }

        val points = tallies.map { (id, t) ->
            PlayerPoints(id, t.team, t.runs, t.bonus, t.tempo, t.wickets, t.economy, t.fielding, t.dismissals)
        }
        val winner = state.result?.winner
        // Compare totals in hundredths so 39.0 and 38.99999999 (floating point) count as equal.
        return points.sortedWith(
            compareByDescending<PlayerPoints> { (it.total * 100).roundToLong() }
                .thenByDescending { winner != null && it.team == winner }
                .thenByDescending { it.dismissals }
                .thenBy { it.playerId },
        )
    }

    /** The Player of the Match's id, or null while the match isn't COMPLETED (abandoned has none). */
    fun playerOfTheMatch(state: MatchState, log: List<LogItem>, players: List<Player>): Long? {
        if (state.phase != Phase.COMPLETED) return null
        val known = players.map { it.id }.toSet()
        // An empty players list means "don't filter" (handy in tests and before players load).
        return calculate(state, log).firstOrNull { known.isEmpty() || it.playerId in known }?.playerId
    }
}
