package com.pharmjeed.barq.store

import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * The single local state file (spec §5) in [dir] (Android: filesDir). No android.* types: unit-tested on the JVM.
 *
 * Write: `barq-state.json.tmp` is written and fsynced, the current main file is kept as `barq-state.json.bak`,
 * then tmp is renamed over the main file (atomic move).
 * Load: main → if unreadable `.bak` (restoredFromBackup) → if both fail, a fresh state (startedFresh) and the
 * unreadable files are kept as `.corrupt` copies — never silently deleted.
 */
class StateStore(private val dir: File) {
    val mainFile = File(dir, FILE_NAME)
    val tmpFile = File(dir, "$FILE_NAME.tmp")
    val bakFile = File(dir, "$FILE_NAME.bak")
    private val corruptFile = File(dir, "$FILE_NAME.corrupt")

    data class LoadResult(
        val state: AppState,
        /** the main file was unreadable and the backup was used — show the parent the restore notice (S31) */
        val restoredFromBackup: Boolean,
        /** both files were unreadable: started fresh — show the notice too */
        val startedFresh: Boolean,
    )

    @Synchronized
    fun load(): LoadResult {
        val mainExists = mainFile.exists()
        val bakExists = bakFile.exists()
        val fromMain = read(mainFile)
        if (fromMain != null) return LoadResult(fromMain, restoredFromBackup = false, startedFresh = false)
        val fromBak = read(bakFile)
        if (fromBak != null) {
            if (mainExists) keepCorruptCopy(mainFile)
            try {
                writeMain(fromBak, keepBackup = false)
            } catch (e: Exception) {
                // the restored state stays in memory; the next save tries again
            }
            return LoadResult(fromBak, restoredFromBackup = true, startedFresh = false)
        }
        if (!mainExists && !bakExists) return LoadResult(AppState(), restoredFromBackup = false, startedFresh = false)
        if (mainExists) keepCorruptCopy(mainFile) else if (bakExists) keepCorruptCopy(bakFile)
        return LoadResult(AppState(), restoredFromBackup = false, startedFresh = true)
    }

    @Synchronized
    fun save(state: AppState) {
        writeMain(state, keepBackup = true)
    }

    private fun writeMain(state: AppState, keepBackup: Boolean) {
        if (!dir.exists()) dir.mkdirs()
        val bytes = json.encodeToString(AppState.serializer(), state).toByteArray(Charsets.UTF_8)
        FileOutputStream(tmpFile).use { out ->
            out.write(bytes)
            out.flush()
            out.fd.sync()
        }
        if (keepBackup && mainFile.exists() && read(mainFile) != null) {
            Files.copy(mainFile.toPath(), bakFile.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
        try {
            Files.move(
                tmpFile.toPath(),
                mainFile.toPath(),
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING,
            )
        } catch (e: Exception) {
            Files.move(tmpFile.toPath(), mainFile.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    /**
     * Deletes the side files that may still hold children's data (the `.corrupt` copy and a stray `.tmp`). Called
     * after a parent deletes a child or all data, once the main file and `.bak` were rewritten.
     */
    @Synchronized
    fun deleteLeftovers() {
        for (f in listOf(corruptFile, tmpFile)) {
            try {
                if (f.exists()) f.delete()
            } catch (e: Exception) {
                // nothing else to do
            }
        }
    }

    private fun keepCorruptCopy(f: File) {
        try {
            Files.copy(f.toPath(), corruptFile.toPath(), StandardCopyOption.REPLACE_EXISTING)
        } catch (e: Exception) {
            // nothing else to do: the original file is left untouched
        }
    }

    private fun read(f: File): AppState? {
        if (!f.isFile) return null
        return try {
            val text = f.readText(Charsets.UTF_8)
            if (text.isBlank()) null else json.decodeFromString(AppState.serializer(), text)
        } catch (e: Exception) {
            null
        }
    }

    companion object {
        const val FILE_NAME = "barq-state.json"

        val json: Json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
            coerceInputValues = true
        }
    }
}
