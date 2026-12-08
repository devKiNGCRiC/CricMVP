package com.devking.cricmvp.data.db.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.devking.cricmvp.domain.model.ShotZone
import com.devking.cricmvp.domain.model.WicketDetail
import com.devking.cricmvp.domain.model.WicketType

/**
 * One delivery: a row-for-row copy of the domain's `Delivery`.
 * Together with `innings_events` this table is the match's ball-by-ball log.
 * Rows are only ever inserted (record a ball) or deleted (Undo), never updated.
 *
 * The unique index on (matchId, innings, sequence) guarantees two balls can't claim
 * the same position in the log.
 */
@Entity(
    tableName = "balls",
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
data class BallEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val matchId: Long,
    val innings: Int,
    val sequence: Int,
    val strikerId: Long,
    val nonStrikerId: Long?,
    val bowlerId: Long,
    val runsOffBat: Int,
    val isBoundary: Boolean,
    val isWide: Boolean,
    val isNoBall: Boolean,
    val byes: Int,
    val legByes: Int,
    val wicketType: WicketType?,
    val dismissedPlayerId: Long?,
    val fielderId: Long?,
    val shotZone: ShotZone?,
    val wicketDetail: WicketDetail?,
)
