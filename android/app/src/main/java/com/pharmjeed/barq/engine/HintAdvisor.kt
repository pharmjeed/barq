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
    private fun place(s: Step, st: StepState.Place): HintMove? {
        val toks = Engine.placeTokens(s)
        val fixed = Engine.placeFixedIds(s)
        fun filled(slotId: String): Int = st.slots[slotId].orEmpty().size
        val placed = st.slots.values.flatten().toSet()
        val free = s.tray.filter { it.id !in placed }

        fun bestSlotFor(t: Token, exclude: String?): String? {
            val accepting = s.slots.filter { it.id != exclude && Engine.matches(it.accepts, t) }
            return (accepting.firstOrNull { it.required && filled(it.id) < (it.fillTo ?: 1) }
                ?: accepting.firstOrNull { filled(it.id) < it.capacity }
                ?: accepting.firstOrNull())?.id
        }

        // 1. a movable token that sits in a slot that rejects it
        for (sl in s.slots) {
            for (tid in st.slots[sl.id].orEmpty()) {
                val t = toks[tid] ?: continue
                if (tid !in fixed && !Engine.matches(sl.accepts, t)) return HintMove.Place(tid, bestSlotFor(t, sl.id))
            }
        }
        val g = s.goal
        when (g?.type ?: "allSlots") {
            "allSlots" -> {
                for (sl in s.slots) {
                    if (!sl.required) continue
                    val n = filled(sl.id)
                    val need = sl.fillTo ?: 1
                    if (n < need) {
                        val t = free.firstOrNull { !it.distractor && Engine.matches(sl.accepts, it) }
                            ?: free.firstOrNull { Engine.matches(sl.accepts, it) }
                        if (t != null) return HintMove.Place(t.id, sl.id)
                    } else if (sl.fillTo != null && n > sl.fillTo) {
                        val extra = st.slots[sl.id].orEmpty().lastOrNull { it !in fixed }
                        if (extra != null) return HintMove.Place(extra, null)
                    }
                }
            }
            "allTokens" -> {
                val t = free.firstOrNull { !it.distractor }
                if (t != null) {
                    val slot = bestSlotFor(t, null)
                    if (slot != null) return HintMove.Place(t.id, slot)
                }
            }
            "sum" -> {
                val slot = s.slots.firstOrNull { it.id == g?.slot }
                val target = g?.target
                if (slot != null && target != null) {
                    val current = st.slots[slot.id].orEmpty()
                    val movableCurrent = current.filter { it !in fixed }
                    val fixedSum = current.filter { it in fixed }.sumOf { toks[it]?.value ?: 0.0 }
                    val fixedCount = current.count { it in fixed }
                    val pool = s.tray.filter { Engine.matches(slot.accepts, it) }
                    if (pool.size <= 16) {
                        var best: Set<String>? = null
                        var bestScore = -1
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
                                if (score > bestScore) {
                                    bestScore = score
                                    best = ids
                                }
                            }
                        }
                        val chosen = best
                        if (chosen != null) {
                            val extra = movableCurrent.firstOrNull { it !in chosen }
                            if (extra != null) return HintMove.Place(extra, null)
                            val missing = pool.firstOrNull { it.id in chosen && it.id !in current }
                            if (missing != null) return HintMove.Place(missing.id, slot.id)
                        }
                    }
                }
            }
            "count" -> {
                val slot = s.slots.firstOrNull { it.id == g?.slot }
                val target = g?.target?.toInt()
                if (slot != null && target != null) {
                    val current = st.slots[slot.id].orEmpty()
                    if (current.size > target) {
                        val extra = current.lastOrNull { it !in fixed }
                        if (extra != null) return HintMove.Place(extra, null)
                    } else {
                        val t = free.firstOrNull { !it.distractor && Engine.matches(slot.accepts, it) }
                            ?: free.firstOrNull { Engine.matches(slot.accepts, it) }
                        if (t != null) return HintMove.Place(t.id, slot.id)
                    }
                }
            }
        }
        // fallback: any single action that solves the step
        for (t in s.tray) {
            for (dest in s.slots.map { it.id } + listOf<String?>(null)) {
                val next = try {
                    Engine.apply(s, st, Action.PlaceToken(t.id, dest))
                } catch (e: InvalidAction) {
                    continue
                }
                if (Engine.isSolved(s, next)) return HintMove.Place(t.id, dest)
            }
        }
        // last resort: a free useful token and a slot that accepts it
        val t = free.firstOrNull { !it.distractor } ?: return null
        val slot = bestSlotFor(t, null) ?: return null
        return HintMove.Place(t.id, slot)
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
