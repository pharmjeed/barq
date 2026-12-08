package com.pharmjeed.barq

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.pharmjeed.barq.audio.Speech
import com.pharmjeed.barq.audio.Tones
import com.pharmjeed.barq.audio.UiTone
import com.pharmjeed.barq.content.Content
import com.pharmjeed.barq.content.ContentLoader
import com.pharmjeed.barq.content.Level
import com.pharmjeed.barq.content.Sound
import com.pharmjeed.barq.progress.Grants
import com.pharmjeed.barq.progress.LevelState
import com.pharmjeed.barq.progress.Progress
import com.pharmjeed.barq.progress.ProgressCatalog
import com.pharmjeed.barq.session.SessionClock
import com.pharmjeed.barq.session.SessionStatus
import com.pharmjeed.barq.store.AppSettings
import com.pharmjeed.barq.store.AppState
import com.pharmjeed.barq.store.Profile
import com.pharmjeed.barq.store.ProfileProgress
import com.pharmjeed.barq.store.StateStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.util.UUID
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Every save of the process runs here, in the order it was asked for, on one background thread: no disk work on the
 * main thread, and two saves never overlap (even across activity instances).
 */
private val saveExecutor: ExecutorService = Executors.newSingleThreadExecutor { r ->
    Thread(r, "barq-save").apply { isDaemon = true }
}

/** App state holder + router. Lives as long as the activity. */
class AppModel(private val context: Context) {
    var content by mutableStateOf<Content?>(null)
        private set
    var catalog: ProgressCatalog = ProgressCatalog(emptyList(), emptyList())
        private set
    var bootFailed by mutableStateOf(false)
        private set
    var state by mutableStateOf(AppState())
        private set
    var demo by mutableStateOf(false)
        private set
    var restoreKind by mutableStateOf<RestoreKind?>(null)
        private set

    val stack = mutableStateListOf<Screen>(Screen.Splash)
    val speech = Speech(context)
    val tones = Tones()

    /** Set by the activity (onResume / onPause): only foreground time counts. */
    var foreground = false

    private var store: StateStore? = null
    private var booted = false
    private var pendingRoute: RouteRequest? = null
    private var pendingSeconds = 0
    private var warnedFor: String? = null

    val current: Screen get() = stack.lastOrNull() ?: Screen.Splash
    val settings: AppSettings get() = state.settings
    val activeProfile: Profile? get() = state.activeProfile
    val progress: ProfileProgress get() = state.progressOf(state.activeProfileId)

    private class BootData(val content: Content?, val store: StateStore, val load: StateStore.LoadResult?)

    // ------------------------------------------------------------------------------------------- boot
    suspend fun boot(routeRequest: RouteRequest?) {
        if (booted) return
        booted = true
        // CI routes exist only in the CI screenshot build (BuildConfig.CI_ROUTES); everything else starts normally
        val request = if (BuildConfig.CI_ROUTES) routeRequest else null
        val demoMode = request?.demo == true
        val data = withContext(Dispatchers.IO) {
            val c = try {
                ContentLoader.load { path -> readAsset("content/$path") }
            } catch (e: Exception) {
                null
            }
            val st = StateStore(storeDir(demoMode))
            val loaded = if (demoMode) null else st.load()
            BootData(c, st, loaded)
        }
        val c = data.content
        if (c == null) {
            bootFailed = true
            return
        }
        content = c
        catalog = ProgressCatalog.from(c)
        store = data.store
        demo = demoMode
        if (demoMode) {
            state = DemoSeed.state()
            persist()
        } else {
            val lr = data.load
            if (lr != null) {
                state = lr.state
                restoreKind = when {
                    lr.restoredFromBackup -> RestoreKind.RESTORED_FROM_BACKUP
                    lr.startedFresh -> RestoreKind.STARTED_FRESH
                    else -> null
                }
            }
        }
        val queued = pendingRoute
        pendingRoute = null
        if (queued != null) {
            openRoute(queued.route, queued.arg)
        } else if (request != null) {
            openRoute(request.route, request.arg)
        } else {
            delay(1100)
            goHome()
        }
    }

    private fun storeDir(demoMode: Boolean): File =
        if (demoMode) File(context.filesDir, "demo") else context.filesDir

    private fun readAsset(path: String): String? = try {
        context.assets.open(path).bufferedReader(Charsets.UTF_8).use { it.readText() }
    } catch (e: Exception) {
        null
    }

    /** A link received while running (onNewIntent). */
    fun openLink(uri: Uri) {
        if (!BuildConfig.CI_ROUTES) return
        val r = RouteRequest.from(uri) ?: return
        if (content == null) {
            pendingRoute = r
            return
        }
        if (r.demo && !demo) {
            demo = true
            store = StateStore(storeDir(true))
            state = DemoSeed.state()
            persist()
        }
        openRoute(r.route, r.arg)
    }

    // ------------------------------------------------------------------------------------------- navigation
    fun push(s: Screen) {
        stack.add(s)
    }

    fun pop() {
        if (stack.size > 1) stack.removeAt(stack.lastIndex)
    }

    fun replaceTop(s: Screen) {
        if (stack.isEmpty()) stack.add(s) else stack[stack.lastIndex] = s
    }

    fun resetTo(vararg screens: Screen) {
        stack.clear()
        stack.addAll(screens)
        if (stack.isEmpty()) stack.add(Screen.WorldMap)
    }

    /** Pops until a screen matching [predicate] is on top; resets to [fallback] when none is found. */
    fun popTo(fallback: List<Screen>, predicate: (Screen) -> Boolean) {
        val idx = stack.indexOfLast(predicate)
        if (idx < 0) {
            resetTo(*fallback.toTypedArray())
            return
        }
        while (stack.size > idx + 1) stack.removeAt(stack.lastIndex)
    }

    fun back() {
        when (current) {
            is Screen.Goodbye, is Screen.Splash -> Unit
            else -> pop()
        }
    }

    /** The first screen after the splash (spec §6 flow). */
    fun goHome() {
        val s = state
        val profile = s.activeProfile
        when {
            restoreKind != null -> resetTo(Screen.RestoreNotice)
            !s.settings.parentIntroDone -> resetTo(Screen.ParentIntro)
            profile == null -> resetTo(Screen.Profiles)
            sessionOver() -> resetTo(Screen.Goodbye)
            profile.character == null -> resetTo(Screen.CharacterChoice(profile.id))
            !s.progressOf(profile.id).introSeen -> resetTo(Screen.Intro)
            else -> resetTo(Screen.WorldMap)
        }
    }

    fun dismissRestoreNotice() {
        restoreKind = null
        goHome()
    }

    fun journeyStack(journeyId: String): List<Screen> = listOf(Screen.WorldMap, Screen.JourneyS(journeyId))

    fun gameStack(gameId: String): List<Screen> {
        val jid = content?.journeyOfGame(gameId)?.id ?: gameId.take(3)
        return journeyStack(jid) + Screen.GameS(gameId)
    }

    fun levelStack(levelId: String, showSuccess: Boolean = false): List<Screen> {
        val gid = content?.gameOfLevel(levelId)?.id ?: levelId.take(6)
        return gameStack(gid) + Screen.LevelS(levelId, showSuccess)
    }

    /** CI routes of spec §9. */
    fun openRoute(route: String, arg: String?) {
        when (route) {
            "parentIntro" -> resetTo(Screen.ParentIntro)
            "gate" -> resetTo(Screen.WorldMap, Screen.Gate(GateTarget.PARENT))
            "profiles" -> resetTo(Screen.Profiles)
            "character" -> resetTo(Screen.CharacterChoice(state.activeProfileId ?: ""))
            "intro" -> resetTo(Screen.Intro)
            "map" -> resetTo(Screen.WorldMap)
            "journey" -> resetTo(*journeyStack(arg ?: "J02").toTypedArray())
            "game" -> resetTo(*gameStack(arg ?: "J02G01").toTypedArray())
            "level" -> resetTo(*levelStack(arg ?: "J02G01L04").toTypedArray())
            "success" -> resetTo(*levelStack(arg ?: "J02G01L03", showSuccess = true).toTypedArray())
            "spark" -> resetTo(Screen.WorldMap, Screen.SparkS(arg ?: "J02G01"))
            "fragment" -> resetTo(Screen.WorldMap, Screen.FragmentS(arg ?: "J01"))
            "board" -> resetTo(Screen.WorldMap, Screen.BarqBoardS)
            "finale" -> resetTo(Screen.WorldMap, Screen.Finale)
            "friends" -> resetTo(Screen.WorldMap, Screen.Friends)
            "goodbye" -> resetTo(Screen.Goodbye)
            "parent" -> resetTo(Screen.WorldMap, Screen.Parent(ParentSection.DASHBOARD))
            "settings" -> resetTo(Screen.WorldMap, Screen.Parent(ParentSection.SETTINGS))
            "privacy" -> resetTo(Screen.WorldMap, Screen.Parent(ParentSection.PRIVACY))
            "activities" -> resetTo(Screen.WorldMap, Screen.Parent(ParentSection.ACTIVITIES))
            "parentProfiles" -> resetTo(Screen.WorldMap, Screen.Parent(ParentSection.PROFILES))
            "about" -> resetTo(Screen.WorldMap, Screen.Parent(ParentSection.ABOUT))
            "help" -> resetTo(Screen.WorldMap, Screen.Parent(ParentSection.HELP))
            "restore" -> resetTo(Screen.RestoreNotice)
            else -> goHome()
        }
    }

    // ------------------------------------------------------------------------------------------- persistence
    /** Saves the current state in the background (saves keep their order); with [wait] it returns once written. */
    fun persist(wait: Boolean = false) {
        val st = store ?: return
        val snapshot = state
        runOnSaver(wait) {
            try {
                st.save(snapshot)
            } catch (e: Exception) {
                // keep playing; the next save tries again
            }
        }
    }

    /** Runs [work] after every save queued so far; with [wait] the caller blocks until it is done. */
    private fun runOnSaver(wait: Boolean, work: () -> Unit) {
        val task = try {
            saveExecutor.submit(Runnable { work() })
        } catch (e: Exception) {
            null
        }
        if (wait && task != null) {
            try {
                task.get()
            } catch (e: Exception) {
                // nothing else to do: the next save tries again
            }
        }
    }

    /** Blocks until every save queued so far is on disk (activity pause / end). */
    fun awaitSaves() {
        runOnSaver(true) { }
    }

    /**
     * Saves twice so the `.bak` copy no longer holds deleted data either, then removes the side files
     * (`.corrupt` / `.tmp`) that could still hold it. Returns once everything is on disk.
     */
    private fun persistTwice(alsoDeleteDemo: Boolean = false) {
        persist()
        persist()
        val st = store
        val demoDir = if (alsoDeleteDemo && !demo) storeDir(true) else null
        runOnSaver(true) {
            st?.deleteLeftovers()
            try {
                demoDir?.deleteRecursively()
            } catch (e: Exception) {
                // nothing else to do
            }
        }
    }

    fun updateSettings(f: (AppSettings) -> AppSettings) {
        state = state.copy(settings = f(state.settings))
        persist()
    }

    fun updateProgress(f: (ProfileProgress) -> ProfileProgress) {
        val pid = state.activeProfileId ?: return
        state = state.withProgress(pid, f)
        persist()
    }

    // ------------------------------------------------------------------------------------------- profiles
    fun createProfile(nickname: String, ageBand: String): Profile {
        val p = Profile(
            id = UUID.randomUUID().toString(),
            nickname = nickname.trim().ifEmpty { "صديق برق" },
            ageBand = ageBand,
            character = null,
            createdAt = Instant.now().toString(),
        )
        state = state.withProfile(p).copy(activeProfileId = p.id)
        persist()
        return p
    }

    fun renameProfile(id: String, nickname: String, ageBand: String) {
        val p = state.profiles.firstOrNull { it.id == id } ?: return
        state = state.withProfile(p.copy(nickname = nickname.trim().ifEmpty { p.nickname }, ageBand = ageBand))
        persist()
    }

    fun setCharacter(profileId: String, character: String) {
        val p = state.profiles.firstOrNull { it.id == profileId } ?: return
        state = state.withProfile(p.copy(character = character))
        persist()
    }

    fun switchProfile(id: String) {
        if (state.profiles.none { it.id == id }) return
        state = state.copy(activeProfileId = id)
        pendingSeconds = 0
        persist()
    }

    fun deleteProfile(id: String) {
        state = state.withoutProfile(id)
        persistTwice()
    }

    fun deleteAllData() {
        state = AppState()
        restoreKind = null
        persistTwice(alsoDeleteDemo = true)
        resetTo(Screen.ParentIntro)
    }

    /** After a child is picked (or created): character choice → intro → map. */
    fun afterProfileChosen(profileId: String) {
        switchProfile(profileId)
        val p = state.profiles.firstOrNull { it.id == profileId } ?: return
        when {
            sessionOver() -> resetTo(Screen.Goodbye)
            p.character == null -> resetTo(Screen.CharacterChoice(p.id))
            !state.progressOf(p.id).introSeen -> resetTo(Screen.Intro)
            else -> resetTo(Screen.WorldMap)
        }
    }

    fun leaveParentArea() {
        if (state.activeProfile == null) resetTo(Screen.Profiles) else afterProfileChosen(state.activeProfileId ?: "")
    }

    // ------------------------------------------------------------------------------------------- gate
    fun onGatePassed(target: GateTarget) {
        when (target) {
            GateTarget.FIRST_RUN -> {
                updateSettings { it.copy(parentIntroDone = true) }
                resetTo(Screen.Profiles)
            }
            GateTarget.PARENT -> replaceTop(Screen.Parent(ParentSection.DASHBOARD))
            GateTarget.ADD_PROFILE -> replaceTop(Screen.ProfileEdit(null))
            GateTarget.EXTEND -> {
                val key = SessionClock.todayKey()
                updateProgress { p ->
                    p.copy(extraMinutes = p.extraMinutes + (key to ((p.extraMinutes[key] ?: 0) + SessionClock.EXTENSION_MINUTES)))
                }
                warnedFor = null
                resetTo(Screen.WorldMap)
            }
        }
    }

    // ------------------------------------------------------------------------------------------- progress
    fun completeLevel(levelId: String): Grants {
        val pid = state.activeProfileId ?: return Grants.NONE
        val (updated, grants) = Progress.completeLevel(catalog, state.progressOf(pid), levelId)
        state = state.withProgress(pid) { updated }
        persist(wait = true) // saved BEFORE any celebration is shown
        return grants
    }

    fun recordHint(levelId: String) {
        updateProgress { p -> p.copy(hints = p.hints + (levelId to ((p.hints[levelId] ?: 0) + 1))) }
    }

    fun recordPrediction(levelId: String, optionId: String) {
        updateProgress { p -> p.copy(predictions = p.predictions + (levelId to optionId)) }
    }

    fun markStorySeen(journeyId: String) {
        if (journeyId in progress.storiesSeen) return
        updateProgress { p -> p.copy(storiesSeen = p.storiesSeen + journeyId) }
    }

    fun markIntroSeen() {
        updateProgress { p -> p.copy(introSeen = true) }
    }

    fun markFinaleSeen() {
        updateProgress { p -> p.copy(finaleSeen = true) }
    }

    fun levelState(levelId: String): LevelState =
        Progress.levelState(catalog, progress, levelId, settings.exploreMode)

    fun nextLevelId(levelId: String): String? {
        val g = content?.gameOfLevel(levelId) ?: return null
        val idx = g.levels.indexOfFirst { it.id == levelId }
        return g.levels.getOrNull(idx + 1)?.id
    }

    fun level(levelId: String): Level? = content?.levelById?.get(levelId)

    /** «تابع»: the first open, not yet completed level near the last one played. */
    fun continueLevelId(): String? {
        val c = content ?: return null
        val p = progress
        val last = p.lastLevel
        if (last != null) {
            val g = c.gameOfLevel(last)
            if (g != null) {
                val open = g.levels.firstOrNull { levelState(it.id) == LevelState.AVAILABLE }
                if (open != null) return open.id
            }
        }
        for (jid in c.journeyOrder) {
            val jf = c.journeyById[jid] ?: continue
            if (!Progress.isJourneyAvailable(catalog, p, jid, settings.exploreMode)) continue
            for (g in jf.games) {
                val open = g.levels.firstOrNull { levelState(it.id) == LevelState.AVAILABLE }
                if (open != null) return open.id
            }
        }
        return last
    }

    fun openContinue() {
        val id = continueLevelId() ?: return
        resetTo(*levelStack(id).toTypedArray())
    }

    // ------------------------------------------------------------------------------------------- audio
    /** Speaks [text] now (explicit request: «اسمع», a tapped token …). */
    fun say(text: String?, queue: Boolean = false) {
        if (!text.isNullOrBlank()) speech.speak(text, queue)
    }

    /** Speaks automatically only when the voice is on (spec §7). */
    fun sayAuto(text: String?, queue: Boolean = false) {
        if (settings.voiceOn) say(text, queue)
    }

    /** Plays [sound]; with [queue] its spoken part waits for what is being said (the step's instruction). */
    fun playSound(sound: Sound?, queue: Boolean = false) {
        if (sound == null) return
        val s = sound.say
        if (!s.isNullOrBlank()) say(s, queue)
        if (sound.beeps.isNotEmpty()) tones.play(sound.beeps)
    }

    fun ui(t: UiTone) {
        if (settings.soundsOn) tones.play(t)
    }

    fun toggleSound() {
        val on = !(settings.voiceOn || settings.soundsOn)
        updateSettings { it.copy(voiceOn = on, soundsOn = on) }
        if (!on) speech.stop()
    }

    // ------------------------------------------------------------------------------------------- session clock
    private fun usedSecondsToday(pid: String): Int =
        (state.progressOf(pid).playSeconds[SessionClock.todayKey()] ?: 0) + pendingSeconds

    private fun clockFor(pid: String): SessionClock {
        val extra = state.progressOf(pid).extraMinutes[SessionClock.todayKey()] ?: 0
        return SessionClock(settings.sessionLimitMin, extra)
    }

    fun sessionOver(): Boolean {
        if (demo) return false
        val pid = state.activeProfileId ?: return false
        return clockFor(pid).status(usedSecondsToday(pid)) == SessionStatus.OVER
    }

    /** Called every second by the root composable. */
    fun tick() {
        if (demo || !foreground || content == null) return
        val pid = state.activeProfileId ?: return
        if (!current.isChildScreen()) return
        pendingSeconds += 1
        if (pendingSeconds >= 15) flush()
        val clock = clockFor(pid)
        when (clock.status(usedSecondsToday(pid))) {
            SessionStatus.OK -> Unit
            SessionStatus.WARNING -> {
                val key = "$pid/${SessionClock.todayKey()}/${clock.limitSeconds}"
                if (warnedFor != key) {
                    warnedFor = key
                    say("بقي وقت قليل للعب اليوم. لنُكمل بهدوء.")
                }
            }
            SessionStatus.OVER -> {
                flush()
                resetTo(Screen.Goodbye)
            }
        }
    }

    /** Writes the pending play seconds into today's counters (and saves); with [wait] it returns once on disk. */
    fun flush(wait: Boolean = false) {
        val pid = state.activeProfileId
        if (pid == null || pendingSeconds == 0) {
            pendingSeconds = 0
            if (wait) awaitSaves()
            return
        }
        val add = pendingSeconds
        pendingSeconds = 0
        val key = SessionClock.todayKey()
        state = state.withProgress(pid) { p ->
            val secs = (p.playSeconds[key] ?: 0) + add
            p.copy(playSeconds = p.playSeconds + (key to secs), playMinutes = p.playMinutes + (key to secs / 60))
        }
        persist(wait)
    }

    fun release() {
        flush(wait = true)
        speech.shutdown()
        tones.release()
    }
}
