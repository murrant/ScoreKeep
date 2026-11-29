package com.splashmobileproductions.scorekeep.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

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

@Dao
interface GameDao {
    @Query("SELECT * FROM games ORDER BY updatedAt DESC")
    fun observeGames(): Flow<List<GameEntity>>

    @Query("SELECT * FROM games WHERE id = :id")
    fun observeGame(id: Long): Flow<GameEntity?>

    @Query("SELECT * FROM games WHERE id = :id")
    suspend fun getGame(id: Long): GameEntity?

    @Insert
    suspend fun insertGame(game: GameEntity): Long

    @Query("UPDATE games SET title = :title, updatedAt = :now WHERE id = :id")
    suspend fun renameGame(id: Long, title: String, now: Long)

    @Query("UPDATE games SET currentPeriod = :period, updatedAt = :now WHERE id = :id")
    suspend fun setPeriod(id: Long, period: Int, now: Long)

    @Query("UPDATE games SET endedAt = :endedAt, updatedAt = :now WHERE id = :id")
    suspend fun setEnded(id: Long, endedAt: Long?, now: Long)

    @Query("UPDATE games SET updatedAt = :now WHERE id = :id")
    suspend fun touch(id: Long, now: Long)

    @Query("DELETE FROM games WHERE id = :id")
    suspend fun deleteGame(id: Long)

    @Query("DELETE FROM games")
    suspend fun deleteAllGames()

    @Insert
    suspend fun insertParticipants(participants: List<ParticipantEntity>)

    @Query("SELECT * FROM participants WHERE gameId = :gameId ORDER BY seat")
    fun observeParticipants(gameId: Long): Flow<List<ParticipantEntity>>

    @Query("SELECT * FROM participants WHERE gameId = :gameId ORDER BY seat")
    suspend fun getParticipants(gameId: Long): List<ParticipantEntity>

    @Query("SELECT * FROM participants ORDER BY gameId, seat")
    fun observeAllParticipants(): Flow<List<ParticipantEntity>>

    @Query("UPDATE participants SET name = :name WHERE gameId = :gameId AND seat = :seat")
    suspend fun renameParticipant(gameId: Long, seat: Int, name: String)

    @Query("SELECT * FROM scores WHERE gameId = :gameId ORDER BY round, id")
    fun observeScores(gameId: Long): Flow<List<ScoreEntity>>

    @Query("SELECT * FROM scores WHERE gameId = :gameId ORDER BY round, id")
    suspend fun getScores(gameId: Long): List<ScoreEntity>

    @Query("SELECT * FROM scores ORDER BY gameId, round, id")
    fun observeAllScores(): Flow<List<ScoreEntity>>

    @Insert
    suspend fun insertScores(scores: List<ScoreEntity>)

    @Upsert
    suspend fun upsertScores(scores: List<ScoreEntity>)

    @Query("DELETE FROM scores WHERE id = :id")
    suspend fun deleteScore(id: Long)

    @Query("DELETE FROM scores WHERE gameId = :gameId AND round = :round")
    suspend fun deleteRound(gameId: Long, round: Int)

    @Query("DELETE FROM scores WHERE gameId = :gameId")
    suspend fun deleteScoresForGame(gameId: Long)

    @Query("SELECT * FROM scores WHERE gameId = :gameId ORDER BY id DESC LIMIT 1")
    suspend fun lastScore(gameId: Long): ScoreEntity?

    /** Shifts later rounds down after one is removed so rounds stay contiguous. */
    @Query("UPDATE scores SET round = round - 1 WHERE gameId = :gameId AND round > :round")
    suspend fun closeRoundGap(gameId: Long, round: Int)

    @Transaction
    suspend fun replaceRound(gameId: Long, round: Int, scores: List<ScoreEntity>, now: Long) {
        deleteRound(gameId, round)
        insertScores(scores)
        touch(gameId, now)
    }

    @Transaction
    suspend fun removeRound(gameId: Long, round: Int, now: Long) {
        deleteRound(gameId, round)
        closeRoundGap(gameId, round)
        touch(gameId, now)
    }
}

@Dao
interface PlayerDao {
    @Query("SELECT * FROM players ORDER BY lastUsed DESC, name")
    fun observePlayers(): Flow<List<PlayerEntity>>

    @Query("SELECT * FROM players WHERE name = :name COLLATE NOCASE LIMIT 1")
    suspend fun findByName(name: String): PlayerEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(player: PlayerEntity): Long

    @Query("UPDATE players SET lastUsed = :now, timesPlayed = timesPlayed + 1 WHERE id = :id")
    suspend fun markUsed(id: Long, now: Long)

    @Query("UPDATE players SET name = :name WHERE id = :id")
    suspend fun rename(id: Long, name: String)

    @Query("DELETE FROM players WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface ProfileDao {
    @Query("SELECT * FROM profiles ORDER BY updatedAt DESC")
    fun observeProfiles(): Flow<List<ProfileEntity>>

    @Query("SELECT * FROM profiles WHERE id = :id")
    suspend fun get(id: String): ProfileEntity?

    @Upsert
    suspend fun upsert(profile: ProfileEntity)

    @Query("DELETE FROM profiles WHERE id = :id")
    suspend fun delete(id: String)
}

@Database(
    entities = [GameEntity::class, ParticipantEntity::class, ScoreEntity::class, PlayerEntity::class, ProfileEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class ScoreKeepDatabase : RoomDatabase() {
    abstract fun gameDao(): GameDao
    abstract fun playerDao(): PlayerDao
    abstract fun profileDao(): ProfileDao

    companion object {
        fun create(context: Context): ScoreKeepDatabase =
            Room.databaseBuilder(context, ScoreKeepDatabase::class.java, "scorekeep.db").build()
    }
}
