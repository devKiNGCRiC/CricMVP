package com.devking.cricmvp.ui.cards

import com.devking.cricmvp.domain.model.BatterLine
import com.devking.cricmvp.domain.model.BowlerLine
import com.devking.cricmvp.domain.model.Delivery
import com.devking.cricmvp.domain.model.Extras
import com.devking.cricmvp.domain.model.InningsState
import com.devking.cricmvp.domain.model.MatchConfig
import com.devking.cricmvp.domain.model.MatchResult
import com.devking.cricmvp.domain.model.MatchState
import com.devking.cricmvp.domain.model.Phase
import com.devking.cricmvp.domain.model.Player
import com.devking.cricmvp.domain.model.ScoringMode
import com.devking.cricmvp.domain.model.Team
import com.devking.cricmvp.domain.model.WicketType
import com.devking.cricmvp.domain.potm.PotmCalculator
import com.devking.cricmvp.ui.common.StringProvider
import com.devking.cricmvp.domain.model.ShotZone
import com.devking.cricmvp.domain.potm.PlayerPoints
import com.devking.cricmvp.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerCardDataTest {

    private val strings = StringProvider { resId, args -> "$resId:${args.joinToString()}" }
    private val config = MatchConfig("Tigers", "Warriors", Team.A, 5, 3, ScoringMode.BASIC, false, false, false)
    private val players = listOf(1L, 2L, 3L).map { Player(it, Team.A, "A$it") } +
        listOf(11L, 12L, 13L).map { Player(it, Team.B, "B$it") }

    private val out = Delivery(1, 1, strikerId = 1, nonStrikerId = 2, bowlerId = 11, wicketType = WicketType.BOWLED)

    private fun bat(id: Long, runs: Int, balls: Int, isOut: Boolean = true) =
        BatterLine(id, runs, balls, fours = 0, sixes = 0, dismissal = if (isOut) out.copy(strikerId = id) else null, retired = null)

    private fun bowl(id: Long, balls: Int, runs: Int, wickets: Int) =
        BowlerLine(id, balls, runs, wickets, maidens = 0, wides = 0, noBalls = 0)

    private fun innings(number: Int, team: Team, batting: List<BatterLine>, bowling: List<BowlerLine>) = InningsState(
        number = number, battingTeam = team, runs = 60, wickets = 0, legalBalls = 30,
        extras = Extras(0, 0, 0, 0), strikerId = null, nonStrikerId = null, bowlerId = null,
        lastOverBowlerId = null, batting = batting, bowling = bowling, fallOfWickets = emptyList(),
        currentOver = emptyList(), target = null, isComplete = true, vacantEndIsStrike = null,
    )

    /*
     * Tigers bat first: A1 54 (31) out, A2 6* (2). Warriors' B1 takes 3/18 in 4 overs.
     * Warriors bat: B1 10 (8) out, B2 40* (25). Tigers' A3 bowls 1/30 in 4 overs.
     */
    private val state = MatchState(
        innings = listOf(
            innings(1, Team.A, listOf(bat(1, 54, 31), bat(2, 6, 2, isOut = false)), listOf(bowl(11, 24, 18, 3))),
            innings(2, Team.B, listOf(bat(11, 10, 8), bat(12, 40, 25, isOut = false)), listOf(bowl(3, 24, 30, 1))),
        ),
        phase = Phase.COMPLETED,
        result = MatchResult(Team.A, marginRuns = 10, marginWickets = null),
    )

    private fun cards(potmId: Long?) =
        buildCards(state, players, PotmCalculator.calculate(state, emptyList()), potmId, config, "Tigers won by 10 runs", strings)

    private fun card(id: Long) = cards(potmId = 1).single { it.playerId == id }

    @Test
    fun potmCardFirst() {
        val cards = cards(potmId = 2) // A2 scored little, but is the chosen Player of the Match
        assertEquals(2L, cards.first().playerId)
        assertTrue(cards.first().isPotm)
        assertEquals(1, cards.count { it.isPotm })
    }

    @Test
    fun restAreOrderedByPoints() {
        val ids = cards(potmId = 2).drop(1).map { it.playerId }
        val byPoints = PotmCalculator.calculate(state, emptyList()).map { it.playerId }.filter { it != 2L && it in ids }
        assertEquals(byPoints, ids)
    }

    @Test
    fun onlyPlayersWhoBattedOrBowledGetCards() {
        // A3 bowled, B3 did nothing: everyone but B3 (id 13) gets a card.
        assertEquals(setOf(1L, 2L, 3L, 11L, 12L), cards(potmId = 1).map { it.playerId }.toSet())
    }

    @Test
    fun batterHeadlineFormat() {
        assertEquals("54 (31)", card(1).headline)
        assertEquals("40* (25)", card(12).headline) // not out gets the scorebook asterisk
    }

    @Test
    fun bowlerHeadlineFormat() {
        // B1: 3 wickets (60 pts of bowling) beat 10 off 8 with the bat.
        assertEquals("3/18", card(11).headline)
    }

    @Test
    fun allRounderLeadsWithTheBiggerContribution() {
        // A3 only bowled 1/30 and is a bowler card; B2 only batted.
        assertEquals("1/30", card(3).headline)
        assertEquals("40* (25)", card(12).headline)
    }

    @Test
    fun everyCardCarriesTheMatchAndResult() {
        val c = card(1)
        assertEquals("Tigers won by 10 runs", c.result)
        assertEquals("Tigers", c.teamName)
        assertEquals(Team.A, c.team)
    }

    @Test
    fun proCardsCarryTheBattersShotsOthersHaveNone() {
        val shots = mapOf(1L to listOf(ShotZone.COVER to 4, ShotZone.SQUARE_LEG to 1))
        val cards = buildCards(
            state, players, PotmCalculator.calculate(state, emptyList()), 1, config, "Tigers won by 10 runs", strings,
            shots = shots,
        )

        assertEquals(listOf(ShotZone.COVER to 4, ShotZone.SQUARE_LEG to 1), cards.single { it.playerId == 1L }.shots)
        assertTrue(cards.filter { it.playerId != 1L }.all { it.shots.isEmpty() })
    }

    @Test
    fun potmCardShowsOnlyTheThreeBiggestPartsSoItFits() {
        // Five non-zero parts: a second row would push the result off the card.
        val busy = PlayerPoints(
            playerId = 1, team = Team.A, runs = 30.0, boundaryBonus = 6.0, tempo = 2.0,
            wickets = 20.0, economy = -9.0, fielding = 0.0, dismissals = 1,
        )
        val others = PotmCalculator.calculate(state, emptyList()).filter { it.playerId != 1L }
        val potm = buildCards(state, players, listOf(busy) + others, 1, config, "Tigers won by 10 runs", strings)
            .single { it.playerId == 1L }

        // The three largest (by size, so a big minus counts), still in the usual order.
        assertEquals(
            listOf("${R.string.points_runs}:", "${R.string.points_wickets}:", "${R.string.points_economy}:"),
            potm.breakdown.map { it.label },
        )
    }
}
