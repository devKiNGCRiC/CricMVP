package com.devking.cricmvp.ui.scoring

import androidx.lifecycle.SavedStateHandle
import com.devking.cricmvp.data.FakeMatchStore
import com.devking.cricmvp.domain.engine.TestLogBuilder
import com.devking.cricmvp.domain.engine.UndoPlanner
import com.devking.cricmvp.domain.model.Delivery
import com.devking.cricmvp.domain.model.EventType
import com.devking.cricmvp.domain.model.MatchStatus
import com.devking.cricmvp.domain.model.ScoringMode
import com.devking.cricmvp.domain.model.ShotZone
import com.devking.cricmvp.domain.model.WicketDetail
import com.devking.cricmvp.domain.model.WicketType
import com.devking.cricmvp.ui.common.StringProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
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
        // B1 (id 11) bowled a maiden over at a par of 1 run in 7 balls, then hit the winning run.
        assertEquals(11L, store.completeCalls.single().second)
        assertEquals(MatchStatus.COMPLETED, store.current!!.status)
    }

    @Test
    fun finishingTheMatchOpensTheResultOnce() = runTest {
        val book = TestLogBuilder(TestLogBuilder.threeASide(overs = 1))
            .openers().dots(6)
            .secondInnings().openers(striker = 11, nonStriker = 12, bowler = 1)
        store.seed(book.config, log = book.log())
        val vm = viewModel()
        val opened = mutableListOf<Unit>()
        // backgroundScope: a coroutine the test cancels for us when it ends.
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.showResult.collect { opened += it } }
        advanceUntilIdle()

        vm.recordRuns(1, boundary = false)
        advanceUntilIdle()

        assertEquals(1, opened.size)
    }

    @Test
    fun openingAnAlreadyFinishedMatchDoesNotJumpToTheResult() = runTest {
        val book = TestLogBuilder(TestLogBuilder.threeASide(overs = 1))
            .openers().dots(6)
            .secondInnings().openers(striker = 11, nonStriker = 12, bowler = 1).ball(runsOffBat = 1)
        store.seed(book.config, log = book.log())
        store.complete(1, "done", potmPlayerId = 11) // already COMPLETED in the database
        val vm = viewModel()
        val opened = mutableListOf<Unit>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.showResult.collect { opened += it } }
        advanceUntilIdle()

        assertEquals(0, opened.size)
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

    // ---------------------------------------------------------------- Pro mode: shot zones

    private val pro = TestLogBuilder.threeASide(mode = ScoringMode.PRO)

    private fun lastBall() = store.current!!.log.last() as Delivery

    @Test
    fun proRunsOffTheBatAskForTheZone() = runTest {
        store.seed(pro, log = TestLogBuilder(pro).openers().log())
        val vm = viewModel()
        advanceUntilIdle()

        vm.recordRuns(4, boundary = true)
        advanceUntilIdle()

        assertEquals(lastBall().id, vm.uiState.value.zoneFor)
    }

    @Test
    fun noZoneIsAskedInBasicModeOrForADotOrAWide() = runTest {
        val basic = TestLogBuilder().openers()
        store.seed(basic.config, log = basic.log())
        val basicVm = viewModel()
        advanceUntilIdle()
        basicVm.recordRuns(4, boundary = true)
        advanceUntilIdle()
        assertNull(basicVm.uiState.value.zoneFor)

        store.seed(pro, log = TestLogBuilder(pro).openers().log())
        val vm = viewModel()
        advanceUntilIdle()
        vm.recordRuns(0, boundary = false)
        advanceUntilIdle()
        assertNull(vm.uiState.value.zoneFor)
        vm.recordExtra(wide = true, noBall = false, byes = 1, legByes = 0, runsOffBat = 0)
        advanceUntilIdle()
        assertNull(vm.uiState.value.zoneFor)
    }

    @Test
    fun aCatchAsksForTheZone() = runTest {
        store.seed(pro, log = TestLogBuilder(pro).openers().log())
        val vm = viewModel()
        advanceUntilIdle()

        vm.recordWicket(WicketType.CAUGHT, dismissedId = null, fielderId = 12, runsCompleted = 0, wide = false, noBall = false)
        advanceUntilIdle()

        assertEquals(lastBall().id, vm.uiState.value.zoneFor)
    }

    @Test
    fun pickingAZoneSavesItOnThatBall() = runTest {
        store.seed(pro, log = TestLogBuilder(pro).openers().log())
        val vm = viewModel()
        advanceUntilIdle()
        vm.recordRuns(2, boundary = false)
        advanceUntilIdle()

        vm.setZone(ShotZone.MID_WICKET)
        advanceUntilIdle()

        assertEquals(ShotZone.MID_WICKET, lastBall().shotZone)
        assertNull(vm.uiState.value.zoneFor)
    }

    @Test
    fun skippingClearsThePromptAndSurvivesTheAppBeingKilled() = runTest {
        store.seed(pro, log = TestLogBuilder(pro).openers().log())
        val handle = SavedStateHandle(mapOf("matchId" to 1L))
        val vm = ScoringViewModel(handle, store, strings)
        advanceUntilIdle()
        vm.recordRuns(1, boundary = false)
        advanceUntilIdle()

        vm.skipZone()
        advanceUntilIdle()
        assertNull(vm.uiState.value.zoneFor)
        assertNull(lastBall().shotZone)

        // A new ViewModel with the same saved state (the system restored the screen): still skipped.
        val restored = ScoringViewModel(handle, store, strings)
        advanceUntilIdle()
        assertNull(restored.uiState.value.zoneFor)
    }

    @Test
    fun theWinningShotIsAskedForBeforeTheResultOpens() = runTest {
        val book = TestLogBuilder(TestLogBuilder.threeASide(overs = 1, mode = ScoringMode.PRO))
            .openers().dots(6)
            .secondInnings().openers(striker = 11, nonStriker = 12, bowler = 1)
        store.seed(book.config, log = book.log())
        val vm = viewModel()
        val opened = mutableListOf<Unit>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.showResult.collect { opened += it } }
        advanceUntilIdle()

        vm.recordRuns(4, boundary = true)
        advanceUntilIdle()
        assertEquals(1, store.completeCalls.size) // the result is saved at once...
        assertEquals(0, opened.size)              // ...but the screen waits for the zone
        assertEquals(lastBall().id, vm.uiState.value.zoneFor)

        vm.setZone(ShotZone.COVER)
        advanceUntilIdle()
        assertEquals(1, opened.size)
        assertEquals(ShotZone.COVER, lastBall().shotZone)
    }

    @Test
    fun bowledKeepsWhichStumpWasHit() = runTest {
        store.seed(pro, log = TestLogBuilder(pro).openers().log())
        val vm = viewModel()
        advanceUntilIdle()

        vm.recordWicket(WicketType.BOWLED, null, null, 0, wide = false, noBall = false, detail = WicketDetail.OFF_STUMP)
        advanceUntilIdle()

        assertEquals(WicketDetail.OFF_STUMP, lastBall().wicketDetail)
        assertNull(vm.uiState.value.zoneFor) // bowled: nothing to place on the field
    }

    @Test
    fun anAnsweredZoneIsNotAskedAgainWhileTheSaveIsOnItsWay() = runTest {
        store.seed(pro, log = TestLogBuilder(pro).openers().log())
        val vm = viewModel()
        advanceUntilIdle()
        vm.recordRuns(4, boundary = true)
        advanceUntilIdle()

        store.holdZoneWrites = true // the zone isn't in the database yet...
        vm.setZone(ShotZone.COVER)
        assertNull(vm.uiState.value.zoneFor) // ...but the question closes at once

        store.seed(pro, log = store.current!!.log) // and Room emitting the old log doesn't reopen it
        advanceUntilIdle()
        assertNull(vm.uiState.value.zoneFor)
    }

    @Test
    fun undoingAShotDoesNotAskAgainAboutTheBallBefore() = runTest {
        store.seed(pro, log = TestLogBuilder(pro).openers().log())
        val vm = viewModel()
        advanceUntilIdle()
        vm.recordRuns(1, boundary = false)
        advanceUntilIdle()
        vm.skipZone()                       // the single: skipped
        vm.recordRuns(4, boundary = true)
        advanceUntilIdle()
        vm.setZone(ShotZone.COVER)          // the four: placed
        advanceUntilIdle()

        vm.undo()                           // take the four back
        advanceUntilIdle()

        assertNull(vm.uiState.value.zoneFor) // the single was answered already: no question
    }
}
