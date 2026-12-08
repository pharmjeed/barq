package com.pharmjeed.barq.engine

import com.pharmjeed.barq.content.Step
import com.pharmjeed.barq.content.Token
import com.pharmjeed.barq.content.tokenPalette

/** «Show one move» (spec §3): what the third and later hint presses highlight. */
sealed class HintMove {
    /** from / to ∈ left | right | basket */
    data class Balance(val from: String, val to: String) : HintMove()

    /** slotId null = back to the tray */
    data class Place(val tokenId: String, val slotId: String?) : HintMove()
    data class Sequence(val tokenId: String, val index: Int) : HintMove()

    /** kind ∈ append | replace | remove; cmd is null for remove */
    data class Path(val index: Int, val cmd: String?, val kind: String) : HintMove()
    data class Choose(val dimOption: String) : HintMove()
    data class Tap(val itemId: String) : HintMove()
    data class Experiment(val settingId: String) : HintMove()

    /** path / sequence with «شغّل»: the program (or order) is already right but was not run yet. */
    data object Run : HintMove()
}

object HintAdvisor {
    /** Hint press n (1-based): 1 → hints[0], 2 → hints[1], 3+ → null (show a move instead). */
    fun textFor(step: Step, press: Int): String? = when (press) {
        1 -> step.hints.getOrNull(0)
        2 -> step.hints.getOrNull(1)
        else -> null
    }

    /** One helpful move from [state], or null when nothing useful can be shown. Never throws. */
    fun move(step: Step, state: StepState, dimmed: Set<String> = emptySet()): HintMove? = try {
        if (Engine.isSolved(step, state)) {
            null
        } else {
            when (state) {
                is StepState.Balance -> balance(step, state)
                is StepState.Place -> place(step, state)
                is StepState.Sequence -> sequence(step, state)
                is StepState.Path -> path(step, state)
                is StepState.Choose -> choose(step, dimmed)
                is StepState.Tap -> tap(step, state)
                is StepState.Experiment -> experiment(step, state)
            }
        }
    } catch (e: Exception) {
        null
    }

    // ------------------------------------------------------------------------------------------- balance
    /** First action of a shortest action list (BFS over pan counts with the allowed operations). */
    private fun balance(s: Step, st: StepState.Balance): HintMove? {
        val candidates = ArrayList<Action.BalanceOp>()
        if ("move" in s.allow) {
            candidates.add(Action.BalanceOp("move", "left", "right"))
            candidates.add(Action.BalanceOp("move", "right", "left"))
        }
        if ("remove" in s.allow) {
            candidates.add(Action.BalanceOp("remove", "left", null))
            candidates.add(Action.BalanceOp("remove", "right", null))
        }
        if ("add" in s.allow) {
            candidates.add(Action.BalanceOp("add", null, "left"))
            candidates.add(Action.BalanceOp("add", null, "right"))
        }
        val queue = ArrayDeque<Pair<StepState.Balance, Action.BalanceOp?>>()
        val seen = HashSet<Pair<Int, Int>>()
        queue.addLast(Pair(st, null))
        seen.add(Pair(st.left, st.right))
        while (queue.isNotEmpty()) {
            val (cur, first) = queue.removeFirst()
            for (a in candidates) {
                val next = try {
                    Engine.apply(s, cur, a) as StepState.Balance
                } catch (e: InvalidAction) {
                    continue
                }
                val key = Pair(next.left, next.right)
                if (key in seen) continue
                seen.add(key)
                val f = first ?: a
                if (Engine.isSolved(s, next)) return HintMove.Balance(f.from ?: "basket", f.to ?: "basket")
                queue.addLast(Pair(next, f))
            }
        }
        return null
    }

    // ------------------------------------------------------------------------------------------- place
    /**
     * Every suggested move is legal (never into a slot full of fixed tokens, never into a slot that rejects the
     * token), and following the hints always reaches a solved state:
     * 1. a movable token in a slot that rejects it goes to where the solution has it (when there is room) or back
     *    to the tray;
     * 2. at most two moves from a solution: the first move of a shortest one (respects what the child placed);
     * 3. sum / count goals: the subset (or the count) closest to what is already placed;
     * 4. otherwise one move towards the final state of the step's `solution`.
     */
    private fun place(s: Step, st: StepState.Place): HintMove? {
        val toks = Engine.placeTokens(s)
        val fixed = Engine.placeFixedIds(s)
        val goalState: StepState.Place? = try {
            val r = Engine.replay(s)
            if (r.solvedAtEnd) r.state as? StepState.Place else null
        } catch (e: Exception) {
            null
        }

        // 1. a movable token that sits in a slot that rejects it
        for (sl in s.slots) {
            for (tid in st.slots[sl.id].orEmpty()) {
                val t = toks[tid] ?: continue
                if (tid in fixed || Engine.matches(sl.accepts, t)) continue
                val want = goalState?.let { slotOfToken(it, tid) }
                val dest = if (want != null && want != sl.id && hasRoom(s, st, want)) want else null
                return HintMove.Place(tid, dest)
            }
        }
        // 2. close to the end: the first move of a shortest solution
        placeSearch(s, st, fixed)?.let { return it }
        // 3. goal-specific aims
        val placed = st.slots.values.flatten().toSet()
        val free = s.tray.filter { it.id !in placed }
        when (s.goal?.type) {
            "sum" -> placeSum(s, st, toks, fixed)?.let { return it }
            "count" -> placeCount(s, st, fixed, free)?.let { return it }
        }
        // 4. towards the solution's final state
        if (goalState != null) placeTowards(s, st, goalState, fixed)?.let { return it }
        // last resort: a free useful token and a slot with room that accepts it
        val t = free.firstOrNull { !it.distractor } ?: return null
        val slot = s.slots.firstOrNull { Engine.matches(it.accepts, t) && hasRoom(s, st, it.id) } ?: return null
        return HintMove.Place(t.id, slot.id)
    }

    private fun slotOfToken(st: StepState.Place, tokenId: String): String? =
        st.slots.entries.firstOrNull { tokenId in it.value }?.key

    private fun hasRoom(s: Step, st: StepState.Place, slotId: String): Boolean {
        val slot = s.slots.firstOrNull { it.id == slotId } ?: return false
        return st.slots[slotId].orEmpty().size < slot.capacity
    }

    /** Breadth-first over the legal placements (never into a rejecting slot), at most two moves deep. */
    private fun placeSearch(s: Step, st: StepState.Place, fixed: Set<String>): HintMove? {
        val actions = ArrayList<Action.PlaceToken>()
        for (t in s.tray) {
            if (t.id in fixed) continue
            actions.add(Action.PlaceToken(t.id, null))
            for (sl in s.slots) {
                if (Engine.matches(sl.accepts, t)) actions.add(Action.PlaceToken(t.id, sl.id))
            }
        }
        val seen = HashSet<StepState>()
        seen.add(st)
        var frontier: List<Pair<StepState, Action.PlaceToken?>> = listOf(Pair(st, null))
        for (depth in 0 until 2) {
            val next = ArrayList<Pair<StepState, Action.PlaceToken?>>()
            for ((cur, first) in frontier) {
                for (a in actions) {
                    val n = try {
                        Engine.apply(s, cur, a)
                    } catch (e: InvalidAction) {
                        continue
                    }
                    if (!seen.add(n)) continue
                    val f = first ?: a
                    if (Engine.isSolved(s, n)) return HintMove.Place(f.token, f.slot)
                    next.add(Pair(n, f))
                }
            }
            frontier = next
        }
        return null
    }

    /** Sum goal: the subset with the target sum that keeps most of what the child already put in the slot. */
    private fun placeSum(s: Step, st: StepState.Place, toks: Map<String, Token>, fixed: Set<String>): HintMove? {
        val g = s.goal ?: return null
        val slot = s.slots.firstOrNull { it.id == g.slot } ?: return null
        val target = g.target ?: return null
        val current = st.slots[slot.id].orEmpty()
        val movableCurrent = current.filter { it !in fixed }
        val fixedSum = current.filter { it in fixed }.sumOf { toks[it]?.value ?: 0.0 }
        val fixedCount = current.count { it in fixed }
        val pool = s.tray.filter { Engine.matches(slot.accepts, it) }
        if (pool.size > 16) return null
        var best: Set<String>? = null
        var bestScore = Int.MIN_VALUE
        for (mask in 0 until (1 shl pool.size)) {
            var sum = fixedSum
            var n = fixedCount
            val ids = HashSet<String>()
            for (i in pool.indices) {
                if ((mask and (1 shl i)) != 0) {
                    sum += pool[i].value ?: 0.0
                    n++
                    ids.add(pool[i].id)
                }
            }
            if (sum == target && n <= slot.capacity) {
                val score = ids.count { it in movableCurrent } * 10 - ids.size
                if (best == null || score > bestScore) {
                    bestScore = score
                    best = ids
                }
            }
        }
        val chosen = best ?: return null
        val extra = movableCurrent.firstOrNull { it !in chosen }
        if (extra != null) return HintMove.Place(extra, null)
        val missing = pool.firstOrNull { it.id in chosen && it.id !in current }
        if (missing != null) return HintMove.Place(missing.id, slot.id)
        return null
    }

    /** Count goal: take one out when there are too many, otherwise add a free token the slot accepts. */
    private fun placeCount(s: Step, st: StepState.Place, fixed: Set<String>, free: List<Token>): HintMove? {
        val g = s.goal ?: return null
        val slot = s.slots.firstOrNull { it.id == g.slot } ?: return null
        val target = g.target?.toInt() ?: return null
        val current = st.slots[slot.id].orEmpty()
        if (current.size > target) {
            val extra = current.lastOrNull { it !in fixed } ?: return null
            return HintMove.Place(extra, null)
        }
        if (current.size < target) {
            val t = free.firstOrNull { !it.distractor && Engine.matches(slot.accepts, it) }
                ?: free.firstOrNull { Engine.matches(slot.accepts, it) }
            if (t != null) return HintMove.Place(t.id, slot.id)
        }
        return null
    }

    /**
     * One move towards [goal] (the solution's final state): a tray token into its slot when there is room
     * (required slots first), else a placed token the solution has elsewhere — to that slot when there is room,
     * otherwise back to the tray. Every such move gets strictly closer to [goal], so the hints converge.
     */
    private fun placeTowards(s: Step, st: StepState.Place, goal: StepState.Place, fixed: Set<String>): HintMove? {
        val movable = s.tray.filter { it.id !in fixed }
        val fromTray = movable
            .filter { slotOfToken(st, it.id) == null }
            .mapNotNull { t -> slotOfToken(goal, t.id)?.let { Pair(t, it) } }
            .filter { hasRoom(s, st, it.second) }
        val pick = fromTray.firstOrNull { p ->
            !p.first.distractor && s.slots.firstOrNull { it.id == p.second }?.required == true
        } ?: fromTray.firstOrNull()
        if (pick != null) return HintMove.Place(pick.first.id, pick.second)
        for (t in movable) {
            val now = slotOfToken(st, t.id) ?: continue
            val want = slotOfToken(goal, t.id)
            if (now == want) continue
            return HintMove.Place(t.id, if (want != null && hasRoom(s, st, want)) want else null)
        }
        return null
    }

    // ------------------------------------------------------------------------------------------- sequence
    /** The arrangement the hint aims at: the first `orders` entry, or a value-sorted filling. */
    fun sequenceTarget(s: Step): List<String>? {
        val g = s.goal ?: return null
        val orders = g.orders
        if (orders != null) return orders.firstOrNull()
        val desc = g.descending != null && g.ascending == null
        val n = s.length
        val fixedAt = HashMap<Int, Token>()
        for (f in s.fixed) {
            val i = f.index ?: continue
            fixedAt[i] = f.token
        }
        val pool = (if (Engine.isPaletteMode(s)) s.tokenPalette() else s.tray).filter { it.value != null }.toMutableList()
        val result = ArrayList<String>()
        var prev: Double? = null
        for (i in 0 until n) {
            val ft = fixedAt[i]
            if (ft != null) {
                result.add(ft.id)
                prev = ft.value
                continue
            }
            var bound: Double? = null
            for (j in i + 1 until n) {
                val fj = fixedAt[j]
                if (fj != null) {
                    bound = fj.value
                    break
                }
            }
            val p = prev
            val b = bound
            val candidates = pool.filter { t ->
                val v = t.value ?: return@filter false
                val afterPrev = p == null || (if (desc) v < p else v > p)
                val beforeBound = b == null || (if (desc) v > b else v < b)
                afterPrev && beforeBound
            }
            val pick = (if (desc) candidates.maxByOrNull { it.value ?: 0.0 } else candidates.minByOrNull { it.value ?: 0.0 })
                ?: return null
            result.add(pick.id)
            prev = pick.value
            if (!Engine.isPaletteMode(s)) pool.remove(pick)
        }
        return result
    }

    private fun sequence(s: Step, st: StepState.Sequence): HintMove? {
        val target = sequenceTarget(s) ?: return null
        val fixed = Engine.seqFixedIndices(s)
        for (i in st.positions.indices) {
            if (i in fixed) continue
            val want = target.getOrNull(i) ?: continue
            if (st.positions[i] != want) return HintMove.Sequence(want, i)
        }
        return null
    }

    // ------------------------------------------------------------------------------------------- path
    private fun path(s: Step, st: StepState.Path): HintMove? {
        val prog = st.program
        val maxC = Engine.maxCommands(s)
        for (k in prog.size downTo 0) {
            val w = Engine.walk(s, prog.take(k))
            if (w.bump) continue
            val rest = PathSolver.shortestFrom(s, w.endR, w.endC, PathSolver.maskOf(s, w.visited), maxC - k) ?: continue
            return if (k == prog.size) {
                if (rest.isEmpty()) null else HintMove.Path(k, rest[0], "append")
            } else {
                if (rest.isEmpty()) HintMove.Path(k, null, "remove") else HintMove.Path(k, rest[0], "replace")
            }
        }
        return if (prog.isNotEmpty()) HintMove.Path(prog.size - 1, null, "remove") else null
    }

    // ------------------------------------------------------------------------------------------- choose
    private fun choose(s: Step, dimmed: Set<String>): HintMove? {
        if (!s.graded) return null
        val wrong = s.options.firstOrNull { it.id !in s.answer && it.id !in dimmed } ?: return null
        return HintMove.Choose(wrong.id)
    }

    // ------------------------------------------------------------------------------------------- tap
    private fun tap(s: Step, st: StepState.Tap): HintMove? {
        val g = s.goal ?: return null
        val states = g.states
        if (states != null) {
            val item = s.items.firstOrNull { !it.locked && states[it.id] != null && st.states[it.id] != states[it.id] }
            return item?.let { HintMove.Tap(it.id) }
        }
        val cs = g.countState ?: return null
        val n = st.states.values.count { it == cs.state }
        val item = if (n < cs.count) {
            s.items.firstOrNull { !it.locked && st.states[it.id] != cs.state }
        } else {
            s.items.firstOrNull { !it.locked && st.states[it.id] == cs.state }
        }
        return item?.let { HintMove.Tap(it.id) }
    }

    // ------------------------------------------------------------------------------------------- experiment
    private fun experiment(s: Step, st: StepState.Experiment): HintMove? {
        val g = s.goal ?: return null
        val setting = when {
            g.tryAll == true -> s.settings.firstOrNull { it.id !in st.tried }
            g.setting != null -> s.settings.firstOrNull { it.id == g.setting }
            g.zone == true -> s.settings.firstOrNull { Engine.inZone(s, it.outcome) }
            else -> null
        }
        return setting?.let { HintMove.Experiment(it.id) }
    }
}
