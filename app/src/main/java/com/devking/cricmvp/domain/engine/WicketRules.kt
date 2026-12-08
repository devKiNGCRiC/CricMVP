package com.devking.cricmvp.domain.engine

import com.devking.cricmvp.domain.model.MatchConfig
import com.devking.cricmvp.domain.model.WicketType

/**
 * Which dismissals are possible on a delivery. The wicket sheet shows only these,
 * so the scorer can't record something the Laws don't allow.
 *
 *  - No-ball: only run out (you can't be bowled, caught, LBW or stumped off a no-ball).
 *  - Wide: only stumped or run out.
 *  - "No LBW" house rule: LBW is never offered (most gully games have no umpire for it).
 */
object WicketRules {

    fun allowed(config: MatchConfig, isWide: Boolean, isNoBall: Boolean): List<WicketType> {
        /*
         * KOTLIN NOTE - `WicketType.entries` is the list of all enum values, in declaration order
         * (Java: WicketType.values()). `filter { }` keeps the items where the lambda is true.
         */
        return WicketType.entries.filter { type ->
            when {
                isNoBall -> type == WicketType.RUN_OUT
                isWide -> type == WicketType.RUN_OUT || type == WicketType.STUMPED
                config.noLbw -> type != WicketType.LBW
                else -> true
            }
        }
    }
}
