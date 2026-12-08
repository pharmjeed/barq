package com.pharmjeed.barq.engine

import com.pharmjeed.barq.content.ExpSetting
import com.pharmjeed.barq.content.Matcher
import com.pharmjeed.barq.content.PATH_DIRS
import com.pharmjeed.barq.content.Step
import com.pharmjeed.barq.content.Token
import com.pharmjeed.barq.content.pathPalette
import com.pharmjeed.barq.content.tokenPalette
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

/** An action the engine refuses (engine.py raises `Invalid`). The UI simply ignores it. */
class InvalidAction(message: String) : Exception(message)

/** State of one step (§2). Immutable: every action returns a new state. */
sealed class StepState {
    data class Balance(val left: Int, val right: Int, val moves: Int) : StepState()
    data class Place(val slots: Map<String, List<String>>) : StepState()
    data class Sequence(val positions: List<String?>) : StepState()
    data class Path(val program: List<String>) : StepState()
    data class Choose(val selected: List<String>, val last: String?, val submitted: Boolean) : StepState()
    data class Tap(val states: Map<String, Int>) : StepState()
    data class Experiment(val tried: List<String>, val last: Double?, val lastId: String?) : StepState()
}

/** Actions of every step type (§2), the same as the JSON `solution` entries. */
sealed class Action {
    data class BalanceOp(val op: String, val from: String?, val to: String?) : Action()
    data class PlaceToken(val token: String, val slot: String?) : Action()
    data class SeqPlace(val token: String, val index: Int) : Action()
    data class SeqClear(val index: Int) : Action()
    data class PathAppend(val cmd: String) : Action()
    data class PathRemoveAt(val index: Int) : Action()
    data class PathInsertAt(val index: Int, val cmd: String) : Action()
    data class PathReplaceAt(val index: Int, val cmd: String) : Action()
    data class Pick(val option: String) : Action()
    data class Toggle(val option: String) : Action()
    data object Submit : Action()
    data class TapOn(val item: String) : Action()
    data class Run(val setting: String) : Action()
}

/** Result of replaying a step's `solution` (what tools/engine.py checks). */
data class ReplayResult(val solvedAtStart: Boolean, val solvedAtEnd: Boolean, val state: StepState)

/** Result of simulating a path program. */
data class Walk(
    val endR: Int,
    val endC: Int,
    val visited: Set<Pair<Int, Int>>,
    val bump: Boolean,
    /** Cells after each executed command (start not included); stops before the bump. */
    val trail: List<Pair<Int, Int>>,
)

object Engine {
    val DIRS: Map<String, Pair<Int, Int>> = mapOf(
        "up" to Pair(-1, 0),
        "down" to Pair(1, 0),
        "left" to Pair(0, -1),
        "right" to Pair(0, 1),
    )

    const val TYPE_BALANCE = "balance"
    const val TYPE_PLACE = "place"
    const val TYPE_SEQUENCE = "sequence"
    const val TYPE_PATH = "path"
    const val TYPE_CHOOSE = "choose"
    const val TYPE_TAP = "tap"
    const val TYPE_EXPERIMENT = "experiment"

    // ------------------------------------------------------------------------------------------- matchers
    fun matches(matcher: Matcher?, token: Token): Boolean {
        if (matcher == null || matcher.any == true) return true
        matcher.ids?.let { return token.id in it }
        matcher.tags?.let { tags -> return tags.all { it in token.tags } }
        matcher.anyTags?.let { tags -> return tags.any { it in token.tags } }
        matcher.value?.let { v -> return token.value != null && token.value == v }
        return true
    }

    // ------------------------------------------------------------------------------------------- generic
    fun initial(step: Step): StepState = when (step.type) {
        TYPE_BALANCE -> StepState.Balance(step.left, step.right, 0)
        TYPE_PLACE -> placeInit(step)
        TYPE_SEQUENCE -> seqInit(step)
        TYPE_PATH -> StepState.Path(step.program)
        TYPE_CHOOSE -> StepState.Choose(emptyList(), null, false)
        TYPE_TAP -> StepState.Tap(step.items.associate { it.id to it.start })
        TYPE_EXPERIMENT -> StepState.Experiment(emptyList(), null, null)
        else -> throw InvalidAction("unknown step type ${step.type}")
    }

    fun apply(step: Step, state: StepState, action: Action): StepState = when (state) {
        is StepState.Balance -> balanceApply(step, state, action)
        is StepState.Place -> placeApply(step, state, action)
        is StepState.Sequence -> seqApply(step, state, action)
        is StepState.Path -> pathApply(step, state, action)
        is StepState.Choose -> chooseApply(step, state, action)
        is StepState.Tap -> tapApply(step, state, action)
        is StepState.Experiment -> expApply(step, state, action)
    }

    fun isSolved(step: Step, state: StepState): Boolean = when (state) {
        is StepState.Balance -> balanceSolved(step, state)
        is StepState.Place -> placeSolved(step, state)
        is StepState.Sequence -> seqSolved(step, state)
        is StepState.Path -> pathSolved(step, state)
        is StepState.Choose -> chooseSolved(step, state)
        is StepState.Tap -> tapSolved(step, state)
        is StepState.Experiment -> expSolved(step, state)
    }

    /** Replays `solution` from the initial state, exactly like engine.py `replay`. Throws on an invalid action. */
    fun replay(step: Step): ReplayResult {
        var st = initial(step)
        val first = isSolved(step, st)
        for (a in step.solution) {
            st = apply(step, st, parseAction(step.type, a))
        }
        return ReplayResult(first, isSolved(step, st), st)
    }

    // ------------------------------------------------------------------------------------------- JSON actions
    private fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull

    private fun JsonObject.int(key: String): Int? = (this[key] as? JsonPrimitive)?.intOrNull

    private fun JsonObject.bool(key: String): Boolean? = (this[key] as? JsonPrimitive)?.booleanOrNull

    fun parseAction(type: String, o: JsonObject): Action = when (type) {
        TYPE_BALANCE -> Action.BalanceOp(o.str("op") ?: "", o.str("from"), o.str("to"))
        TYPE_PLACE -> Action.PlaceToken(o.str("token") ?: throw InvalidAction("place action without token"), o.str("slot"))
        TYPE_SEQUENCE -> {
            val i = o.int("index") ?: throw InvalidAction("sequence action without index")
            if (o.bool("clear") == true) Action.SeqClear(i)
            else Action.SeqPlace(o.str("token") ?: throw InvalidAction("sequence action without token"), i)
        }
        TYPE_PATH -> when {
            o.containsKey("append") -> Action.PathAppend(o.str("append") ?: "")
            o.containsKey("removeAt") -> Action.PathRemoveAt(o.int("removeAt") ?: Int.MIN_VALUE)
            o.containsKey("insertAt") -> Action.PathInsertAt(o.int("insertAt") ?: 0, o.str("cmd") ?: "")
            o.containsKey("replaceAt") -> Action.PathReplaceAt(o.int("replaceAt") ?: Int.MIN_VALUE, o.str("cmd") ?: "")
            else -> throw InvalidAction("bad path action $o")
        }
        TYPE_CHOOSE -> when {
            o.containsKey("pick") -> Action.Pick(o.str("pick") ?: "")
            o.containsKey("toggle") -> Action.Toggle(o.str("toggle") ?: "")
            o.bool("submit") == true -> Action.Submit
            else -> throw InvalidAction("bad choose action $o")
        }
        TYPE_TAP -> Action.TapOn(o.str("tap") ?: throw InvalidAction("tap action without item"))
        TYPE_EXPERIMENT -> Action.Run(o.str("run") ?: throw InvalidAction("experiment action without setting"))
        else -> throw InvalidAction("unknown step type $type")
    }

    // ------------------------------------------------------------------------------------------- balance
    private fun side(x: String?): Int = when (x) {
        "left" -> 0
        "right" -> 1
        else -> throw InvalidAction("bad side $x")
    }

    private fun balanceApply(s: Step, st: StepState.Balance, a: Action): StepState {
        if (a !is Action.BalanceOp) throw InvalidAction("not a balance action")
        if (a.op !in s.allow) throw InvalidAction("op ${a.op} not allowed")
        val pans = intArrayOf(st.left, st.right)
        when (a.op) {
            "add" -> pans[side(a.to)] += 1
            "remove" -> {
                val f = side(a.from)
                if (pans[f] <= 0) throw InvalidAction("remove from empty pan")
                pans[f] -= 1
            }
            "move" -> {
                val f = side(a.from)
                val t = side(a.to)
                if (f == t || pans[f] <= 0) throw InvalidAction("bad move")
                pans[f] -= 1
                pans[t] += 1
            }
            else -> throw InvalidAction("bad op ${a.op}")
        }
        if (pans[0] > 12 || pans[1] > 12) throw InvalidAction("more than 12 in a pan")
        return StepState.Balance(pans[0], pans[1], st.moves + 1)
    }

    private fun balanceSolved(s: Step, st: StepState.Balance): Boolean {
        val g = s.goal ?: return st.left == st.right
        if (g.equal == true) return st.left == st.right
        return g.left != null && g.right != null && st.left == g.left && st.right == g.right
    }

    // ------------------------------------------------------------------------------------------- place
    /** Every token of a place step by id: the tray plus the fixed tokens. */
    fun placeTokens(s: Step): Map<String, Token> {
        val m = LinkedHashMap<String, Token>()
        for (t in s.tray) m[t.id] = t
        for (f in s.fixed) m[f.token.id] = f.token
        return m
    }

    fun placeFixedIds(s: Step): Set<String> = s.fixed.map { it.token.id }.toSet()

    private fun placeInit(s: Step): StepState.Place {
        val m = LinkedHashMap<String, MutableList<String>>()
        for (sl in s.slots) m[sl.id] = mutableListOf()
        for (f in s.fixed) {
            val key = f.slot ?: continue
            m[key]?.add(f.token.id)
        }
        return StepState.Place(m)
    }

    private fun placeApply(s: Step, st: StepState.Place, a: Action): StepState {
        if (a !is Action.PlaceToken) throw InvalidAction("not a place action")
        val fixed = placeFixedIds(s)
        val tid = a.token
        if (tid in fixed) throw InvalidAction("fixed token moved")
        if (s.tray.none { it.id == tid }) throw InvalidAction("unknown token $tid")
        val m = LinkedHashMap<String, MutableList<String>>()
        for ((k, v) in st.slots) m[k] = v.filter { it != tid }.toMutableList()
        val target = a.slot
        if (target != null) {
            val slot = s.slots.firstOrNull { it.id == target } ?: throw InvalidAction("unknown slot $target")
            val list = m.getOrPut(target) { mutableListOf() }
            if (list.size >= slot.capacity) {
                val movable = list.filter { it !in fixed }
                if (movable.isEmpty()) throw InvalidAction("slot full of fixed tokens")
                list.remove(movable.last())
            }
            list.add(tid)
        }
        return StepState.Place(m)
    }

    /** True when [tokenId] sits in [slotId] and the slot's `accepts` rejects it. */
    fun isMismatched(s: Step, slotId: String, tokenId: String): Boolean {
        val slot = s.slots.firstOrNull { it.id == slotId } ?: return false
        val token = placeTokens(s)[tokenId] ?: return false
        return !matches(slot.accepts, token)
    }

    fun placeMismatches(s: Step, st: StepState.Place): Int {
        val toks = placeTokens(s)
        var bad = 0
        for (sl in s.slots) {
            for (tid in st.slots[sl.id].orEmpty()) {
                val t = toks[tid] ?: continue
                if (!matches(sl.accepts, t)) bad++
            }
        }
        return bad
    }

    private fun placeSolved(s: Step, st: StepState.Place): Boolean {
        if (placeMismatches(s, st) > 0) return false
        val g = s.goal
        val toks = placeTokens(s)
        return when (g?.type ?: "allSlots") {
            "allSlots" -> s.slots.all { sl ->
                if (!sl.required) {
                    true
                } else {
                    val n = st.slots[sl.id].orEmpty().size
                    !(n < 1 || (sl.fillTo != null && n != sl.fillTo))
                }
            }
            "allTokens" -> {
                val placed = st.slots.values.flatten().toSet()
                s.tray.filter { !it.distractor }.all { it.id in placed }
            }
            "sum" -> {
                val goal = g ?: return false
                val eq = goal.target ?: return false
                val sum = st.slots[goal.slot ?: ""].orEmpty().sumOf { toks[it]?.value ?: 0.0 }
                sum == eq
            }
            "count" -> {
                val goal = g ?: return false
                val eq = goal.target ?: return false
                st.slots[goal.slot ?: ""].orEmpty().size.toDouble() == eq
            }
            else -> false
        }
    }

    // ------------------------------------------------------------------------------------------- sequence
    fun seqFixedIndices(s: Step): Set<Int> = s.fixed.mapNotNull { it.index }.toSet()

    /** Every token of a sequence step by id: tray + palette + fixed. */
    fun seqTokens(s: Step): Map<String, Token> {
        val m = LinkedHashMap<String, Token>()
        for (t in s.tray) m[t.id] = t
        for (t in s.tokenPalette()) m[t.id] = t
        for (f in s.fixed) m[f.token.id] = f.token
        return m
    }

    fun isPaletteMode(s: Step): Boolean = (s.mode ?: "tray") != "tray"

    private fun seqInit(s: Step): StepState.Sequence {
        val pos = MutableList<String?>(maxOf(0, s.length)) { null }
        for (f in s.fixed) {
            val i = f.index ?: continue
            if (i in pos.indices) pos[i] = f.token.id
        }
        return StepState.Sequence(pos)
    }

    private fun seqApply(s: Step, st: StepState.Sequence, a: Action): StepState {
        val fixed = seqFixedIndices(s)
        val pos = st.positions.toMutableList()
        val i = when (a) {
            is Action.SeqClear -> a.index
            is Action.SeqPlace -> a.index
            else -> throw InvalidAction("not a sequence action")
        }
        if (i !in pos.indices || i in fixed) throw InvalidAction("bad index $i")
        if (a is Action.SeqClear) {
            pos[i] = null
            return StepState.Sequence(pos)
        }
        val tid = (a as Action.SeqPlace).token
        if (!isPaletteMode(s)) {
            if (s.tray.none { it.id == tid }) throw InvalidAction("unknown tray token $tid")
            for (j in pos.indices) {
                if (pos[j] == tid && j !in fixed) pos[j] = null
            }
        } else {
            if (s.tokenPalette().none { it.id == tid }) throw InvalidAction("unknown palette token $tid")
        }
        pos[i] = tid
        return StepState.Sequence(pos)
    }

    private fun seqSolved(s: Step, st: StepState.Sequence): Boolean {
        if (st.positions.any { it == null }) return false
        val g = s.goal ?: return false
        val orders = g.orders
        if (orders != null) return orders.any { it == st.positions }
        val toks = seqTokens(s)
        val vals = st.positions.map { toks[it ?: ""]?.value }
        if (g.ascending != null) {
            return (0 until vals.size - 1).all { i ->
                val a = vals[i]
                val b = vals[i + 1]
                a != null && b != null && a < b
            }
        }
        if (g.descending != null) {
            return (0 until vals.size - 1).all { i ->
                val a = vals[i]
                val b = vals[i + 1]
                a != null && b != null && a > b
            }
        }
        return false
    }

    /**
     * Where the `run` actor stops (§2.3): the first index that breaks the order (empty or wrong), using the
     * `orders` entry that matches the longest prefix; null when the strip is solved.
     */
    fun sequenceBreakIndex(s: Step, st: StepState.Sequence): Int? {
        if (seqSolved(s, st)) return null
        val pos = st.positions
        val g = s.goal
        val orders = g?.orders
        if (orders != null && orders.isNotEmpty()) {
            var best = 0
            for (o in orders) {
                var k = 0
                while (k < pos.size && k < o.size && pos[k] != null && pos[k] == o[k]) k++
                if (k > best) best = k
            }
            return best.coerceAtMost(maxOf(0, pos.size - 1))
        }
        val toks = seqTokens(s)
        val desc = g != null && g.descending != null && g.ascending == null
        for (i in pos.indices) {
            val id = pos[i] ?: return i
            val v = toks[id]?.value ?: return i
            if (i > 0) {
                val prev = toks[pos[i - 1] ?: ""]?.value ?: return i
                val ok = if (desc) prev > v else prev < v
                if (!ok) return i
            }
        }
        return null
    }

    // ------------------------------------------------------------------------------------------- path
    fun maxCommands(s: Step): Int = s.maxCommands ?: 12

    /** Python list indexing: a negative index counts from the end (engine.py uses list.pop / insert / item assignment). */
    private fun pyIndex(index: Int, size: Int): Int =
        if (index < 0 && index != Int.MIN_VALUE) index + size else index

    private fun pathApply(s: Step, st: StepState.Path, a: Action): StepState {
        val pal = s.pathPalette()
        val prog = st.program.toMutableList()
        when (a) {
            is Action.PathAppend -> {
                if (a.cmd !in pal) throw InvalidAction("command not in palette")
                prog.add(a.cmd)
            }
            is Action.PathRemoveAt -> {
                val i = pyIndex(a.index, prog.size)
                if (i !in prog.indices) throw InvalidAction("bad index ${a.index}")
                prog.removeAt(i)
            }
            is Action.PathInsertAt -> {
                if (a.cmd !in PATH_DIRS) throw InvalidAction("bad command ${a.cmd}")
                prog.add(pyIndex(a.index, prog.size).coerceIn(0, prog.size), a.cmd)
            }
            is Action.PathReplaceAt -> {
                val i = pyIndex(a.index, prog.size)
                if (i !in prog.indices) throw InvalidAction("bad index ${a.index}")
                if (a.cmd !in PATH_DIRS) throw InvalidAction("bad command ${a.cmd}")
                prog[i] = a.cmd
            }
            else -> throw InvalidAction("not a path action")
        }
        if (prog.size > maxCommands(s)) throw InvalidAction("program too long")
        return StepState.Path(prog)
    }

    fun isWall(s: Step, r: Int, c: Int): Boolean = s.walls.any { it.r == r && it.c == c }

    fun inGrid(s: Step, r: Int, c: Int): Boolean = r in 0 until s.rows && c in 0 until s.cols

    /** Simulates [program] from `start` (engine.py `path_walk`). */
    fun walk(s: Step, program: List<String>): Walk {
        var r = s.start?.r ?: 0
        var c = s.start?.c ?: 0
        val seen = LinkedHashSet<Pair<Int, Int>>()
        seen.add(Pair(r, c))
        val trail = ArrayList<Pair<Int, Int>>()
        for (cmd in program) {
            val d = DIRS[cmd] ?: return Walk(r, c, seen, true, trail)
            val nr = r + d.first
            val nc = c + d.second
            if (!inGrid(s, nr, nc) || isWall(s, nr, nc)) return Walk(r, c, seen, true, trail)
            r = nr
            c = nc
            seen.add(Pair(r, c))
            trail.add(Pair(r, c))
        }
        return Walk(r, c, seen, false, trail)
    }

    private fun pathSolved(s: Step, st: StepState.Path): Boolean {
        val w = walk(s, st.program)
        val t = s.target ?: return false
        if (w.bump || w.endR != t.r || w.endC != t.c) return false
        return s.checkpoints.all { Pair(it.r, it.c) in w.visited }
    }

    // ------------------------------------------------------------------------------------------- choose
    private fun chooseApply(s: Step, st: StepState.Choose, a: Action): StepState {
        val ids = s.options.map { it.id }.toSet()
        return when (a) {
            is Action.Pick -> {
                if (a.option !in ids) throw InvalidAction("unknown option")
                StepState.Choose(listOf(a.option), a.option, true)
            }
            is Action.Toggle -> {
                if (a.option !in ids) throw InvalidAction("unknown option")
                val sel = if (a.option in st.selected) st.selected - a.option else st.selected + a.option
                StepState.Choose(sel, st.last, false)
            }
            is Action.Submit -> st.copy(submitted = true)
            else -> throw InvalidAction("not a choose action")
        }
    }

    private fun chooseSolved(s: Step, st: StepState.Choose): Boolean {
        if (!st.submitted) return false
        if (!s.graded) return st.selected.isNotEmpty()
        if (s.multi) return st.selected.toSet() == s.answer.toSet()
        return st.last != null && st.last in s.answer
    }

    // ------------------------------------------------------------------------------------------- tap
    private fun tapApply(s: Step, st: StepState.Tap, a: Action): StepState {
        if (a !is Action.TapOn) throw InvalidAction("not a tap action")
        val item = s.items.firstOrNull { it.id == a.item } ?: throw InvalidAction("unknown item")
        if (item.locked || item.states.isEmpty()) return st
        val cur = st.states[item.id] ?: item.start
        val m = LinkedHashMap(st.states)
        m[item.id] = (cur + 1) % item.states.size
        return StepState.Tap(m)
    }

    private fun tapSolved(s: Step, st: StepState.Tap): Boolean {
        val g = s.goal ?: return false
        val states = g.states
        if (states != null) return states.all { (k, v) -> st.states[k] == v }
        val cs = g.countState ?: return false
        return st.states.values.count { it == cs.state } == cs.count
    }

    // ------------------------------------------------------------------------------------------- experiment
    fun setting(s: Step, id: String?): ExpSetting? = s.settings.firstOrNull { it.id == id }

    private fun expApply(s: Step, st: StepState.Experiment, a: Action): StepState {
        if (a !is Action.Run) throw InvalidAction("not an experiment action")
        val setting = setting(s, a.setting) ?: throw InvalidAction("unknown setting")
        return StepState.Experiment(st.tried + a.setting, setting.outcome, a.setting)
    }

    fun inZone(s: Step, outcome: Double?): Boolean {
        val z = s.scale?.zone ?: return false
        return outcome != null && z.from <= outcome && outcome <= z.to
    }

    private fun expSolved(s: Step, st: StepState.Experiment): Boolean {
        val g = s.goal ?: return false
        if (g.tryAll == true) return s.settings.map { it.id }.toSet().all { it in st.tried }
        if (g.setting != null) return st.lastId == g.setting
        if (g.zone == true) return inZone(s, st.last)
        return false
    }
}
