package com.devking.cricmvp.ui.scoring

import androidx.lifecycle.SavedStateHandle
import com.devking.cricmvp.data.FakeMatchStore
import com.devking.cricmvp.domain.engine.TestLogBuilder
import com.devking.cricmvp.domain.engine.UndoPlanner
import com.devking.cricmvp.domain.model.Delivery
import com.devking.cricmvp.domain.model.EventType
import com.devking.cricmvp.domain.model.MatchStatus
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/*
 * ViewModels use viewModelScope, which runs on Dispatchers.Main. A plain JVM test has no Android
 * main thread, so we swap Main for a TEST dispatcher. StandardTestDispatcher queues coroutines
 * instead of running them at once; advanceUntilIdle() runs everything queued. That lets us tap
 * twice "at the same moment", before the first save has finished.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ScoringViewModelTest {

    private val store = FakeMatchStore()
    private val strings = StringProvider { resId, args -> "$resId:${args.joinToString()}" }

    @Before
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(matchId: Long = 1) =
        ScoringViewModel(SavedStateHandle(mapOf("matchId" to matchId)), store, strings)

    @Test
    fun rapidDoubleTapRecordsOneBall() = runTest {
        val book = TestLogBuilder().openers()
        store.seed(book.config, log = book.log())
        val vm = viewModel()
        advanceUntilIdle()

        vm.recordRuns(1, boundary = false)
        vm.recordRuns(1, boundary = false) // second tap arrives while the first is still saving
        advanceUntilIdle()

        assertEquals(1, store.addCalls)
        assertEquals(1, store.current!!.log.count { it is Delivery })
    }

    @Test
    fun ignoresRunsWhenPhaseIsNotInPlay() = runTest {
        store.seed(TestLogBuilder.threeASide()) // no openers yet -> NEEDS_OPENERS
        val vm = viewModel()
        advanceUntilIdle()

        vm.recordRuns(4, boundary = true)
        advanceUntilIdle()

        assertEquals(0, store.addCalls)
    }

    @Test
    fun matchIdComesFromSavedStateHandle() = runTest {
        store.seed(TestLogBuilder.threeASide(), matchId = 7)
        val vm = viewModel(matchId = 7)
        advanceUntilIdle()

        assertEquals(7L, vm.matchId)
        assertNotNull(vm.uiState.value.config)
    }

    @Test
    fun completingMatchCallsCompleteOnce() = runTest {
        // 1-over match: Tigers make 0, so Warriors need 1. Their first run wins it.
        val book = TestLogBuilder(TestLogBuilder.threeASide(overs = 1))
            .openers().dots(6)
            .secondInnings().openers(striker = 11, nonStriker = 12, bowler = 1)
        store.seed(book.config, log = book.log())
        val vm = viewModel()
        advanceUntilIdle()

        vm.recordRuns(1, boundary = false)
        advanceUntilIdle()

        assertEquals(1, store.completeCalls.size)
        assertNull(store.completeCalls.single().second) // Player of the Match arrives in Task 9
        assertEquals(MatchStatus.COMPLETED, store.current!!.status)
    }

    @Test
    fun undoCallsStoreWithPlannerItems() = runTest {
        // A wicket and the batter who came in after it: one Undo removes both.
        val book = TestLogBuilder().openers()
            .ball(wicketType = WicketType.BOWLED)
            .event(EventType.NEW_BATTER, 3, onStrike = true)
        store.seed(book.config, log = book.log())
        val vm = viewModel()
        advanceUntilIdle()

        vm.undo()
        advanceUntilIdle()

        assertEquals(listOf(UndoPlanner.itemsToUndo(book.log())), store.undoCalls)
        assertEquals(2, store.undoCalls.single().size)
    }
}
