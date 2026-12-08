package com.devking.cricmvp.ui.scorecard

import com.devking.cricmvp.R
import com.devking.cricmvp.domain.model.BatterLine
import com.devking.cricmvp.domain.model.EventType
import com.devking.cricmvp.domain.model.WicketType
import com.devking.cricmvp.ui.common.StringProvider

/**
 * The scorecard's "how out" column in scorebook shorthand: "c Ravi b Amit", "lbw b Amit",
 * "run out (Ravi)", "not out".
 *
 * MVVM role: a pure helper the ScorecardViewModel calls while building rows. It has no Android
 * types in it (strings come through StringProvider), so DismissalTextTest runs on the plain JVM.
 *
 * Cricket rules encoded here:
 * - Run out never names the bowler: the bowler doesn't get the wicket (WicketType.creditsBowler).
 * - When the catcher IS the bowler, scorers write "c & b Amit" instead of "c Amit b Amit".
 * - The fielder is optional while scoring (a gully scorer may not know who caught it), so each
 *   fielder form has a fallback without the name.
 *
 * KOTLIN NOTE - `name: (Long?) -> String` is a function parameter: the caller passes how to turn
 * a player id into a name (the ViewModel passes a lookup in its player map).
 * Java: a java.util.function.Function<Long, String>.
 */
fun BatterLine.dismissalText(strings: StringProvider, name: (Long?) -> String): String {
    // KOTLIN NOTE - `?: return ...` exits early when the left side is null. After this line the
    // compiler knows `ball` is not null (smart cast), so no `!!` is needed below.
    val ball = dismissal ?: return when (retired) {
        EventType.RETIRED_HURT -> strings.get(R.string.dismissal_retired_hurt)
        EventType.RETIRED_OUT -> strings.get(R.string.dismissal_retired_out)
        else -> strings.get(R.string.dismissal_not_out)
    }
    val bowler = name(ball.bowlerId)
    val fielder = ball.fielderId
    return when (ball.wicketType) {
        WicketType.BOWLED, null -> strings.get(R.string.dismissal_bowled, bowler)
        WicketType.LBW -> strings.get(R.string.dismissal_lbw, bowler)
        WicketType.HIT_WICKET -> strings.get(R.string.dismissal_hit_wicket, bowler)
        WicketType.CAUGHT -> when (fielder) {
            null -> strings.get(R.string.dismissal_caught_unknown, bowler)
            ball.bowlerId -> strings.get(R.string.dismissal_caught_and_bowled, bowler)
            else -> strings.get(R.string.dismissal_caught, name(fielder), bowler)
        }
        WicketType.RUN_OUT ->
            if (fielder == null) strings.get(R.string.dismissal_run_out_unknown)
            else strings.get(R.string.dismissal_run_out, name(fielder))
        WicketType.STUMPED ->
            if (fielder == null) strings.get(R.string.dismissal_stumped_unknown, bowler)
            else strings.get(R.string.dismissal_stumped, name(fielder), bowler)
    }
}
