package com.pharmjeed.barq

import com.pharmjeed.barq.content.ContentJson
import com.pharmjeed.barq.content.ContentLoader
import com.pharmjeed.barq.content.JourneyFile
import com.pharmjeed.barq.content.Step
import com.pharmjeed.barq.engine.Engine
import com.pharmjeed.barq.engine.HintAdvisor
import com.pharmjeed.barq.engine.PathSolver
import kotlinx.serialization.builtins.ListSerializer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Replays every `solution` of every journey file with the Kotlin engine (same checks as tools/engine.py). */
class ContentReplayTest {

    /** Every journey listed in index.json that has a file must decode (no silent skipping here). */
    private fun journeys(): List<JourneyFile> {
        val index = ContentLoader.parseIndex(TestFiles.read("index.json") ?: throw AssertionError("index.json"))
        val out = ArrayList<JourneyFile>()
        for (id in index.journeys) {
            val text = TestFiles.read("journeys/$id.json") ?: continue
            val jf = try {
                ContentLoader.parseJourney(text)
            } catch (e: Exception) {
                throw AssertionError("journeys/$id.json does not decode: ${e.message}", e)
            }
            assertEquals("journey id of journeys/$id.json", id, jf.journey.id)
            out.add(jf)
        }
        return out
    }

    private fun checkStep(step: Step, where: String, failures: MutableList<String>) {
        try {
            val r = Engine.replay(step)
            if (step.graded && r.solvedAtStart) failures.add("$where: already solved at the start")
            if (!r.solvedAtEnd) failures.add("$where: solution does not solve the step")
        } catch (e: Exception) {
            failures.add("$where: solution failed: ${e.javaClass.simpleName} ${e.message}")
        }
    }

    @Test
    fun indexDecodes() {
        val index = ContentLoader.parseIndex(TestFiles.read("index.json") ?: throw AssertionError("index.json"))
        assertEquals(14, index.journeys.size)
        assertTrue("characters", index.characters.any { it.id == "barq" })
        assertTrue("characters", index.characters.any { it.id == "saif" })
        assertTrue("characters", index.characters.any { it.id == "layla" })
    }

    @Test
    fun journeyFilesHaveFiveGamesOfFiveLevels() {
        val all = journeys()
        assertTrue("at least one journey file", all.isNotEmpty())
        val ids = HashSet<String>()
        for (jf in all) {
            assertEquals("${jf.journey.id} games", 5, jf.games.size)
            for ((gi, g) in jf.games.withIndex()) {
                assertEquals("${jf.journey.id} game id", "${jf.journey.id}G${TestFiles.two(gi + 1)}", g.id)
                assertEquals("${g.id} levels", 5, g.levels.size)
                for ((li, lv) in g.levels.withIndex()) {
                    assertEquals("${g.id} level id", "${g.id}L${TestFiles.two(li + 1)}", lv.id)
                    assertTrue("${lv.id} duplicate", ids.add(lv.id))
                    assertTrue("${lv.id} has 1..3 steps", lv.steps.size in 1..3)
                    assertTrue("${lv.id} has a graded step", lv.steps.any { it.graded })
                }
            }
        }
    }

    @Test
    fun everySolutionReplays() {
        val failures = ArrayList<String>()
        var steps = 0
        for (jf in journeys()) {
            for (g in jf.games) {
                for (lv in g.levels) {
                    for ((si, st) in lv.steps.withIndex()) {
                        steps += 1
                        assertTrue("${lv.id}/step${si + 1} has a solution", st.solution.isNotEmpty())
                        checkStep(st, "${lv.id}/step${si + 1} (${st.type})", failures)
                    }
                }
            }
        }
        assertTrue("no steps found", steps > 0)
        assertTrue(failures.take(25).joinToString("\n", prefix = "${failures.size} failing steps:\n"), failures.isEmpty())
    }

    @Test
    fun stepExamplesReplay() {
        val tools = TestFiles.toolsDir() ?: return // the tools folder is optional for the app build
        val text = File(tools, "step_examples.json").readText(Charsets.UTF_8)
        val examples = ContentJson.decodeFromString(ListSerializer(Step.serializer()), text)
        assertTrue(examples.isNotEmpty())
        val failures = ArrayList<String>()
        for ((i, st) in examples.withIndex()) checkStep(st, "step_examples[$i] (${st.type})", failures)
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test
    fun everyPathHasAShortestSolutionAndHintsNeverThrow() {
        for (jf in journeys()) {
            for (g in jf.games) {
                for (lv in g.levels) {
                    for ((si, st) in lv.steps.withIndex()) {
                        if (st.type == Engine.TYPE_PATH) {
                            val sp = PathSolver.shortest(st)
                            assertNotNull("${lv.id}/step${si + 1}: path without a solution", sp)
                        }
                        // the «show one move» hint must work from the initial state (it never throws)
                        HintAdvisor.move(st, Engine.initial(st))
                        assertNotNull("${lv.id}/step${si + 1}: first hint", HintAdvisor.textFor(st, 1))
                    }
                }
            }
        }
    }

    @Test
    fun contentLoaderLoadsEveryJourney() {
        val c = TestFiles.content()
        assertEquals(journeys().size, c.journeys.size)
        for (jf in c.journeys) {
            for (g in jf.games) {
                assertEquals(jf.journey.id, c.journeyOfGame(g.id)?.id)
                for (lv in g.levels) assertEquals(g.id, c.gameOfLevel(lv.id)?.id)
            }
        }
    }
}
