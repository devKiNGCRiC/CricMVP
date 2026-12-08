package com.devking.cricmvp.ui.newmatch

import com.devking.cricmvp.data.FakeMatchStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** ViewModel behaviour that the validator alone doesn't cover. */
class NewMatchViewModelTest {

    @Test
    fun errorsClearAsTheUserFixesThem() {
        val viewModel = NewMatchViewModel(FakeMatchStore())

        viewModel.startMatch() // both names blank
        assertEquals(listOf(FormError.TEAM_A_BLANK, FormError.TEAM_B_BLANK), viewModel.errors.value)

        viewModel.setTeamAName("Tigers")
        assertEquals(listOf(FormError.TEAM_B_BLANK), viewModel.errors.value)

        viewModel.setTeamBName("Warriors")
        assertTrue(viewModel.errors.value.isEmpty())
    }

    @Test
    fun noErrorsShownBeforeTheFirstStartTap() {
        val viewModel = NewMatchViewModel(FakeMatchStore())

        viewModel.setTeamAName("Tigers") // typing shouldn't nag before the user tries to start

        assertTrue(viewModel.errors.value.isEmpty())
    }

    @Test
    fun changingPlayersResizesBothNameLists() {
        val viewModel = NewMatchViewModel(FakeMatchStore())

        viewModel.changePlayers(+2)

        assertEquals(8, viewModel.form.value.playersPerTeam)
        assertEquals(8, viewModel.form.value.teamANames.size)
        assertEquals(8, viewModel.form.value.teamBNames.size)
    }
}
