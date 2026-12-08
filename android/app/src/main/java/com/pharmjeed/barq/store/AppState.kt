package com.pharmjeed.barq.store

import kotlinx.serialization.Serializable

// The saved file `barq-state.json` (spec §5). Pure Kotlin: no android.* types, so it runs in JVM unit tests.

@Serializable
data class AppSettings(
    val parentIntroDone: Boolean = false,
    val sessionLimitMin: Int = 20,
    val voiceOn: Boolean = true,
    val soundsOn: Boolean = true,
    val reduceMotion: Boolean = false,
    val exploreMode: Boolean = false,
)

@Serializable
data class Profile(
    val id: String = "",
    val nickname: String = "",
    val ageBand: String = "5-6",
    val character: String? = null,
    val createdAt: String = "",
)

@Serializable
data class ProfileProgress(
    val completedLevels: List<String> = emptyList(),
    val sparks: List<String> = emptyList(),
    val fragments: List<String> = emptyList(),
    val finaleSeen: Boolean = false,
    val introSeen: Boolean = false,
    val hints: Map<String, Int> = emptyMap(),
    val predictions: Map<String, String> = emptyMap(),
    val storiesSeen: List<String> = emptyList(),
    /** whole minutes per day (yyyy-MM-dd), derived from playSeconds */
    val playMinutes: Map<String, Int> = emptyMap(),
    /** foreground play seconds per day — the source of playMinutes */
    val playSeconds: Map<String, Int> = emptyMap(),
    /** minutes a parent added after the daily limit, per day */
    val extraMinutes: Map<String, Int> = emptyMap(),
    val lastLevel: String? = null,
)

@Serializable
data class AppState(
    val schema: Int = 1,
    val settings: AppSettings = AppSettings(),
    val profiles: List<Profile> = emptyList(),
    val activeProfileId: String? = null,
    val progress: Map<String, ProfileProgress> = emptyMap(),
) {
    fun progressOf(profileId: String?): ProfileProgress =
        if (profileId == null) ProfileProgress() else progress[profileId] ?: ProfileProgress()

    val activeProfile: Profile? get() = profiles.firstOrNull { it.id == activeProfileId }

    /** Returns a copy where only [profileId]'s progress changed (profiles never share progress). */
    fun withProgress(profileId: String, transform: (ProfileProgress) -> ProfileProgress): AppState {
        val updated = transform(progressOf(profileId))
        return copy(progress = progress + (profileId to updated))
    }

    fun withProfile(profile: Profile): AppState {
        val exists = profiles.any { it.id == profile.id }
        val list = if (exists) profiles.map { if (it.id == profile.id) profile else it } else profiles + profile
        return copy(profiles = list)
    }

    /** Deletes one child: profile + its progress only. */
    fun withoutProfile(profileId: String): AppState {
        val list = profiles.filter { it.id != profileId }
        val active = if (activeProfileId == profileId) list.firstOrNull()?.id else activeProfileId
        return copy(profiles = list, progress = progress - profileId, activeProfileId = active)
    }
}
