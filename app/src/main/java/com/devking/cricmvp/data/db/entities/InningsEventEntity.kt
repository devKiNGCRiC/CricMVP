package com.devking.cricmvp.data.db.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.devking.cricmvp.domain.model.EventType

/**
 * A between-balls event (new batter, new bowler, retirement): a copy of the domain's `InningsEvent`.
 * `sequence` shares its counter with the balls table, so balls and events interleave in one log.
 */
@Entity(
    tableName = "innings_events",
    foreignKeys = [
        ForeignKey(
            entity = MatchEntity::class,
            parentColumns = ["id"],
            childColumns = ["matchId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["matchId", "innings", "sequence"], unique = true)],
)
data class InningsEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val matchId: Long,
    val innings: Int,
    val sequence: Int,
    val type: EventType,
    val playerId: Long,
    val onStrike: Boolean,
)
