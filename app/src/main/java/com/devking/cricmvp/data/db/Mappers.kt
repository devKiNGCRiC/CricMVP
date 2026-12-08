package com.devking.cricmvp.data.db

import com.devking.cricmvp.data.db.entities.BallEntity
import com.devking.cricmvp.data.db.entities.InningsEventEntity
import com.devking.cricmvp.data.db.entities.MatchEntity
import com.devking.cricmvp.data.db.entities.PlayerEntity
import com.devking.cricmvp.domain.model.Delivery
import com.devking.cricmvp.domain.model.InningsEvent
import com.devking.cricmvp.domain.model.MatchConfig
import com.devking.cricmvp.domain.model.Player

/*
 * Converters between database rows (entities) and domain models.
 *
 * Why two sets of classes? Entities follow the DATABASE's needs (ids, foreign keys, Room
 * annotations). Domain models follow the CRICKET rules. Mapping keeps the scoring engine
 * free of Room, so it stays plain, testable Kotlin.
 *
 * KOTLIN NOTE - extension functions again: `fun BallEntity.toDomain()` reads like a method
 * on BallEntity (`ball.toDomain()`) without putting database knowledge into the class itself.
 * Expression body: `= Delivery(...)` instead of `{ return Delivery(...) }`.
 */

fun MatchEntity.toConfig() = MatchConfig(
    teamAName = teamAName,
    teamBName = teamBName,
    battingFirst = battingFirst,
    oversPerInnings = oversPerInnings,
    playersPerTeam = playersPerTeam,
    scoringMode = scoringMode,
    lastManStands = lastManStands,
    noLbw = noLbw,
    oneTipOneHand = oneTipOneHand,
)

fun PlayerEntity.toDomain() = Player(id = id, team = team, name = name)

fun BallEntity.toDomain() = Delivery(
    innings = innings,
    sequence = sequence,
    strikerId = strikerId,
    nonStrikerId = nonStrikerId,
    bowlerId = bowlerId,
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
    id = id,
)

fun Delivery.toEntity(matchId: Long) = BallEntity(
    matchId = matchId,
    innings = innings,
    sequence = sequence,
    strikerId = strikerId,
    nonStrikerId = nonStrikerId,
    bowlerId = bowlerId,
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

fun InningsEventEntity.toDomain() = InningsEvent(
    innings = innings,
    sequence = sequence,
    type = type,
    playerId = playerId,
    onStrike = onStrike,
    id = id,
)

fun InningsEvent.toEntity(matchId: Long) = InningsEventEntity(
    matchId = matchId,
    innings = innings,
    sequence = sequence,
    type = type,
    playerId = playerId,
    onStrike = onStrike,
)
