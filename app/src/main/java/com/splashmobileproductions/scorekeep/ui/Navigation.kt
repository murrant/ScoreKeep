package com.splashmobileproductions.scorekeep.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.splashmobileproductions.scorekeep.data.Settings
import com.splashmobileproductions.scorekeep.ui.components.LocalSettings
import com.splashmobileproductions.scorekeep.ui.game.GameScreen
import com.splashmobileproductions.scorekeep.ui.home.HomeScreen
import com.splashmobileproductions.scorekeep.ui.newgame.NewGameScreen
import com.splashmobileproductions.scorekeep.ui.profiles.ProfileEditorScreen
import com.splashmobileproductions.scorekeep.ui.profiles.ProfilesScreen
import com.splashmobileproductions.scorekeep.ui.settings.SettingsScreen
import kotlinx.serialization.Serializable

@Serializable object HomeRoute
@Serializable data class NewGameRoute(val profileId: String? = null)
@Serializable data class GameRoute(val gameId: Long)
@Serializable object ProfilesRoute
/** [profileId] null creates a new profile; a built-in id opens a copy to customize. */
@Serializable data class ProfileEditorRoute(val profileId: String? = null)
@Serializable object SettingsRoute

@Composable
fun ScoreKeepNavHost(settings: Settings) {
    val nav = rememberNavController()
    CompositionLocalProvider(LocalSettings provides settings) {
        NavHost(navController = nav, startDestination = HomeRoute) {
            composable<HomeRoute> {
                HomeScreen(
                    onNewGame = { profileId -> nav.navigate(NewGameRoute(profileId)) },
                    onOpenGame = { id -> nav.navigate(GameRoute(id)) },
                    onProfiles = { nav.navigate(ProfilesRoute) },
                    onSettings = { nav.navigate(SettingsRoute) },
                )
            }
            composable<NewGameRoute> { entry ->
                val route = entry.toRoute<NewGameRoute>()
                NewGameScreen(
                    initialProfileId = route.profileId,
                    onBack = { nav.popBackStack() },
                    onCreateProfile = { nav.navigate(ProfileEditorRoute()) },
                    onGameCreated = { id ->
                        nav.navigate(GameRoute(id)) { popUpTo(HomeRoute) }
                    },
                )
            }
            composable<GameRoute> { entry ->
                val route = entry.toRoute<GameRoute>()
                GameScreen(
                    gameId = route.gameId,
                    onBack = { nav.popBackStack() },
                    onOpenGame = { id -> nav.navigate(GameRoute(id)) { popUpTo(HomeRoute) } },
                )
            }
            composable<ProfilesRoute> {
                ProfilesScreen(
                    onBack = { nav.popBackStack() },
                    onEdit = { id -> nav.navigate(ProfileEditorRoute(id)) },
                    onCreate = { nav.navigate(ProfileEditorRoute()) },
                    onPlay = { id -> nav.navigate(NewGameRoute(id)) },
                )
            }
            composable<ProfileEditorRoute> { entry ->
                val route = entry.toRoute<ProfileEditorRoute>()
                ProfileEditorScreen(
                    profileId = route.profileId,
                    onDone = { nav.popBackStack() },
                )
            }
            composable<SettingsRoute> {
                SettingsScreen(onBack = { nav.popBackStack() })
            }
        }
    }
}
