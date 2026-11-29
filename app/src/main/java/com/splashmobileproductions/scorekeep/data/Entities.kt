package com.splashmobileproductions.scorekeep.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "games")
data class GameEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val profileId: String,
    /** JSON snapshot of the profile when the game started. */
    val profileJson: String,
    val createdAt: Long,
    val updatedAt: Long,
    /** Counter mode: the period currently being played. */
    val currentPeriod: Int = 1,
    /** Set when the user ends an open-ended game. */
    val endedAt: Long? = null,
    /** Seat that deals the first round; the deal rotates from here. */
    @ColumnInfo(defaultValue = "0") val firstDealer: Int = 0,
)

@Entity(
    tableName = "participants",
    primaryKeys = ["gameId", "seat"],
    foreignKeys = [ForeignKey(GameEntity::class, ["id"], ["gameId"], onDelete = ForeignKey.CASCADE)],
)
data class ParticipantEntity(
    val gameId: Long,
    val seat: Int,
    val name: String,
    val colorIndex: Int,
    /** Team members, newline separated. */
    @ColumnInfo(defaultValue = "") val members: String = "",
)

@Entity(
    tableName = "scores",
    foreignKeys = [ForeignKey(GameEntity::class, ["id"], ["gameId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("gameId")],
)
data class ScoreEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val gameId: Long,
    val seat: Int,
    val round: Int,
    val points: Int,
    val bid: Int? = null,
    val tricks: Int? = null,
    val note: String = "",
    val createdAt: Long,
    @ColumnInfo(defaultValue = "0") val nilBid: Boolean = false,
    val nilMade: Boolean? = null,
)

/** Remembered player names for quick picking when starting a game. */
@Entity(tableName = "players", indices = [Index(value = ["name"], unique = true)])
data class PlayerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val lastUsed: Long,
    val timesPlayed: Int = 0,
)

@Entity(tableName = "profiles")
data class ProfileEntity(
    @PrimaryKey val id: String,
    val json: String,
    val updatedAt: Long,
)
