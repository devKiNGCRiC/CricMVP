package com.devking.cricmvp.ui.common

import com.devking.cricmvp.domain.model.Delivery
import com.devking.cricmvp.domain.model.LogItem
import com.devking.cricmvp.domain.model.ShotZone

/** One shot on a wagon wheel: where it went and the runs it made off the bat. */
typealias Shot = Pair<ShotZone, Int>

/**
 * Every Pro-mode shot in the log, grouped by the batter who played it, in the order played.
 * Only balls with a zone count (the scorer can skip the picker). A catch keeps its zone with 0 runs.
 *
 * KOTLIN NOTE - `typealias Shot = Pair<ShotZone, Int>` gives a long type a short name. It is not
 * a new class: a Shot IS a Pair. Java has no equivalent; you would write the full type each time.
 */
fun List<LogItem>.shotsByBatter(): Map<Long, List<Shot>> =
    filterIsInstance<Delivery>()
        .filter { it.shotZone != null }
        .groupBy(keySelector = { it.strikerId }, valueTransform = { checkNotNull(it.shotZone) to it.runsOffBat })
