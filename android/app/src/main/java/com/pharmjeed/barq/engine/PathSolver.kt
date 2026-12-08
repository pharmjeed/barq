package com.pharmjeed.barq.engine

import com.pharmjeed.barq.content.Step
import com.pharmjeed.barq.content.pathPalette

/** Breadth-first search over (cell, visited checkpoints) — engine.py `path_shortest`. */
object PathSolver {
    private data class Node(val r: Int, val c: Int, val mask: Int, val prog: List<String>)

    private fun checkpointMask(s: Step, r: Int, c: Int): Int {
        var m = 0
        s.checkpoints.forEachIndexed { i, p -> if (p.r == r && p.c == c) m = m or (1 shl i) }
        return m
    }

    /** Mask of the checkpoints contained in [cells]. */
    fun maskOf(s: Step, cells: Set<Pair<Int, Int>>): Int {
        var m = 0
        s.checkpoints.forEachIndexed { i, p -> if (Pair(p.r, p.c) in cells) m = m or (1 shl i) }
        return m
    }

    /** A shortest full program from `start`, or null when none exists within maxCommands. */
    fun shortest(s: Step): List<String>? {
        val r = s.start?.r ?: 0
        val c = s.start?.c ?: 0
        return shortestFrom(s, r, c, checkpointMask(s, r, c), Engine.maxCommands(s))
    }

    /** A shortest command list from (r, c) with the checkpoints of [mask] already visited, using ≤ [budget] commands. */
    fun shortestFrom(s: Step, r0: Int, c0: Int, mask: Int, budget: Int): List<String>? {
        val target = s.target ?: return null
        val full = (1 shl s.checkpoints.size) - 1
        val pal = s.pathPalette()
        val queue = ArrayDeque<Node>()
        val seen = HashSet<Triple<Int, Int, Int>>()
        queue.addLast(Node(r0, c0, mask, emptyList()))
        seen.add(Triple(r0, c0, mask))
        while (queue.isNotEmpty()) {
            val n = queue.removeFirst()
            if (n.r == target.r && n.c == target.c && n.mask == full) return n.prog
            if (n.prog.size >= budget) continue
            for (cmd in pal) {
                val d = Engine.DIRS[cmd] ?: continue
                val nr = n.r + d.first
                val nc = n.c + d.second
                if (!Engine.inGrid(s, nr, nc) || Engine.isWall(s, nr, nc)) continue
                val nm = n.mask or checkpointMask(s, nr, nc)
                val key = Triple(nr, nc, nm)
                if (key !in seen) {
                    seen.add(key)
                    queue.addLast(Node(nr, nc, nm, n.prog + cmd))
                }
            }
        }
        return null
    }
}
