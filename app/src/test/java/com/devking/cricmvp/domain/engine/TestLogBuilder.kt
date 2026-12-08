package com.devking.cricmvp.domain.engine

import com.devking.cricmvp.domain.model.Delivery
import com.devking.cricmvp.domain.model.EventType
import com.devking.cricmvp.domain.model.InningsEvent
import com.devking.cricmvp.domain.model.LogItem
import com.devking.cricmvp.domain.model.MatchConfig
import com.devking.cricmvp.domain.model.MatchState
import com.devking.cricmvp.domain.model.Player
import com.devking.cricmvp.domain.model.ScoringMode
import com.devking.cricmvp.domain.model.ShotZone
import com.devking.cricmvp.domain.model.Team
import com.devking.cricmvp.domain.model.WicketDetail
import com.devking.cricmvp.domain.model.WicketType

/**
 * TEST HELPER: builds a ball-by-ball log the same way the scoring screen will,
 * so tests read like a match: `openers().ball(runsOffBat = 1).dots(5)`.
 *
 * Default match: 3-a-side, 2 overs, Team A bats first.
 *   Team A batters: ids 1, 2, 3       Team B bowlers: ids 11, 12, 13
 *
 * Each ball records the current striker, non-striker and bowler by asking the
 * engine for the state so far: exactly what the real ScoringViewModel will do.
 *
 * KOTLIN NOTE - default parameter values: `fun ball(runsOffBat: Int = 0, ...)`
 * lets callers skip arguments: ball() is a dot ball, ball(runsOffBat = 4, isBoundary = true) a four.
 * Java needs a separate overloaded method for every combination.
 *
 * KOTLIN NOTE - `apply { ... }` runs the block with `this` = the builder and then
 * returns the builder, so calls can be chained (builder pattern without `return this;`).
 */
class TestLogBuilder(
    val config: MatchConfig = threeASide(),
) {
    val players: List<Player> = listOf(
        Player(1, Team.A, "Rohit"), Player(2, Team.A, "Virat"), Player(3, Team.A, "Surya"),
        Player(11, Team.B, "Bumrah"), Player(12, Team.B, "Jadeja"), Player(13, Team.B, "Kuldeep"),
    )

    private val log = mutableListOf<LogItem>()
    private var sequence = 0
    private var innings = 1

    fun openers(striker: Long = 1, nonStriker: Long = 2, bowler: Long = 11) = apply {
        event(EventType.NEW_BATTER, striker, onStrike = true)
        event(EventType.NEW_BATTER, nonStriker, onStrike = false)
        event(EventType.NEW_BOWLER, bowler)
    }

    fun event(type: EventType, playerId: Long, onStrike: Boolean = false) = apply {
        sequence++
        log += InningsEvent(innings, sequence, type, playerId, onStrike)
    }

    fun bowler(playerId: Long) = event(EventType.NEW_BOWLER, playerId)

    fun ball(
        runsOffBat: Int = 0,
        isBoundary: Boolean = false,
        isWide: Boolean = false,
        isNoBall: Boolean = false,
        byes: Int = 0,
        legByes: Int = 0,
        wicketType: WicketType? = null,
        dismissedPlayerId: Long? = null,
        fielderId: Long? = null,
        shotZone: ShotZone? = null,
        wicketDetail: WicketDetail? = null,
    ) = apply {
        val now = state().current!!
        sequence++
        log += Delivery(
            innings = innings,
            sequence = sequence,
            strikerId = now.strikerId!!,
            nonStrikerId = now.nonStrikerId,
            bowlerId = now.bowlerId!!,
            runsOffBat = runsOffBat,
            isBoundary = isBoundary,
            isWide = isWide,
            isNoBall = isNoBall,
            byes = byes,
            legByes = legByes,
            wicketType = wicketType,
            dismissedPlayerId = dismissedPlayerId,
            fielderId = fielderId,
            shotZone = shotZone,
            wicketDetail = wicketDetail,
        )
    }

    /** `repeat(n) { ... }` is a standard Kotlin function: run the block n times. */
    fun dots(count: Int) = apply { repeat(count) { ball() } }

    /** Start the second innings (sequence numbers restart, as in the database). */
    fun secondInnings() = apply {
        innings = 2
        sequence = 0
    }

    fun state(): MatchState = ScoringEngine.replay(config, players, log)

    fun log(): List<LogItem> = log.toList()

    companion object {
        /*
         * KOTLIN NOTE - `companion object`: members here belong to the CLASS, not to an
         * instance. Java equivalent: `static`. Called as TestLogBuilder.threeASide().
         */
        fun threeASide(
            overs: Int = 2,
            players: Int = 3,
            lastManStands: Boolean = false,
            mode: ScoringMode = ScoringMode.BASIC,
        ) = MatchConfig(
            teamAName = "Tigers",
            teamBName = "Warriors",
            battingFirst = Team.A,
            oversPerInnings = overs,
            playersPerTeam = players,
            scoringMode = mode,
            lastManStands = lastManStands,
            noLbw = false,
            oneTipOneHand = false,
        )
    }
}
