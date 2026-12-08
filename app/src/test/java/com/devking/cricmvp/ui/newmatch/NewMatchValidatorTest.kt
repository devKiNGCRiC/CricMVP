package com.devking.cricmvp.ui.newmatch

import com.devking.cricmvp.domain.model.Team
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Validation and clean-up of the New Match form (plain Kotlin, no Android needed). */
class NewMatchValidatorTest {

    private val valid = NewMatchForm(
        teamAName = "Tigers",
        teamBName = "Warriors",
        overs = 6,
        playersPerTeam = 3,
        teamANames = listOf("Rohit", "Virat", "Surya"),
        teamBNames = listOf("Bumrah", "Jadeja", "Kuldeep"),
    )

    @Test
    fun validFormHasNoErrors() {
        assertTrue(NewMatchValidator.validate(valid).isEmpty())
    }

    @Test
    fun blankTeamNameIsError() {
        assertEquals(listOf(FormError.TEAM_A_BLANK), NewMatchValidator.validate(valid.copy(teamAName = "   ")))
        assertEquals(listOf(FormError.TEAM_B_BLANK), NewMatchValidator.validate(valid.copy(teamBName = "")))
    }

    @Test
    fun sameTeamNamesIsError() {
        // Case and spaces don't make them different teams.
        val errors = NewMatchValidator.validate(valid.copy(teamBName = " tigers "))
        assertEquals(listOf(FormError.SAME_TEAM_NAMES), errors)
    }

    @Test
    fun oversOutOfRangeIsError() {
        assertEquals(listOf(FormError.OVERS_OUT_OF_RANGE), NewMatchValidator.validate(valid.copy(overs = 0)))
        assertEquals(listOf(FormError.OVERS_OUT_OF_RANGE), NewMatchValidator.validate(valid.copy(overs = 51)))
    }

    @Test
    fun playersOutOfRangeIsError() {
        assertEquals(listOf(FormError.PLAYERS_OUT_OF_RANGE), NewMatchValidator.validate(valid.copy(playersPerTeam = 1)))
        assertEquals(listOf(FormError.PLAYERS_OUT_OF_RANGE), NewMatchValidator.validate(valid.copy(playersPerTeam = 12)))
    }

    @Test
    fun blankPlayerNameBecomesPlayerN() {
        val names = NewMatchValidator.normalizeNames(listOf("Rohit", "", "  "), Team.A)
        assertEquals(listOf("Rohit", "Player 2", "Player 3"), names)
    }

    @Test
    fun namesAreTrimmed() {
        val names = NewMatchValidator.normalizeNames(listOf("  Rohit ", "Virat\n"), Team.B)
        assertEquals(listOf("Rohit", "Virat"), names)
    }

    @Test
    fun resizeNamesKeepsTypedNamesAndPadsWithBlanks() {
        assertEquals(listOf("Rohit", "", ""), NewMatchValidator.resizeNames(listOf("Rohit"), 3))
        assertEquals(listOf("Rohit"), NewMatchValidator.resizeNames(listOf("Rohit", "Virat"), 1))
    }
}
