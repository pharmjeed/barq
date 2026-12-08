package com.pharmjeed.barq.ui

import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.pharmjeed.barq.AppModel
import com.pharmjeed.barq.BuildConfig
import com.pharmjeed.barq.RouteRequest
import com.pharmjeed.barq.Screen
import com.pharmjeed.barq.ui.screens.BoardScreen
import com.pharmjeed.barq.ui.screens.CharacterScreen
import com.pharmjeed.barq.ui.screens.FragmentScreen
import com.pharmjeed.barq.ui.screens.FriendsScreen
import com.pharmjeed.barq.ui.screens.GameScreen
import com.pharmjeed.barq.ui.screens.GateScreen
import com.pharmjeed.barq.ui.screens.GoodbyeScreen
import com.pharmjeed.barq.ui.screens.JourneyScreen
import com.pharmjeed.barq.ui.screens.LevelScreen
import com.pharmjeed.barq.ui.screens.MapScreen
import com.pharmjeed.barq.ui.screens.ParentIntroScreen
import com.pharmjeed.barq.ui.screens.ParentScreen
import com.pharmjeed.barq.ui.screens.ProfileEditScreen
import com.pharmjeed.barq.ui.screens.ProfilesScreen
import com.pharmjeed.barq.ui.screens.RestoreNoticeScreen
import com.pharmjeed.barq.ui.screens.SparkScreen
import com.pharmjeed.barq.ui.screens.SplashScreen
import com.pharmjeed.barq.ui.screens.StoryScreen
import kotlinx.coroutines.delay

/** Root: RTL everywhere (boards opt back into LTR geometry), theme, boot, session clock, back handling, router. */
@Composable
fun BarqRoot(model: AppModel, request: RouteRequest?) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        BarqTheme {
            // The world is drawn here, under the safe area, so it also fills the band beside the camera cutout.
            val glow = worldGlow(model, model.current)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (glow != null) Modifier.worldBackground(glow) else Modifier.background(BarqColors.Surface))
                    .windowInsetsPadding(WindowInsets.safeDrawing),
            ) {
                LaunchedEffect(Unit) { model.boot(request) }
                LaunchedEffect(Unit) {
                    while (true) {
                        delay(1000)
                        model.tick()
                    }
                }
                val screen = model.current
                if (BuildConfig.CI_ROUTES && model.demo && model.content != null && screen !is Screen.Splash) {
                    // CI screenshots (android/ci/screens.sh) wait for this line instead of a fixed sleep
                    LaunchedEffect(screen) {
                        withFrameNanos { } // composed
                        withFrameNanos { } // and drawn once
                        Log.i("BarqCI", "ready ${screen::class.simpleName}")
                    }
                }
                BackHandler(enabled = model.stack.size > 1 || screen is Screen.Goodbye) { model.back() }
                key(screen) {
                    ScreenHost(model, screen)
                }
            }
        }
    }
}

/** Glow colour of the world behind a child screen (the journey colour inside a journey); null = calm parent screen. */
private fun worldGlow(model: AppModel, screen: Screen): Color? {
    val content = model.content
    return when (screen) {
        is Screen.ParentIntro, is Screen.Gate, is Screen.ProfileEdit, is Screen.Parent, is Screen.RestoreNotice -> null
        is Screen.JourneyS -> parseHexColor(content?.journey(screen.id)?.color, BarqColors.Spark)
        is Screen.GameS -> parseHexColor(content?.journeyOfGame(screen.id)?.color, BarqColors.Spark)
        is Screen.LevelS -> parseHexColor(content?.journeyOfLevel(screen.id)?.color, BarqColors.Spark)
        else -> BarqColors.Spark
    }
}

@Composable
private fun ScreenHost(model: AppModel, screen: Screen) {
    if (model.content == null) {
        SplashScreen(model)
        return
    }
    when (screen) {
        is Screen.Splash -> SplashScreen(model)
        is Screen.ParentIntro -> ParentIntroScreen(model)
        is Screen.Gate -> GateScreen(model, screen.target)
        is Screen.Profiles -> ProfilesScreen(model)
        is Screen.ProfileEdit -> ProfileEditScreen(model, screen.profileId)
        is Screen.CharacterChoice -> CharacterScreen(model, screen.profileId)
        is Screen.Intro -> StoryScreen(model, finale = false)
        is Screen.WorldMap -> MapScreen(model)
        is Screen.JourneyS -> JourneyScreen(model, screen.id)
        is Screen.GameS -> GameScreen(model, screen.id)
        is Screen.LevelS -> LevelScreen(model, screen.id, screen.showSuccess)
        is Screen.SparkS -> SparkScreen(model, screen.gameId)
        is Screen.FragmentS -> FragmentScreen(model, screen.journeyId)
        is Screen.BarqBoardS -> BoardScreen(model)
        is Screen.Finale -> StoryScreen(model, finale = true)
        is Screen.Friends -> FriendsScreen(model)
        is Screen.Goodbye -> GoodbyeScreen(model)
        is Screen.Parent -> ParentScreen(model, screen.section)
        is Screen.RestoreNotice -> RestoreNoticeScreen(model)
    }
}
