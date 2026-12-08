package com.devking.cricmvp.data.db.entities

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.devking.cricmvp.domain.model.MatchStatus
import com.devking.cricmvp.domain.model.ScoringMode
import com.devking.cricmvp.domain.model.Team

/**
 * ROOM ENTITY = one database TABLE. Each property becomes a column.
 * This table holds one row per match: its settings and its final outcome.
 * The balls themselves live in `balls` and `innings_events` (the log).
 *
 * MVVM role: this is the MODEL layer's storage format. The rest of the app never sees it
 * directly; Mappers.kt converts it to the domain's MatchConfig. Keeping database classes
 * separate means a schema change doesn't ripple through the scoring rules.
 *
 * Enum columns (Team, ScoringMode, MatchStatus) are stored as their name, e.g. "IN_PROGRESS".
 *
 * KOTLIN NOTE - ANNOTATIONS like @Entity work as in Java. Room's KSP processor reads them at
 * compile time and generates the SQL code (that's why `ksp(libs.androidx.room.compiler)` is in Gradle).
 */
@Entity(tableName = "matches")
data class MatchEntity(
    // autoGenerate: SQLite assigns 1, 2, 3... Pass 0 when inserting a new row.
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val createdAt: Long,
    val teamAName: String,
    val teamBName: String,
    val battingFirst: Team,
    val oversPerInnings: Int,
    val playersPerTeam: Int,
    val scoringMode: ScoringMode,
    val lastManStands: Boolean,
    val noLbw: Boolean,
    val oneTipOneHand: Boolean,
    val status: MatchStatus,
    val resultText: String? = null,
    val potmPlayerId: Long? = null,
    // Cached "54/3 (6.2)" strings so the history list doesn't replay every match.
    val teamAScoreText: String? = null,
    val teamBScoreText: String? = null,
)
