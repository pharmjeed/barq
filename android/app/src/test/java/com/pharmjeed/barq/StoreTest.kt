package com.pharmjeed.barq

import com.pharmjeed.barq.store.AppSettings
import com.pharmjeed.barq.store.AppState
import com.pharmjeed.barq.store.Profile
import com.pharmjeed.barq.store.ProfileProgress
import com.pharmjeed.barq.store.StateStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** Spec §5: atomic write with a `.bak`, recovery main → bak → fresh (never silently deleting). */
class StoreTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private fun sample(levels: List<String>): AppState {
        val p = Profile(id = "p1", nickname = "سيف", ageBand = "5-6", character = "saif", createdAt = "2026-12-08T10:00:00Z")
        return AppState(
            settings = AppSettings(parentIntroDone = true, sessionLimitMin = 30, reduceMotion = true),
            profiles = listOf(p),
            activeProfileId = "p1",
            progress = mapOf(
                "p1" to ProfileProgress(
                    completedLevels = levels,
                    sparks = listOf("spark.J01G01"),
                    hints = mapOf("J01G01L02" to 2),
                    predictions = mapOf("J02G01L05" to "3"),
                    playMinutes = mapOf("2026-12-08" to 14),
                    playSeconds = mapOf("2026-12-08" to 845),
                    lastLevel = levels.lastOrNull(),
                ),
            ),
        )
    }

    @Test
    fun emptyFolderStartsCleanWithoutNotice() {
        val store = StateStore(tmp.newFolder("a"))
        val r = store.load()
        assertEquals(AppState(), r.state)
        assertFalse(r.restoredFromBackup)
        assertFalse(r.startedFresh)
    }

    @Test
    fun saveThenLoadRoundTrips() {
        val dir = tmp.newFolder("b")
        val s = sample(listOf("J01G01L01", "J01G01L02"))
        StateStore(dir).save(s)
        val r = StateStore(dir).load()
        assertEquals(s, r.state)
        assertFalse(r.restoredFromBackup)
        assertFalse(File(dir, "barq-state.json.tmp").exists())
        assertTrue(File(dir, StateStore.FILE_NAME).isFile)
    }

    @Test
    fun secondSaveKeepsThePreviousFileAsBackup() {
        val dir = tmp.newFolder("c")
        val store = StateStore(dir)
        val first = sample(listOf("J01G01L01"))
        val second = sample(listOf("J01G01L01", "J01G01L02"))
        store.save(first)
        store.save(second)
        assertEquals(second, store.load().state)
        val bak = StateStore.json.decodeFromString(AppState.serializer(), store.bakFile.readText(Charsets.UTF_8))
        assertEquals(first, bak)
    }

    @Test
    fun corruptMainIsRestoredFromBackupAndKept() {
        val dir = tmp.newFolder("d")
        val store = StateStore(dir)
        val first = sample(listOf("J01G01L01"))
        store.save(first)
        store.save(sample(listOf("J01G01L01", "J01G01L02")))
        store.mainFile.writeText("{\"schema\": 1, \"profiles\": [", Charsets.UTF_8) // torn write
        val r = StateStore(dir).load()
        assertTrue(r.restoredFromBackup)
        assertFalse(r.startedFresh)
        assertEquals(first, r.state)
        assertTrue("the unreadable file is kept aside", File(dir, "barq-state.json.corrupt").isFile)
        // the main file was repaired: the next load is clean
        val again = StateStore(dir).load()
        assertFalse(again.restoredFromBackup)
        assertEquals(first, again.state)
    }

    @Test
    fun bothFilesUnreadableStartsFreshWithNotice() {
        val dir = tmp.newFolder("e")
        val store = StateStore(dir)
        store.mainFile.writeText("not json", Charsets.UTF_8)
        store.bakFile.writeText("", Charsets.UTF_8)
        val r = store.load()
        assertTrue(r.startedFresh)
        assertFalse(r.restoredFromBackup)
        assertEquals(AppState(), r.state)
        assertTrue("never silently deleted", store.mainFile.isFile)
        assertTrue(File(dir, "barq-state.json.corrupt").isFile)
    }

    @Test
    fun deletingDataAlsoRemovesTheCorruptCopy() {
        val dir = tmp.newFolder("h")
        val store = StateStore(dir)
        store.mainFile.writeText("not json", Charsets.UTF_8)
        assertTrue(store.load().startedFresh)
        assertTrue(File(dir, "barq-state.json.corrupt").isFile)
        store.save(AppState())
        store.deleteLeftovers()
        assertFalse(File(dir, "barq-state.json.corrupt").exists())
        assertFalse(store.tmpFile.exists())
        assertEquals(AppState(), store.load().state)
    }

    @Test
    fun aCorruptMainNeverOverwritesAGoodBackup() {
        val dir = tmp.newFolder("f")
        val store = StateStore(dir)
        val good = sample(listOf("J01G01L01"))
        store.save(good)
        store.save(good)
        store.mainFile.writeText("garbage", Charsets.UTF_8)
        // saving again must not copy the garbage over the backup
        val newer = sample(listOf("J01G01L01", "J01G01L02", "J01G01L03"))
        store.save(newer)
        val bak = StateStore.json.decodeFromString(AppState.serializer(), store.bakFile.readText(Charsets.UTF_8))
        assertEquals(good, bak)
        assertEquals(newer, store.load().state)
    }

    @Test
    fun unknownKeysAndMissingFieldsAreTolerated() {
        val dir = tmp.newFolder("g")
        val store = StateStore(dir)
        store.mainFile.writeText(
            """{"schema":1,"future":true,"settings":{"voiceOn":false,"newSetting":3},
               "profiles":[{"id":"x","nickname":"ليلى"}],"activeProfileId":"x",
               "progress":{"x":{"completedLevels":["J01G01L01"],"extra":[1,2]}}}""",
            Charsets.UTF_8,
        )
        val r = store.load()
        assertFalse(r.restoredFromBackup)
        assertFalse(r.state.settings.voiceOn)
        assertEquals(20, r.state.settings.sessionLimitMin)
        assertEquals("ليلى", r.state.activeProfile?.nickname)
        assertEquals(listOf("J01G01L01"), r.state.progressOf("x").completedLevels)
    }

    @Test
    fun storeCodeHasNoAndroidDependency() {
        val candidates = listOf("src/main/java/com/pharmjeed/barq/store", "app/src/main/java/com/pharmjeed/barq/store")
        val dir = candidates.map { File(it) }.firstOrNull { it.isDirectory } ?: return
        val files = dir.listFiles { f -> f.name.endsWith(".kt") }.orEmpty()
        assertTrue(files.isNotEmpty())
        for (f in files) {
            assertFalse("${f.name} imports android.*", f.readText(Charsets.UTF_8).contains("import android."))
        }
    }
}
