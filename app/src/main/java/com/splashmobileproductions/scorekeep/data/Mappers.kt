package com.splashmobileproductions.scorekeep.data

import com.splashmobileproductions.scorekeep.model.GameProfile
import com.splashmobileproductions.scorekeep.model.Participant
import com.splashmobileproductions.scorekeep.model.ScoreEntry
import kotlinx.serialization.json.Json

/** Profiles are stored as JSON so new fields don't need schema migrations. */
val ProfileJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

fun GameProfile.toJson(): String = ProfileJson.encodeToString(GameProfile.serializer(), this)
fun profileFromJson(json: String): GameProfile = ProfileJson.decodeFromString(GameProfile.serializer(), json)

private const val MEMBER_SEPARATOR = "\n"

internal fun ScoreEntity.toModel() = ScoreEntry(
    id = id, seat = seat, round = round, points = points, bid = bid, tricks = tricks,
    note = note, nilBid = nilBid, nilMade = nilMade,
)

internal fun ScoreEntry.toEntity(gameId: Long, now: Long) = ScoreEntity(
    id = id, gameId = gameId, seat = seat, round = round, points = points, bid = bid, tricks = tricks,
    note = note, nilBid = nilBid, nilMade = nilMade, createdAt = now,
)

internal fun ParticipantEntity.toModel() = Participant(
    seat = seat,
    name = name,
    colorIndex = colorIndex,
    members = members.split(MEMBER_SEPARATOR).map(String::trim).filter(String::isNotEmpty),
)

internal fun Participant.toEntity(gameId: Long) = ParticipantEntity(
    gameId = gameId,
    seat = seat,
    name = name.trim(),
    colorIndex = colorIndex,
    members = members.map(String::trim).filter(String::isNotEmpty).joinToString(MEMBER_SEPARATOR),
)
