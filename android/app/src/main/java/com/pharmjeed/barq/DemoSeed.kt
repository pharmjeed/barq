package com.pharmjeed.barq

import com.pharmjeed.barq.session.SessionClock
import com.pharmjeed.barq.store.AppSettings
import com.pharmjeed.barq.store.AppState
import com.pharmjeed.barq.store.Profile
import com.pharmjeed.barq.store.ProfileProgress

/**
 * `demo` seeding for CI screenshots (spec §9): a profile «سيف» with J01 complete and J02 in progress
 * (J02G01 L01–L03 done). Written to a separate demo folder, never over the real saved state.
 */
object DemoSeed {
    const val PROFILE_ID = "demo-saif"

    fun state(): AppState {
        val levels = ArrayList<String>()
        for (g in 1..5) {
            for (l in 1..5) levels.add("J01G0${g}L0$l")
        }
        levels.add("J02G01L01")
        levels.add("J02G01L02")
        levels.add("J02G01L03")
        val today = SessionClock.todayKey()
        val progress = ProfileProgress(
            completedLevels = levels,
            sparks = (1..5).map { "spark.J01G0$it" },
            fragments = listOf("fragment.J01"),
            introSeen = true,
            hints = mapOf("J01G02L03" to 2, "J02G01L02" to 1),
            storiesSeen = listOf("J01"),
            playMinutes = mapOf(today to 7),
            playSeconds = mapOf(today to 7 * 60),
            lastLevel = "J02G01L03",
        )
        val profile = Profile(
            id = PROFILE_ID,
            nickname = "سيف",
            ageBand = "5-6",
            character = "saif",
            createdAt = "2026-12-08T09:00:00Z",
        )
        return AppState(
            settings = AppSettings(parentIntroDone = true),
            profiles = listOf(profile),
            activeProfileId = PROFILE_ID,
            progress = mapOf(PROFILE_ID to progress),
        )
    }
}
