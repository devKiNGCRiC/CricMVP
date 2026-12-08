package com.devking.cricmvp.data.db.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.devking.cricmvp.domain.model.Team

/**
 * One player in one match.
 *
 * FOREIGN KEY: `matchId` must point at a real row in `matches`. onDelete = CASCADE means
 * deleting a match automatically deletes its players (no orphan rows).
 * The INDEX on matchId makes "all players of match X" fast, and Room warns without it.
 */
@Entity(
    tableName = "players",
    foreignKeys = [
        ForeignKey(
            entity = MatchEntity::class,
            parentColumns = ["id"],
            childColumns = ["matchId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("matchId")],
)
data class PlayerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val matchId: Long,
    val team: Team,
    val name: String,
    val listOrder: Int,
)
