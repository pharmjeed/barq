package com.pharmjeed.barq

import android.net.Uri

/** Every screen of spec §6 (a small back-stack router lives in AppModel). */
sealed class Screen {
    data object Splash : Screen()
    data object ParentIntro : Screen()
    data class Gate(val target: GateTarget) : Screen()
    data object Profiles : Screen()
    data class ProfileEdit(val profileId: String?) : Screen()
    data class CharacterChoice(val profileId: String) : Screen()
    data object Intro : Screen()
    data object WorldMap : Screen()
    data class JourneyS(val id: String) : Screen()
    data class GameS(val id: String) : Screen()
    data class LevelS(val id: String, val showSuccess: Boolean = false) : Screen()
    data class SparkS(val gameId: String) : Screen()
    data class FragmentS(val journeyId: String) : Screen()
    data object BarqBoardS : Screen()
    data object Finale : Screen()
    data object Friends : Screen()
    data object Goodbye : Screen()
    data class Parent(val section: ParentSection) : Screen()
    data object RestoreNotice : Screen()
}

/** What happens after the parent gate is passed. */
enum class GateTarget { FIRST_RUN, PARENT, ADD_PROFILE, EXTEND }

enum class ParentSection { DASHBOARD, SETTINGS, PROFILES, ACTIVITIES, PRIVACY, ABOUT, HELP }

/** Why the restore notice (S31) is shown. */
enum class RestoreKind { RESTORED_FROM_BACKUP, STARTED_FRESH }

/** True for screens that count as child play time (the parent area and onboarding do not). */
fun Screen.isChildScreen(): Boolean = when (this) {
    is Screen.Intro, is Screen.WorldMap, is Screen.JourneyS, is Screen.GameS, is Screen.LevelS,
    is Screen.SparkS, is Screen.FragmentS, is Screen.BarqBoardS, is Screen.Finale, is Screen.Friends,
    is Screen.CharacterChoice -> true
    else -> false
}

/** CI route request: `barq://open?route=<name>&arg=<value>&demo=1` (spec §9). */
data class RouteRequest(val route: String, val arg: String?, val demo: Boolean) {
    companion object {
        fun from(uri: Uri?): RouteRequest? {
            if (uri == null || uri.scheme != "barq") return null
            // an opaque URI (barq:x) has no query: getQueryParameter would throw
            if (!uri.isHierarchical || uri.host != "open") return null
            return try {
                val route = uri.getQueryParameter("route")
                if (route.isNullOrBlank()) return null
                val arg = uri.getQueryParameter("arg")?.takeIf { it.isNotBlank() }
                val d = uri.getQueryParameter("demo")
                RouteRequest(route, arg, d == "1" || d == "true")
            } catch (e: Exception) {
                null
            }
        }
    }
}
