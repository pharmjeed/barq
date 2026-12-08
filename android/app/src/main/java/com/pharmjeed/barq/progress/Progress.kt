package com.pharmjeed.barq.progress

import com.pharmjeed.barq.content.Content
import com.pharmjeed.barq.store.ProfileProgress

// Progress rules of spec §4 — pure logic, unit-tested. Sparks and fragments are sets of ids, never counters.

data class CatalogGame(val id: String, val levelIds: List<String>)

data class CatalogJourney(val id: String, val games: List<CatalogGame>)

/**
 * The shape progress needs: [allJourneyIds] is the story order of index.json (all 14, even when a journey file is
 * missing); [journeys] are the loaded journeys with their games and levels.
 */
class ProgressCatalog(val allJourneyIds: List<String>, val journeys: List<CatalogJourney>) {
    private val levelToGame: Map<String, CatalogGame> =
        journeys.flatMap { j -> j.games.flatMap { g -> g.levelIds.map { it to g } } }.toMap()
    private val gameToJourney: Map<String, CatalogJourney> =
        journeys.flatMap { j -> j.games.map { it.id to j } }.toMap()
    private val journeyMap: Map<String, CatalogJourney> = journeys.associateBy { it.id }
    private val gameMap: Map<String, CatalogGame> = journeys.flatMap { it.games }.associateBy { it.id }

    fun gameOfLevel(levelId: String): CatalogGame? = levelToGame[levelId]
    fun journeyOfGame(gameId: String): CatalogJourney? = gameToJourney[gameId]
    fun journey(id: String): CatalogJourney? = journeyMap[id]
    fun game(id: String): CatalogGame? = gameMap[id]

    companion object {
        fun from(content: Content): ProgressCatalog = ProgressCatalog(
            allJourneyIds = content.journeyOrder,
            journeys = content.journeys.map { jf ->
                CatalogJourney(jf.journey.id, jf.games.map { g -> CatalogGame(g.id, g.levels.map { it.id }) })
            },
        )
    }
}

enum class JourneyState { LOCKED, AVAILABLE, IN_PROGRESS, COMPLETED }

enum class GameState { NEW, IN_PROGRESS, COMPLETED }

enum class LevelState { LOCKED, AVAILABLE, COMPLETED }

/** What completing a level granted (each at most once, ever). */
data class Grants(
    val firstCompletion: Boolean,
    val spark: String?,
    val fragment: String?,
    /** the 14th fragment was just earned: the finale becomes available */
    val finaleUnlocked: Boolean,
) {
    companion object {
        val NONE = Grants(firstCompletion = false, spark = null, fragment = null, finaleUnlocked = false)
    }
}

object Progress {
    fun sparkId(gameId: String): String = "spark.$gameId"

    fun fragmentId(journeyId: String): String = "fragment.$journeyId"

    /** J01 is available; Jn+1 when Jn's fragment exists; explore mode opens every journey. */
    fun isJourneyAvailable(cat: ProgressCatalog, p: ProfileProgress, journeyId: String, explore: Boolean): Boolean {
        val idx = cat.allJourneyIds.indexOf(journeyId)
        if (idx < 0) return false
        if (explore || idx == 0) return true
        return fragmentId(cat.allJourneyIds[idx - 1]) in p.fragments
    }

    fun journeyState(cat: ProgressCatalog, p: ProfileProgress, journeyId: String, explore: Boolean): JourneyState {
        if (fragmentId(journeyId) in p.fragments) return JourneyState.COMPLETED
        if (!isJourneyAvailable(cat, p, journeyId, explore)) return JourneyState.LOCKED
        val j = cat.journey(journeyId)
        val any = j != null && j.games.any { g -> g.levelIds.any { it in p.completedLevels } }
        return if (any) JourneyState.IN_PROGRESS else JourneyState.AVAILABLE
    }

    fun gameState(cat: ProgressCatalog, p: ProfileProgress, gameId: String): GameState {
        if (sparkId(gameId) in p.sparks) return GameState.COMPLETED
        val g = cat.game(gameId) ?: return GameState.NEW
        return if (g.levelIds.any { it in p.completedLevels }) GameState.IN_PROGRESS else GameState.NEW
    }

    /** Level n+1 opens after level n is completed; completed levels stay replayable. */
    fun levelState(cat: ProgressCatalog, p: ProfileProgress, levelId: String, explore: Boolean): LevelState {
        if (levelId in p.completedLevels) return LevelState.COMPLETED
        val g = cat.gameOfLevel(levelId) ?: return LevelState.LOCKED
        val j = cat.journeyOfGame(g.id) ?: return LevelState.LOCKED
        if (!isJourneyAvailable(cat, p, j.id, explore)) return LevelState.LOCKED
        val idx = g.levelIds.indexOf(levelId)
        if (idx <= 0) return LevelState.AVAILABLE
        return if (g.levelIds[idx - 1] in p.completedLevels) LevelState.AVAILABLE else LevelState.LOCKED
    }

    fun finaleAvailable(cat: ProgressCatalog, p: ProfileProgress): Boolean =
        cat.allJourneyIds.isNotEmpty() && cat.allJourneyIds.all { fragmentId(it) in p.fragments }

    /**
     * Marks [levelId] completed and grants the game's spark (levels 1..5 all completed) and the journey's fragment
     * (all its sparks) — each only once. Replaying never grants anything again.
     */
    fun completeLevel(cat: ProgressCatalog, p: ProfileProgress, levelId: String): Pair<ProfileProgress, Grants> {
        val first = levelId !in p.completedLevels
        val completed = if (first) p.completedLevels + levelId else p.completedLevels
        var sparks = p.sparks
        var fragments = p.fragments
        var spark: String? = null
        var fragment: String? = null
        val game = cat.gameOfLevel(levelId)
        if (game != null) {
            val sid = sparkId(game.id)
            if (sid !in sparks && game.levelIds.isNotEmpty() && game.levelIds.all { it in completed }) {
                sparks = sparks + sid
                spark = sid
            }
            val journey = cat.journeyOfGame(game.id)
            if (journey != null) {
                val fid = fragmentId(journey.id)
                if (fid !in fragments && journey.games.isNotEmpty() && journey.games.all { sparkId(it.id) in sparks }) {
                    fragments = fragments + fid
                    fragment = fid
                }
            }
        }
        val updated = p.copy(completedLevels = completed, sparks = sparks, fragments = fragments, lastLevel = levelId)
        val finale = fragment != null && finaleAvailable(cat, updated)
        return Pair(updated, Grants(first, spark, fragment, finale))
    }

    /** Number of completed levels per game id (for the parent dashboard: «مارس … في N أنشطة»). */
    fun completedInGame(cat: ProgressCatalog, p: ProfileProgress, gameId: String): Int =
        cat.game(gameId)?.levelIds?.count { it in p.completedLevels } ?: 0
}
