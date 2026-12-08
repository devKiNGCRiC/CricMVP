package com.devking.cricmvp.domain.engine

import com.devking.cricmvp.domain.model.BatterLine
import com.devking.cricmvp.domain.model.BowlerLine
import com.devking.cricmvp.domain.model.Delivery
import com.devking.cricmvp.domain.model.EventType
import com.devking.cricmvp.domain.model.Extras
import com.devking.cricmvp.domain.model.FallOfWicket
import com.devking.cricmvp.domain.model.InningsEvent
import com.devking.cricmvp.domain.model.InningsState
import com.devking.cricmvp.domain.model.LogItem
import com.devking.cricmvp.domain.model.MatchConfig
import com.devking.cricmvp.domain.model.MatchState
import com.devking.cricmvp.domain.model.Phase
import com.devking.cricmvp.domain.model.Player
import com.devking.cricmvp.domain.model.Team

/**
 * THE SCORING ENGINE: turns the ball-by-ball log into the current match state.
 *
 * How it works: start from an empty scoreboard and apply every log item in order,
 * exactly like a scorer reading back their scorebook. Nothing is stored except the log,
 * so the score can never drift out of sync with what actually happened, and Undo
 * is just "delete the last log item and replay".
 *
 * KOTLIN NOTE - `object`: declares a class AND its single instance in one go (a singleton).
 *   Java: public final class ScoringEngine { private ScoringEngine() {} public static MatchState replay(...) }
 * Call it as ScoringEngine.replay(...). The engine holds no state of its own, so one instance is enough.
 */
object ScoringEngine {

    /** Rebuild the whole match from its log. The log may arrive in any order; we sort it. */
    fun replay(config: MatchConfig, players: List<Player>, log: List<LogItem>): MatchState {
        /*
         * KOTLIN NOTE - `sortedWith(compareBy(...))` returns a NEW sorted list (the input is
         * untouched). `{ it.innings }` is a lambda; compareBy sorts by innings, then sequence.
         * Java: list.stream().sorted(Comparator.comparing(...).thenComparing(...)).toList()
         */
        val ordered = log.sortedWith(compareBy({ it.innings }, { it.sequence }))

        // A mutable list of innings "scorebooks". `mutableListOf` = Java's new ArrayList<>().
        val books = mutableListOf<InningsBook>()

        for (item in ordered) {
            // Open the next innings' book the first time one of its items appears.
            while (books.size < item.innings) {
                books += newBook(config, books)
            }
            val book = books[item.innings - 1]

            /*
             * KOTLIN NOTE - `when` with `is` checks the type AND smart-casts it: inside the
             * `is Delivery ->` branch, `item` is already a Delivery, no cast needed.
             * Java: if (item instanceof Delivery d) { ... } else if (...)
             * Because LogItem is sealed, this `when` covers every case: no `else` needed.
             */
            when (item) {
                is Delivery -> book.applyDelivery(item)
                is InningsEvent -> book.applyEvent(item)
            }
        }
        if (books.isEmpty()) books += newBook(config, books)

        val innings = books.map { it.toState() }
        return MatchState(innings = innings, phase = phaseOf(books.last()), result = null)
    }

    private fun newBook(config: MatchConfig, existing: List<InningsBook>): InningsBook {
        val number = existing.size + 1
        val battingTeam = if (number == 1) config.battingFirst else config.battingFirst.other()
        val target = if (number == 2) existing[0].runs + 1 else null
        return InningsBook(number, battingTeam, target)
    }

    /** What the scorer must do next, in priority order. */
    private fun phaseOf(book: InningsBook): Phase = when {
        // `when` without an argument = a clean if / else-if chain.
        book.batting.size < 2 || book.bowling.isEmpty() -> Phase.NEEDS_OPENERS
        book.bowlerId == null -> Phase.NEEDS_BOWLER
        else -> Phase.IN_PLAY
    }
}

/**
 * A running "scorebook" for one innings, filled in item by item during a replay.
 * It's `private` to this file and MUTABLE on purpose: it's only used inside replay(),
 * which turns it into an immutable InningsState at the end (toState()).
 *
 * KOTLIN NOTE - `private class` at file level = visible only in this file.
 */
private class InningsBook(
    val number: Int,
    val battingTeam: Team,
    val target: Int?,
) {
    var runs = 0
    var wickets = 0
    var legalBalls = 0
    var wides = 0
    var noBalls = 0
    var byes = 0
    var legByes = 0
    var strikerId: Long? = null
    var nonStrikerId: Long? = null
    var bowlerId: Long? = null
    var lastOverBowlerId: Long? = null
    var runsConcededThisOver = 0
    val currentOver = mutableListOf<Delivery>()
    val fallOfWickets = mutableListOf<FallOfWicket>()

    // LinkedHashMap keeps insertion order = batting order / bowling order.
    val batting = LinkedHashMap<Long, BatterTally>()
    val bowling = LinkedHashMap<Long, BowlerTally>()

    fun applyDelivery(d: Delivery) {
        // --- 1. Runs for the team -------------------------------------------------------
        val penalty = (if (d.isWide) 1 else 0) + (if (d.isNoBall) 1 else 0)
        runs += d.runsOffBat + d.byes + d.legByes + penalty

        // --- 2. Extras column -----------------------------------------------------------
        if (d.isWide) {
            wides += 1 + d.byes   // runs taken off a wide are scored as wides (Laws of Cricket)
        } else {
            byes += d.byes
        }
        legByes += d.legByes
        if (d.isNoBall) noBalls += 1

        // --- 3. Batter: runs off the bat, and a ball faced unless it was a wide ----------
        val batter = batterTally(d.strikerId)
        if (!d.isWide) batter.balls += 1
        batter.runs += d.runsOffBat
        if (d.isBoundary && d.runsOffBat == 4) batter.fours += 1
        if (d.isBoundary && d.runsOffBat == 6) batter.sixes += 1

        // --- 4. Bowler: everything except byes / leg-byes is charged to them -------------
        val charged = d.runsOffBat + (if (d.isWide) 1 + d.byes else 0) + (if (d.isNoBall) 1 else 0)
        val bowler = bowlerTally(d.bowlerId)
        bowler.runsConceded += charged
        if (d.isWide) bowler.wides += 1
        if (d.isNoBall) bowler.noBalls += 1
        if (d.isLegal) bowler.legalBalls += 1
        runsConcededThisOver += charged
        currentOver += d

        // --- 5. Wickets: Task 3 -------------------------------------------------------------
        if (d.wicketType != null) TODO("Wickets are handled in Task 3")

        // --- 6. Strike: odd runs RUN swap ends. A boundary is not run. ---------------------
        val runsRun = (if (d.isBoundary) 0 else d.runsOffBat) + d.byes + d.legByes
        if (runsRun % 2 == 1) swapStrike()

        // --- 7. End of over after 6 legal balls --------------------------------------------
        if (d.isLegal) {
            legalBalls += 1
            if (legalBalls % 6 == 0) endOver()
        }
    }

    fun applyEvent(e: InningsEvent) {
        when (e.type) {
            EventType.NEW_BATTER -> placeBatter(e.playerId, e.onStrike)
            EventType.NEW_BOWLER -> {
                bowlerId = e.playerId
                bowlerTally(e.playerId) // make sure they appear in the bowling list
            }
            EventType.RETIRED_HURT, EventType.RETIRED_OUT -> TODO("Retirements are handled in Task 3")
        }
    }

    /** Put a batter at the end they chose. If that end is taken, its batter moves to the empty end. */
    private fun placeBatter(id: Long, onStrike: Boolean) {
        batterTally(id)
        if (onStrike) {
            if (nonStrikerId == null) nonStrikerId = strikerId
            strikerId = id
        } else {
            if (strikerId == null) strikerId = nonStrikerId
            nonStrikerId = id
        }
    }

    private fun swapStrike() {
        // KOTLIN NOTE - `val` inside a function = a local constant (Java: final Long previous = ...).
        val previousStriker = strikerId
        strikerId = nonStrikerId
        nonStrikerId = previousStriker
    }

    private fun endOver() {
        // A maiden: the bowler conceded nothing in the whole over.
        if (runsConcededThisOver == 0) bowlerId?.let { bowlerTally(it).maidens += 1 }
        /*
         * KOTLIN NOTE - `?.let { ... }`: "if bowlerId is not null, run this block with it as `it`".
         * Java: if (bowlerId != null) { bowlerTally(bowlerId).maidens++; }
         */
        swapStrike()
        lastOverBowlerId = bowlerId
        bowlerId = null           // the scorer must pick the next over's bowler
        runsConcededThisOver = 0
        currentOver.clear()
    }

    /*
     * KOTLIN NOTE - `getOrPut(key) { default }`: return the existing value, or create it with the
     * lambda, store it and return it. Java: map.computeIfAbsent(id, k -> new BatterTally(k))
     */
    private fun batterTally(id: Long) = batting.getOrPut(id) { BatterTally(id) }
    private fun bowlerTally(id: Long) = bowling.getOrPut(id) { BowlerTally(id) }

    fun toState() = InningsState(
        number = number,
        battingTeam = battingTeam,
        runs = runs,
        wickets = wickets,
        legalBalls = legalBalls,
        extras = Extras(wides = wides, noBalls = noBalls, byes = byes, legByes = legByes),
        strikerId = strikerId,
        nonStrikerId = nonStrikerId,
        bowlerId = bowlerId,
        lastOverBowlerId = lastOverBowlerId,
        // KOTLIN NOTE - `.map { }` transforms each element into a new list (Java: stream().map().toList()).
        batting = batting.values.map { it.toLine() },
        bowling = bowling.values.map { it.toLine() },
        fallOfWickets = fallOfWickets.toList(),
        currentOver = currentOver.toList(),
        target = target,
        isComplete = false,
        vacantEndIsStrike = null,
    )
}

/** Mutable counters for one batter during a replay. */
private class BatterTally(val playerId: Long) {
    var runs = 0
    var balls = 0
    var fours = 0
    var sixes = 0
    var dismissal: Delivery? = null
    var retired: EventType? = null

    fun toLine() = BatterLine(playerId, runs, balls, fours, sixes, dismissal, retired)
}

/** Mutable counters for one bowler during a replay. */
private class BowlerTally(val playerId: Long) {
    var legalBalls = 0
    var runsConceded = 0
    var wickets = 0
    var maidens = 0
    var wides = 0
    var noBalls = 0

    fun toLine() = BowlerLine(playerId, legalBalls, runsConceded, wickets, maidens, wides, noBalls)
}
