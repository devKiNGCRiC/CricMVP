package com.devking.cricmvp.ui.home

import com.devking.cricmvp.data.FakeMatchStore
import com.devking.cricmvp.data.db.entities.MatchEntity
import com.devking.cricmvp.domain.model.MatchStatus
import com.devking.cricmvp.domain.model.ScoringMode
import com.devking.cricmvp.domain.model.Team
import com.devking.cricmvp.ui.common.StringProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

    private val store = FakeMatchStore()
    private val strings = StringProvider { resId, _ -> "res:$resId" }

    @Before
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun match(id: Long, status: MatchStatus, result: String? = null) = MatchEntity(
        id = id, createdAt = id * 1000, teamAName = "Tigers", teamBName = "Warriors", battingFirst = Team.A,
        oversPerInnings = 6, playersPerTeam = 6, scoringMode = ScoringMode.BASIC, lastManStands = false,
        noLbw = true, oneTipOneHand = false, status = status, resultText = result,
        teamAScoreText = "45/3 (6.0)", teamBScoreText = null,
    )

    @Test
    fun resumeBannerShowsTheMatchInProgress() = runTest {
        store.history.value = listOf(match(3, MatchStatus.IN_PROGRESS), match(2, MatchStatus.COMPLETED, "Tigers won by 4 runs"))
        val vm = HomeViewModel(store, strings)
        advanceUntilIdle()

        assertEquals(3L, vm.uiState.value.resume?.id)
        // The banner already shows the live match, so the history list holds only finished ones.
        assertEquals(listOf(2L), vm.uiState.value.rows.map { it.id })
    }

    @Test
    fun noResumeBannerWhenEveryMatchIsFinished() = runTest {
        store.history.value = listOf(match(2, MatchStatus.COMPLETED, "Tigers won by 4 runs"), match(1, MatchStatus.ABANDONED))
        val vm = HomeViewModel(store, strings)
        advanceUntilIdle()

        assertNull(vm.uiState.value.resume)
    }

    @Test
    fun rowsCarryScoresAndAResultLine() = runTest {
        store.history.value = listOf(match(2, MatchStatus.COMPLETED, "Tigers won by 4 runs"), match(1, MatchStatus.ABANDONED))
        val vm = HomeViewModel(store, strings)
        advanceUntilIdle()

        val (completed, abandoned) = vm.uiState.value.rows
        assertEquals("45/3 (6.0)", completed.scoreA)
        assertEquals("Tigers won by 4 runs", completed.result)
        assertEquals("res:${com.devking.cricmvp.R.string.result_abandoned}", abandoned.result)
    }

    @Test
    fun deleteRemovesTheMatchFromTheStore() = runTest {
        store.history.value = listOf(match(2, MatchStatus.COMPLETED, "Tigers won by 4 runs"))
        val vm = HomeViewModel(store, strings)
        advanceUntilIdle()

        vm.delete(2)
        advanceUntilIdle()

        assertEquals(listOf(2L), store.deletedIds)
    }
}
