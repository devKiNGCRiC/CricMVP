package com.devking.cricmvp.ui.scorecard

import androidx.lifecycle.SavedStateHandle
import com.devking.cricmvp.R
import com.devking.cricmvp.data.FakeMatchStore
import com.devking.cricmvp.domain.engine.TestLogBuilder
import com.devking.cricmvp.domain.model.ScoringMode
import com.devking.cricmvp.domain.model.ShotZone
import com.devking.cricmvp.domain.model.WicketType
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ScorecardViewModelTest {

    private val store = FakeMatchStore()
    private val strings = StringProvider { resId, args -> "$resId:${args.joinToString()}" }

    @Before
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    /*
     * FakeMatchStore names players A1..A3 (ids 1..3) and B1..B3 (ids 11..13).
     * Innings 1: A1 hits a four, then is caught by B2 off B1. A3 comes in and takes a single.
     */
    private fun seedFirstInnings() {
        val book = TestLogBuilder().openers()
            .ball(runsOffBat = 4, isBoundary = true)
            .ball(wicketType = WicketType.CAUGHT, dismissedPlayerId = 1, fielderId = 12)
            .event(com.devking.cricmvp.domain.model.EventType.NEW_BATTER, 3, onStrike = true)
            .ball(runsOffBat = 1)
            .ball(isWide = true)
        store.seed(book.config, log = book.log())
    }

    private fun viewModel(tab: Int? = null) = ScorecardViewModel(
        SavedStateHandle(buildMap { put("matchId", 1L); if (tab != null) put("tab", tab) }),
        store, strings,
    )

    @Test
    fun battingRowsShowHowEachBatterGotOut() = runTest {
        seedFirstInnings()
        val vm = viewModel()
        advanceUntilIdle()

        val card = vm.uiState.value.innings.single()
        val (rohit, virat, surya) = card.batting
        assertEquals("${R.string.dismissal_caught}:B2, B1", rohit.howOut)
        assertEquals(4, rohit.runs)
        assertEquals("200.0", rohit.strikeRate)
        assertEquals("${R.string.dismissal_not_out}:", virat.howOut)
        assertEquals("A3", surya.name)
    }

    @Test
    fun totalsExtrasAndFallOfWickets() = runTest {
        seedFirstInnings()
        val vm = viewModel()
        advanceUntilIdle()

        val card = vm.uiState.value.innings.single()
        assertEquals("${R.string.scorecard_total}:6, 1, 0.3", card.total)
        assertEquals("${R.string.scorecard_extras_detail}:1, 1, 0, 0, 0", card.extras)
        assertEquals(listOf("${R.string.scorecard_fow_item}:1, 4, A1, 0.2"), card.fallOfWickets)
    }

    @Test
    fun bowlingRowShowsOversAndEconomy() = runTest {
        seedFirstInnings()
        val vm = viewModel()
        advanceUntilIdle()

        val bowler = vm.uiState.value.innings.single().bowling.single()
        assertEquals("B1", bowler.name)
        assertEquals("0.3", bowler.overs)
        assertEquals(6, bowler.runs)
        assertEquals(1, bowler.wickets)
        assertEquals("12.00", bowler.economy)
    }

    @Test
    fun selectedTabSurvivesInSavedState() = runTest {
        seedFirstInnings()
        val handle = SavedStateHandle(mapOf("matchId" to 1L))
        val vm = ScorecardViewModel(handle, store, strings)
        advanceUntilIdle()

        vm.selectTab(1)

        assertEquals(1, handle.get<Int>("tab"))
        assertEquals(1, ScorecardViewModel(handle, store, strings).selectedTab)
    }

    @Test
    fun proMatchGivesEachBatterTheirShots() = runTest {
        val pro = TestLogBuilder.threeASide(mode = ScoringMode.PRO)
        val book = TestLogBuilder(pro).openers()
            .ball(runsOffBat = 4, isBoundary = true, shotZone = ShotZone.COVER)
            .ball(runsOffBat = 2) // zone skipped
            .ball(wicketType = WicketType.CAUGHT, dismissedPlayerId = 1, fielderId = 12, shotZone = ShotZone.MID_ON)
        store.seed(pro, log = book.log())
        val vm = viewModel()
        advanceUntilIdle()

        val state = vm.uiState.value
        val rohit = state.innings.single().batting.first()
        assertTrue(state.isPro)
        assertEquals(listOf(ShotZone.COVER to 4, ShotZone.MID_ON to 0), rohit.shots)
        assertTrue(state.innings.single().batting[1].shots.isEmpty()) // A2 never faced
    }

    @Test
    fun basicMatchHasNoWagonWheels() = runTest {
        seedFirstInnings()
        val vm = viewModel()
        advanceUntilIdle()

        assertEquals(false, vm.uiState.value.isPro)
    }
}
