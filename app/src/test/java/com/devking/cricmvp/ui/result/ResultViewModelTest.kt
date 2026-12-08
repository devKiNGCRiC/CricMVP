package com.devking.cricmvp.ui.result

import androidx.lifecycle.SavedStateHandle
import com.devking.cricmvp.R
import com.devking.cricmvp.data.FakeMatchStore
import com.devking.cricmvp.domain.engine.TestLogBuilder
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
class ResultViewModelTest {

    private val store = FakeMatchStore()
    private val strings = StringProvider { resId, args -> "$resId:${args.joinToString()}" }

    @Before
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    /*
     * 1-over match. Tigers: A1 blocks 6 dots off B1 (id 11). Warriors: B1 hits the winning single.
     * Par = 1 run / 7 legal balls. B1: 1 run + economy 6 x 1/7 = 1.857 points.
     */
    private fun seedFinished() {
        val book = TestLogBuilder(TestLogBuilder.threeASide(overs = 1))
            .openers().dots(6)
            .secondInnings().openers(striker = 11, nonStriker = 12, bowler = 1).ball(runsOffBat = 1)
        store.seed(book.config, log = book.log())
    }

    private fun viewModel() = ResultViewModel(SavedStateHandle(mapOf("matchId" to 1L)), store, strings)

    @Test
    fun showsPlayerOfTheMatchWithOnlyTheRowsThatScored() = runTest {
        seedFinished()
        store.complete(1, "Warriors won by 3 wickets", potmPlayerId = 11)
        val vm = viewModel()
        advanceUntilIdle()

        val potm = vm.uiState.value.potm!!
        assertEquals("B1", potm.name)
        assertEquals("1.9", potm.total)
        assertEquals(
            listOf(PointsRow(R.string.points_runs, "+1"), PointsRow(R.string.points_economy, "+0.9")),
            potm.rows,
        )
        assertEquals("Warriors won by 3 wickets", vm.uiState.value.result)
        // Runners-up need positive points: A2 and B2 (0 off 0) have 0, A1 (0 off 6) has -0.4.
        assertEquals(emptyList<Performer>(), vm.uiState.value.others)
    }

    @Test
    fun abandonedMatchHasNoPlayerOfTheMatch() = runTest {
        seedFinished()
        store.abandon(1)
        val vm = viewModel()
        advanceUntilIdle()

        assertNull(vm.uiState.value.potm)
    }

    @Test
    fun pointsAreShortAndSigned() {
        assertEquals("39", formatPoints(39.0))
        assertEquals("4.5", formatPoints(4.5))
        assertEquals("+5", formatPoints(5.0, signed = true))
        assertEquals("−8", formatPoints(-8.0, signed = true)) // a real minus sign, not a hyphen
        assertEquals("0", formatPoints(-0.01))
    }
}
