package com.devking.cricmvp.domain.potm

import com.devking.cricmvp.domain.model.BatterLine
import com.devking.cricmvp.domain.model.BowlerLine
import com.devking.cricmvp.domain.model.Delivery
import com.devking.cricmvp.domain.model.Extras
import com.devking.cricmvp.domain.model.InningsState
import com.devking.cricmvp.domain.model.LogItem
import com.devking.cricmvp.domain.model.MatchResult
import com.devking.cricmvp.domain.model.MatchState
import com.devking.cricmvp.domain.model.Phase
import com.devking.cricmvp.domain.model.Player
import com.devking.cricmvp.domain.model.Team
import com.devking.cricmvp.domain.model.WicketType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/*
 * These tests build MatchState by hand instead of replaying balls, so each one can pin the match
 * rate to exactly 1.0 run per ball (innings totals: runs == legal balls). With a par of 1.0 the
 * expected numbers are easy to check by eye.
 */
class PotmCalculatorTest {

    private val players = listOf(1L, 2L, 3L).map { Player(it, Team.A, "A$it") } +
        listOf(11L, 12L, 13L).map { Player(it, Team.B, "B$it") }

    private fun bat(id: Long, runs: Int, balls: Int, fours: Int = 0, sixes: Int = 0) =
        BatterLine(id, runs, balls, fours, sixes, dismissal = null, retired = null)

    private fun bowl(id: Long, balls: Int, runs: Int, wickets: Int = 0) =
        BowlerLine(id, balls, runs, wickets, maidens = 0, wides = 0, noBalls = 0)

    /** One innings whose total is `par` runs off `par` balls, so it adds exactly 1.0 to the rate. */
    private fun innings(
        number: Int,
        team: Team,
        par: Int,
        batting: List<BatterLine> = emptyList(),
        bowling: List<BowlerLine> = emptyList(),
    ) = InningsState(
        number = number, battingTeam = team, runs = par, wickets = 0, legalBalls = par,
        extras = Extras(0, 0, 0, 0), strikerId = null, nonStrikerId = null, bowlerId = null,
        lastOverBowlerId = null, batting = batting, bowling = bowling, fallOfWickets = emptyList(),
        currentOver = emptyList(), target = null, isComplete = true, vacantEndIsStrike = null,
    )

    private fun match(vararg innings: InningsState, winner: Team? = Team.A, phase: Phase = Phase.COMPLETED) =
        MatchState(innings.toList(), phase, MatchResult(winner, marginRuns = 1, marginWickets = null))

    private fun points(state: MatchState, id: Long, log: List<LogItem> = emptyList()) =
        PotmCalculator.calculate(state, log).single { it.playerId == id }

    @Test
    fun matchRateIsRunsPerLegalBallAcrossBothInnings() {
        val state = match(innings(1, Team.A, par = 60), innings(2, Team.B, par = 40))
        assertEquals(1.0, PotmCalculator.matchRunsPerBall(state), 1e-9)
    }

    @Test
    fun batter30Off20WithTwoFoursOneSix() {
        val state = match(innings(1, Team.A, par = 60, batting = listOf(bat(1, runs = 30, balls = 20, fours = 2, sixes = 1))))
        val p = points(state, 1)
        assertEquals(30.0, p.runs, 1e-9)
        assertEquals(4.0, p.boundaryBonus, 1e-9)  // 2 fours x 1 + 1 six x 2
        assertEquals(5.0, p.tempo, 1e-9)          // 0.5 x (30 - 20 x 1.0)
        assertEquals(39.0, p.total, 1e-9)
    }

    @Test
    fun tempoIgnoredUnderSixBalls() {
        val state = match(innings(1, Team.A, par = 60, batting = listOf(bat(1, runs = 10, balls = 4))))
        assertEquals(0.0, points(state, 1).tempo, 1e-9)
    }

    @Test
    fun bowlerTwelveBallsTenRunsTwoWickets() {
        val state = match(innings(1, Team.A, par = 60, bowling = listOf(bowl(11, balls = 12, runs = 10, wickets = 2))))
        val p = points(state, 11)
        assertEquals(40.0, p.wickets, 1e-9)
        assertEquals(2.0, p.economy, 1e-9)  // 12 x 1.0 - 10
    }

    @Test
    fun expensiveBowlerGetsNegativeEconomy() {
        val state = match(innings(1, Team.A, par = 60, bowling = listOf(bowl(11, balls = 12, runs = 20))))
        assertEquals(-8.0, points(state, 11).economy, 1e-9)
    }

    @Test
    fun fieldingCountsCatchRunOutStumping() {
        val log = listOf(
            Delivery(1, 1, strikerId = 1, nonStrikerId = 2, bowlerId = 11, wicketType = WicketType.CAUGHT, fielderId = 12),
            Delivery(1, 2, strikerId = 2, nonStrikerId = 3, bowlerId = 11, wicketType = WicketType.RUN_OUT, dismissedPlayerId = 2, fielderId = 12),
            Delivery(1, 3, strikerId = 3, nonStrikerId = null, bowlerId = 11, wicketType = WicketType.STUMPED, fielderId = 12),
            Delivery(1, 4, strikerId = 3, nonStrikerId = null, bowlerId = 11, wicketType = WicketType.BOWLED),
        )
        val state = match(innings(1, Team.A, par = 60))
        assertEquals(24.0, points(state, 12, log).fielding, 1e-9)
    }

    @Test
    fun tieBreakPrefersWinningTeam() {
        // A1 and B1 both score 20 off 20: 20 points each. Warriors (B) won, so B1 gets it.
        val state = match(
            innings(1, Team.A, par = 60, batting = listOf(bat(1, runs = 20, balls = 20))),
            innings(2, Team.B, par = 61, batting = listOf(bat(11, runs = 20, balls = 20))),
            winner = Team.B,
        )
        assertEquals(11L, PotmCalculator.playerOfTheMatch(state, emptyList(), players))
    }

    @Test
    fun tieBreakThenMostWicketsAndCatches() {
        // Tied match. A1 makes 20 off 20 (20 pts); A2 takes a wicket in 4 balls (20 pts, 1 dismissal).
        val state = match(
            innings(1, Team.A, par = 60, batting = listOf(bat(1, runs = 20, balls = 20))),
            innings(2, Team.B, par = 60, bowling = listOf(bowl(2, balls = 4, runs = 4, wickets = 1))),
            winner = null,
        )
        assertEquals(2L, PotmCalculator.playerOfTheMatch(state, emptyList(), players))
    }

    @Test
    fun noPotmWhenNotCompleted() {
        val state = match(
            innings(1, Team.A, par = 60, batting = listOf(bat(1, runs = 50, balls = 20))),
            phase = Phase.IN_PLAY,
        )
        assertNull(PotmCalculator.playerOfTheMatch(state, emptyList(), players))
    }
}
