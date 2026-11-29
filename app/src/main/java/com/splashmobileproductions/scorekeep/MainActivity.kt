package com.splashmobileproductions.scorekeep

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.splashmobileproductions.scorekeep.data.Settings
import com.splashmobileproductions.scorekeep.data.ThemeMode
import com.splashmobileproductions.scorekeep.ui.ScoreKeepNavHost
import com.splashmobileproductions.scorekeep.ui.theme.ScoreKeepTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val settingsFlow = appContainer.settings.settings
        setContent {
            val settings by settingsFlow.collectAsStateWithLifecycle(initialValue = Settings())
            val dark = when (settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            ScoreKeepTheme(darkTheme = dark, dynamicColor = settings.dynamicColor) {
                ScoreKeepNavHost(settings = settings)
            }
        }
    }
}
