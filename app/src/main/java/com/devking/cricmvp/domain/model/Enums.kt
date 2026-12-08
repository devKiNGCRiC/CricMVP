package com.devking.cricmvp.domain.model

/*
 * The fixed choices in a cricket match, as enums.
 *
 * DOMAIN LAYER: everything under `domain/` is plain Kotlin with NO Android imports.
 * That's why it can be unit-tested on the JVM in milliseconds, and why the scoring
 * rules don't care whether the screen is XML, Compose or a web page.
 *
 * KOTLIN NOTE - `enum class` works like a Java enum: a fixed set of named constants.
 *   Java:   public enum Team { A, B }
 *   Kotlin: enum class Team { A, B }
 * Room stores enums as their name (TEXT), e.g. "CAUGHT".
 *
 * KOTLIN NOTE - one file, many classes: unlike Java, a Kotlin file can hold several
 * public classes. Small related types (like these enums) live together.
 */

/** The two sides. Team A / B names come from MatchConfig. */
enum class Team {
    A, B;

    /*
     * Enums can have functions. `when` is Kotlin's switch, but it's an EXPRESSION:
     * it returns a value. Because every enum case is covered, no `else` is needed,
     * and adding a new case later is a compile error until it's handled here.
     */
    fun other(): Team = when (this) {
        A -> B
        B -> A
    }
}

/** BASIC = runs and wickets only. PRO = also where each shot went. */
enum class ScoringMode { BASIC, PRO }

enum class MatchStatus { IN_PROGRESS, COMPLETED, ABANDONED }

/** Ways a batter can be out on a delivery. Retirements are events, not wickets on a ball. */
enum class WicketType(val creditsBowler: Boolean) {
    // Enum constants can carry values, like a Java enum with a constructor.
    BOWLED(true),
    CAUGHT(true),
    LBW(true),
    RUN_OUT(false),
    STUMPED(true),
    HIT_WICKET(true),
}

/** Pro mode: the 8 fielding regions of a wagon wheel (for a right-handed batter). */
enum class ShotZone { THIRD_MAN, POINT, COVER, MID_OFF, MID_ON, MID_WICKET, SQUARE_LEG, FINE_LEG }

/** Pro mode: which stump was hit (bowled) or in line (LBW). */
enum class WicketDetail { OFF_STUMP, MIDDLE_STUMP, LEG_STUMP }

/** Things that happen between deliveries and change who is batting or bowling. */
enum class EventType { NEW_BATTER, NEW_BOWLER, RETIRED_HURT, RETIRED_OUT }

/** What the scorer has to do next. The scoring screen opens the matching sheet. */
enum class Phase { NEEDS_OPENERS, NEEDS_BOWLER, NEEDS_BATTER, IN_PLAY, INNINGS_BREAK, COMPLETED }
