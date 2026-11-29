package com.splashmobileproductions.scorekeep.data

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [GameEntity::class, ParticipantEntity::class, ScoreEntity::class, PlayerEntity::class, ProfileEntity::class],
    version = 3,
    exportSchema = true,
    autoMigrations = [
        AutoMigration(from = 1, to = 2), // games.firstDealer
        AutoMigration(from = 2, to = 3), // participants.members, scores.nilBid/nilMade
    ],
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
