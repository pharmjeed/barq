package com.pharmjeed.barq

import com.pharmjeed.barq.progress.CatalogGame
import com.pharmjeed.barq.progress.CatalogJourney
import com.pharmjeed.barq.progress.GameState
import com.pharmjeed.barq.progress.JourneyState
import com.pharmjeed.barq.progress.LevelState
import com.pharmjeed.barq.progress.Progress
import com.pharmjeed.barq.progress.ProgressCatalog
import com.pharmjeed.barq.session.SessionClock
import com.pharmjeed.barq.session.SessionStatus
import com.pharmjeed.barq.store.AppState
import com.pharmjeed.barq.store.Profile
import com.pharmjeed.barq.store.ProfileProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Spec §4 progress rules (+ the session clock of §6). */
class ProgressTest {
    private val journeyIds = (1..14).map { "J${TestFiles.two(it)}" }

    private val catalog = ProgressCatalog(
        allJourneyIds = journeyIds,
        journeys = journeyIds.map { j ->
            CatalogJourney(j, (1..5).map { g ->
                val gid = "${j}G${TestFiles.two(g)}"
                CatalogGame(gid, (1..5).map { l -> "${gid}L${TestFiles.two(l)}" })
            })
        },
    )

    private fun levels(gameId: String): List<String> = (1..5).map { "${gameId}L${TestFiles.two(it)}" }

    private fun games(journeyId: String): List<String> = (1..5).map { "${journeyId}G${TestFiles.two(it)}" }

    /** Completes every level of a game in order, returning the progress and the last grants. */
    private fun completeGame(p0: ProfileProgress, gameId: String): Pair<ProfileProgress, com.pharmjeed.barq.progress.Grants> {
        var p = p0
        var last = com.pharmjeed.barq.progress.Grants.NONE
        for (l in levels(gameId)) {
            val r = Progress.completeLevel(catalog, p, l)
            p = r.first
            last = r.second
        }
        return Pair(p, last)
    }

    private fun completeJourney(p0: ProfileProgress, journeyId: String): ProfileProgress {
        var p = p0
        for (g in games(journeyId)) p = completeGame(p, g).first
        return p
    }

    @Test
    fun onlyTheFirstJourneyIsAvailableAtStart() {
        val p = ProfileProgress()
        assertTrue(Progress.isJourneyAvailable(catalog, p, "J01", false))
        assertFalse(Progress.isJourneyAvailable(catalog, p, "J02", false))
        assertEquals(JourneyState.AVAILABLE, Progress.journeyState(catalog, p, "J01", false))
        assertEquals(JourneyState.LOCKED, Progress.journeyState(catalog, p, "J14", false))
        assertFalse(Progress.isJourneyAvailable(catalog, p, "J99", false))
    }

    @Test
    fun exploreModeOpensEveryJourney() {
        val p = ProfileProgress()
        for (j in journeyIds) assertTrue(Progress.isJourneyAvailable(catalog, p, j, true))
        assertEquals(LevelState.AVAILABLE, Progress.levelState(catalog, p, "J09G03L01", true))
        assertEquals(LevelState.LOCKED, Progress.levelState(catalog, p, "J09G03L02", true))
    }

    @Test
    fun levelsOpenOneAfterAnotherAndStayReplayable() {
        var p = ProfileProgress()
        assertEquals(LevelState.AVAILABLE, Progress.levelState(catalog, p, "J01G01L01", false))
        assertEquals(LevelState.LOCKED, Progress.levelState(catalog, p, "J01G01L02", false))
        // every game of an available journey is open
        assertEquals(LevelState.AVAILABLE, Progress.levelState(catalog, p, "J01G05L01", false))
        p = Progress.completeLevel(catalog, p, "J01G01L01").first
        assertEquals(LevelState.COMPLETED, Progress.levelState(catalog, p, "J01G01L01", false))
        assertEquals(LevelState.AVAILABLE, Progress.levelState(catalog, p, "J01G01L02", false))
        assertEquals(JourneyState.IN_PROGRESS, Progress.journeyState(catalog, p, "J01", false))
        assertEquals(GameState.IN_PROGRESS, Progress.gameState(catalog, p, "J01G01"))
        assertEquals(GameState.NEW, Progress.gameState(catalog, p, "J01G02"))
        assertEquals("J01G01L01", p.lastLevel)
    }

    @Test
    fun sparkIsGrantedOnceWhenAllFiveLevelsAreDone() {
        var p = ProfileProgress()
        for (l in levels("J01G01").take(4)) {
            val r = Progress.completeLevel(catalog, p, l)
            p = r.first
            assertNull(r.second.spark)
            assertTrue(r.second.firstCompletion)
        }
        val r5 = Progress.completeLevel(catalog, p, "J01G01L05")
        p = r5.first
        assertEquals("spark.J01G01", r5.second.spark)
        assertEquals(GameState.COMPLETED, Progress.gameState(catalog, p, "J01G01"))
        // replaying never grants anything again
        val again = Progress.completeLevel(catalog, p, "J01G01L03")
        assertFalse(again.second.firstCompletion)
        assertNull(again.second.spark)
        assertNull(again.second.fragment)
        assertEquals(1, again.first.sparks.size)
        assertEquals(p.completedLevels.size, again.first.completedLevels.size)
    }

    @Test
    fun sparkNeedsEveryLevelNotJustFive() {
        var p = ProfileProgress()
        // levels completed out of order (explore) still need all five
        for (l in listOf("J01G01L05", "J01G01L04", "J01G01L03", "J01G01L02")) p = Progress.completeLevel(catalog, p, l).first
        assertTrue(p.sparks.isEmpty())
        val r = Progress.completeLevel(catalog, p, "J01G01L01")
        assertEquals("spark.J01G01", r.second.spark)
    }

    @Test
    fun fragmentAfterFiveSparksOpensTheNextJourney() {
        var p = ProfileProgress()
        for (g in games("J01").take(4)) {
            val r = completeGame(p, g)
            p = r.first
            assertNull(r.second.fragment)
        }
        assertFalse(Progress.isJourneyAvailable(catalog, p, "J02", false))
        val r = completeGame(p, "J01G05")
        p = r.first
        assertEquals("fragment.J01", r.second.fragment)
        assertFalse(r.second.finaleUnlocked)
        assertEquals(JourneyState.COMPLETED, Progress.journeyState(catalog, p, "J01", false))
        assertTrue(Progress.isJourneyAvailable(catalog, p, "J02", false))
        assertEquals(JourneyState.AVAILABLE, Progress.journeyState(catalog, p, "J02", false))
        assertFalse(Progress.isJourneyAvailable(catalog, p, "J03", false))
        assertEquals(listOf("fragment.J01"), p.fragments)
        assertEquals(5, p.sparks.size)
    }

    @Test
    fun finaleOnlyAfterAllFourteenFragments() {
        var p = ProfileProgress()
        for (j in journeyIds.take(13)) p = completeJourney(p, j)
        assertEquals(13, p.fragments.size)
        assertFalse("13 fragments → no finale", Progress.finaleAvailable(catalog, p))
        for (g in games("J14").take(4)) p = completeGame(p, g).first
        val last = completeGame(p, "J14G05")
        p = last.first
        assertEquals("fragment.J14", last.second.fragment)
        assertTrue(last.second.finaleUnlocked)
        assertTrue(Progress.finaleAvailable(catalog, p))
        assertEquals(14, p.fragments.size)
        assertEquals(70, p.sparks.size)
        assertEquals(350, p.completedLevels.size)
        // replay after the finale grants nothing
        val again = Progress.completeLevel(catalog, p, "J14G05L05")
        assertFalse(again.second.finaleUnlocked)
        assertNull(again.second.fragment)
    }

    @Test
    fun sparksAndFragmentsAreSetsNotCounters() {
        var p = completeJourney(ProfileProgress(), "J01")
        p = completeJourney(p, "J01")
        assertEquals(p.sparks.size, p.sparks.toSet().size)
        assertEquals(p.fragments.size, p.fragments.toSet().size)
        assertEquals(25, p.completedLevels.size)
    }

    @Test
    fun profilesAreIndependent() {
        val saif = Profile(id = "a", nickname = "سيف")
        val layla = Profile(id = "b", nickname = "ليلى")
        var s = AppState().withProfile(saif).withProfile(layla).copy(activeProfileId = "a")
        s = s.withProgress("a") { Progress.completeLevel(catalog, it, "J01G01L01").first }
        assertEquals(listOf("J01G01L01"), s.progressOf("a").completedLevels)
        assertTrue(s.progressOf("b").completedLevels.isEmpty())
        val removed = s.withoutProfile("a")
        assertEquals(listOf("b"), removed.profiles.map { it.id })
        assertEquals("b", removed.activeProfileId)
        assertTrue(removed.progressOf("a").completedLevels.isEmpty())
        assertFalse(removed.progress.containsKey("a"))
    }

    @Test
    fun sessionClockWarnsTwoMinutesBeforeTheLimit() {
        val c = SessionClock(20)
        assertEquals(SessionStatus.OK, c.status(0))
        assertEquals(SessionStatus.OK, c.status(20 * 60 - 121))
        assertEquals(SessionStatus.WARNING, c.status(20 * 60 - 120))
        assertEquals(SessionStatus.WARNING, c.status(20 * 60 - 1))
        assertEquals(SessionStatus.OVER, c.status(20 * 60))
        val extended = SessionClock(20, SessionClock.EXTENSION_MINUTES)
        assertEquals(SessionStatus.OK, extended.status(20 * 60))
        assertEquals(SessionStatus.OVER, extended.status(30 * 60))
        assertEquals(listOf(10, 15, 20, 30, 45), SessionClock.LIMIT_CHOICES)
    }
}
