package com.devking.cricmvp.ui.common

import androidx.annotation.StringRes
import com.devking.cricmvp.R
import com.devking.cricmvp.domain.model.MatchConfig
import com.devking.cricmvp.domain.model.MatchResult
import com.devking.cricmvp.domain.model.MatchStatus

/**
 * A tiny "give me a translated string" interface.
 *
 * Why not pass a Context? ViewModels must not hold a Context (it leaks the screen), and plain JVM
 * tests have no Context at all. With this interface the app passes `context::getString`, and a
 * test passes a lambda that formats English text itself.
 *
 * KOTLIN NOTE - `fun interface` = an interface with ONE abstract method, so a lambda can be used
 * where it's expected: `StringProvider { id, args -> ... }`.
 * Java: a @FunctionalInterface, which also accepts a lambda.
 * `vararg args: Any` = any number of arguments (Java: Object... args).
 */
fun interface StringProvider {
    fun get(@StringRes resId: Int, vararg args: Any): String
}

/**
 * The one-line result, e.g. "Tigers won by 12 runs".
 *
 * KOTLIN NOTE - an extension function on a NULLABLE type: `MatchResult?.toText(...)` can be called
 * on null (`null.toText(...)` is fine), and inside it `this` may be null.
 * Java: a static helper, ResultText.toText(result, strings, config, status).
 */
fun MatchResult?.toText(strings: StringProvider, config: MatchConfig, status: MatchStatus): String {
    if (status == MatchStatus.ABANDONED) return strings.get(R.string.result_abandoned)
    val result = this ?: return strings.get(R.string.result_in_progress)
    val winner = result.winner ?: return strings.get(R.string.result_tied)
    val team = config.teamName(winner)
    return when {
        result.marginRuns == 1 -> strings.get(R.string.result_won_by_one_run, team)
        result.marginRuns != null -> strings.get(R.string.result_won_by_runs, team, result.marginRuns)
        result.marginWickets == 1 -> strings.get(R.string.result_won_by_one_wicket, team)
        else -> strings.get(R.string.result_won_by_wickets, team, result.marginWickets ?: 0)
    }
}
