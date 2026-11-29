package com.splashmobileproductions.scorekeep

import android.app.Application
import android.content.Context
import com.splashmobileproductions.scorekeep.data.GameRepository
import com.splashmobileproductions.scorekeep.data.ProfileRepository
import com.splashmobileproductions.scorekeep.data.ScoreKeepDatabase
import com.splashmobileproductions.scorekeep.data.SettingsRepository

/** Simple manual dependency container. */
class AppContainer(context: Context) {
    private val database = ScoreKeepDatabase.create(context)
    val games = GameRepository(database)
    val profiles = ProfileRepository(database)
    val settings = SettingsRepository(context)
}

class ScoreKeepApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

val Context.appContainer: AppContainer get() = (applicationContext as ScoreKeepApp).container
