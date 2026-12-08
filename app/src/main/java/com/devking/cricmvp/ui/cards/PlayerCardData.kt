package com.devking.cricmvp.ui.cards

import com.devking.cricmvp.R
import com.devking.cricmvp.domain.engine.formatOvers
import com.devking.cricmvp.domain.engine.runRate
import com.devking.cricmvp.domain.model.MatchConfig
import com.devking.cricmvp.domain.model.MatchState
import com.devking.cricmvp.domain.model.Player
import com.devking.cricmvp.domain.model.Team
import com.devking.cricmvp.domain.potm.PlayerPoints
import com.devking.cricmvp.domain.potm.PotmCalculator
import com.devking.cricmvp.ui.common.Shot
import com.devking.cricmvp.ui.common.StringProvider
import com.devking.cricmvp.ui.result.breakdownRows
import com.devking.cricmvp.ui.result.formatPoints
import java.util.Locale

/** One figure in a card's stats strip, e.g. ("Strike rate", "174.2"). */
data class CardStat(val label: String, val value: String)

/**
 * Everything one shareable card shows, already as text.
 *
 * MVVM role: MODEL for the cards screen. CardRenderer draws it; nothing in here knows about Views,
 * so `buildCards` is tested on the plain JVM.
 */
data class PlayerCardData(
    val playerId: Long,
    val name: String,
    val team: Team,
    val teamName: String,
    val isPotm: Boolean,
    val headline: String,          // "54 (31)", "40* (25)" or "3/18"
    val caption: String,           // "runs (balls)" / "wickets for runs in 4.0 overs"
    val stats: List<CardStat>,     // up to 4 figures under the headline
    val breakdown: List<CardStat>, // Player of the Match only: where the points came from
    val points: String,            // "39"
    val matchLine: String,         // "Tigers v Warriors"
    val result: String,            // "Tigers won by 10 runs"
    val shots: List<Shot> = emptyList(), // Pro mode: a mini wagon wheel; empty = no wheel
)

/**
 * One card for every player who batted or bowled: the Player of the Match first, then everyone
 * else in points order (PotmCalculator already sorted [points] best first).
 *
 * HEADLINE RULE: a player's card leads with their bowling ("3/18") when their bowling points
 * (wickets + economy) are at least their batting points (runs + boundary bonus + tempo);
 * otherwise with their batting ("54 (31)", with * when not out). Someone who only did one of the
 * two always leads with that one. Using the same points as the Player of the Match keeps the card
 * honest about what actually mattered in the game.
 */
fun buildCards(
    state: MatchState,
    players: List<Player>,
    points: List<PlayerPoints>,
    potmId: Long?,
    config: MatchConfig,
    resultText: String,
    strings: StringProvider,
    shots: Map<Long, List<Shot>> = emptyMap(), // Pro mode only: log.shotsByBatter()
): List<PlayerCardData> {
    // KOTLIN NOTE - `associateBy { key }` builds a Map<key, item>; `groupBy { key }` builds a
    // Map<key, List<item>>. Java: Collectors.toMap(...) / Collectors.groupingBy(...) on a stream.
    val byId = players.associateBy { it.id }
    val batting = state.innings.flatMap { it.batting }.groupBy { it.playerId }
    val bowling = state.innings.flatMap { it.bowling }.groupBy { it.playerId }
    val matchLine = strings.get(R.string.match_title, config.teamAName, config.teamBName)

    // Who gets a card, in order: POTM first, then by points.
    // KOTLIN NOTE - `sortedByDescending { it == potmId }` sorts true before false; the sort is
    // stable, so everyone else keeps the points order they already had.
    val order = points.map { it.playerId }.sortedByDescending { it == potmId }
        .filter { it in batting || it in bowling }

    // KOTLIN NOTE - `mapNotNull { }` maps and drops nulls in one step; `return@mapNotNull null`
    // skips this item (like `continue`). Java: .map(...).filter(Objects::nonNull).
    return order.mapNotNull { id ->
        val player = byId[id] ?: return@mapNotNull null
        val p = points.first { it.playerId == id }
        val bat = batting[id].orEmpty()
        val bowl = bowling[id].orEmpty()

        val runs = bat.sumOf { it.runs }
        val balls = bat.sumOf { it.balls }
        val notOut = bat.isNotEmpty() && bat.none { it.isOut }
        val wickets = bowl.sumOf { it.wickets }
        val conceded = bowl.sumOf { it.runsConceded }
        val bowled = bowl.sumOf { it.legalBalls }

        val battingText = "$runs${if (notOut) "*" else ""} ($balls)"
        val bowlingText = "$wickets/$conceded"
        val leadsWithBowling = bowl.isNotEmpty() &&
            (bat.isEmpty() || p.wickets + p.economy >= p.runs + p.boundaryBonus + p.tempo)

        val stats = buildList {
            if (leadsWithBowling) {
                add(CardStat(strings.get(R.string.card_stat_overs), formatOvers(bowled)))
                if (bowled > 0) add(CardStat(strings.get(R.string.card_stat_economy), decimal(runRate(conceded, bowled), 2)))
                if (bat.isNotEmpty()) add(CardStat(strings.get(R.string.card_stat_batting), battingText))
            } else {
                if (balls > 0) add(CardStat(strings.get(R.string.card_stat_strike_rate), decimal(runs * 100.0 / balls, 1)))
                add(CardStat(strings.get(R.string.card_stat_boundaries), "${bat.sumOf { it.fours }} / ${bat.sumOf { it.sixes }}"))
                if (bowl.isNotEmpty()) add(CardStat(strings.get(R.string.card_stat_bowling), bowlingText))
            }
            val fieldingDismissals = (p.fielding / PotmCalculator.PER_FIELDING_DISMISSAL).toInt()
            if (fieldingDismissals > 0) add(CardStat(strings.get(R.string.card_stat_fielding), fieldingDismissals.toString()))
        }.take(4)

        PlayerCardData(
            playerId = id,
            name = player.name,
            team = player.team,
            teamName = config.teamName(player.team),
            isPotm = id == potmId,
            headline = if (leadsWithBowling) bowlingText else battingText,
            caption = if (leadsWithBowling) strings.get(R.string.card_caption_bowling, formatOvers(bowled))
            else strings.get(R.string.card_caption_batting),
            stats = stats,
            breakdown = if (id == potmId) p.breakdownRows(limit = BREAKDOWN_ON_CARD).map { CardStat(strings.get(it.label), it.value) } else emptyList(),
            points = formatPoints(p.total),
            matchLine = matchLine,
            result = resultText,
            shots = shots[id].orEmpty(),
        )
    }
}

private fun decimal(value: Double, places: Int) = String.format(Locale.ROOT, "%.${places}f", value)

/** The share card has room for one row of 3 point parts; the result screen shows them all. */
private const val BREAKDOWN_ON_CARD = 3
