package com.devking.cricmvp.ui.common

import com.devking.cricmvp.R
import com.devking.cricmvp.domain.engine.TestLogBuilder
import com.devking.cricmvp.domain.model.MatchResult
import com.devking.cricmvp.domain.model.MatchStatus
import com.devking.cricmvp.domain.model.Team
import org.junit.Assert.assertEquals
import org.junit.Test

/** The result sentence, with a fake StringProvider standing in for Android's getString. */
class ResultTextTest {

    private val english = mapOf(
        R.string.result_won_by_runs to "%1\$s won by %2\$d runs",
        R.string.result_won_by_one_run to "%1\$s won by 1 run",
        R.string.result_won_by_wickets to "%1\$s won by %2\$d wickets",
        R.string.result_won_by_one_wicket to "%1\$s won by 1 wicket",
        R.string.result_tied to "Match tied",
        R.string.result_abandoned to "Abandoned",
        R.string.result_in_progress to "In progress",
    )
    private val strings = StringProvider { resId, args -> english.getValue(resId).format(*args) }
    private val config = TestLogBuilder.threeASide() // Tigers (A) v Warriors (B)

    @Test
    fun winByRuns() = assertEquals(
        "Tigers won by 12 runs",
        MatchResult(Team.A, marginRuns = 12, marginWickets = null).toText(strings, config, MatchStatus.COMPLETED),
    )

    @Test
    fun winByOneRunIsSingular() = assertEquals(
        "Tigers won by 1 run",
        MatchResult(Team.A, marginRuns = 1, marginWickets = null).toText(strings, config, MatchStatus.COMPLETED),
    )

    @Test
    fun winByWickets() = assertEquals(
        "Warriors won by 2 wickets",
        MatchResult(Team.B, marginRuns = null, marginWickets = 2).toText(strings, config, MatchStatus.COMPLETED),
    )

    @Test
    fun winByOneWicketIsSingular() = assertEquals(
        "Warriors won by 1 wicket",
        MatchResult(Team.B, marginRuns = null, marginWickets = 1).toText(strings, config, MatchStatus.COMPLETED),
    )

    @Test
    fun tie() = assertEquals(
        "Match tied",
        MatchResult(null, null, null).toText(strings, config, MatchStatus.COMPLETED),
    )

    @Test
    fun abandonedWinsOverAnyResult() = assertEquals(
        "Abandoned",
        (null as MatchResult?).toText(strings, config, MatchStatus.ABANDONED),
    )

    @Test
    fun noResultYetIsInProgress() = assertEquals(
        "In progress",
        (null as MatchResult?).toText(strings, config, MatchStatus.IN_PROGRESS),
    )
}
