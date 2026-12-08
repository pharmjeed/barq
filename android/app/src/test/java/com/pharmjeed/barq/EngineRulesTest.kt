package com.pharmjeed.barq

import com.pharmjeed.barq.content.ContentJson
import com.pharmjeed.barq.content.Matcher
import com.pharmjeed.barq.content.Step
import com.pharmjeed.barq.content.Token
import com.pharmjeed.barq.engine.Action
import com.pharmjeed.barq.engine.Engine
import com.pharmjeed.barq.engine.InvalidAction
import com.pharmjeed.barq.engine.StepState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** Matcher semantics and decoder edge cases seen in the real content (same rules as tools/engine.py). */
class EngineRulesTest {
    private val red = Token(id = "r1", emoji = "🍎", tags = listOf("red", "fruit"), value = 3.0)

    private fun step(json: String): Step = ContentJson.decodeFromString(Step.serializer(), json)

    @Test
    fun emptyIdsRejectEveryToken() {
        assertFalse(Engine.matches(Matcher(ids = emptyList()), red))
        val decoded = ContentJson.decodeFromString(Matcher.serializer(), """{"ids": []}""")
        assertNotNull(decoded.ids)
        assertFalse(Engine.matches(decoded, red))
    }

    @Test
    fun missingOrEmptyMatcherAcceptsAll() {
        assertTrue(Engine.matches(null, red))
        assertTrue(Engine.matches(Matcher(), red))
        assertTrue(Engine.matches(ContentJson.decodeFromString(Matcher.serializer(), "{}"), red))
        assertTrue(Engine.matches(Matcher(any = true), red))
    }

    @Test
    fun matcherShapes() {
        assertTrue(Engine.matches(Matcher(ids = listOf("x", "r1")), red))
        assertFalse(Engine.matches(Matcher(ids = listOf("x")), red))
        assertTrue(Engine.matches(Matcher(tags = listOf("red", "fruit")), red))
        assertFalse(Engine.matches(Matcher(tags = listOf("red", "blue")), red))
        assertTrue(Engine.matches(Matcher(anyTags = listOf("blue", "fruit")), red))
        assertFalse(Engine.matches(Matcher(anyTags = listOf("blue")), red))
        assertTrue(Engine.matches(Matcher(value = 3.0), red))
        assertFalse(Engine.matches(Matcher(value = 4.0), red))
        assertFalse(Engine.matches(Matcher(value = 3.0), Token(id = "n")))
    }

    @Test
    fun placeSlotWithEmptyIdsNeverAcceptsAToken() {
        val s = step(
            """{"type":"place","say":"ضع","layout":"bins",
               "slots":[{"id":"a","accepts":{"ids":[]}},{"id":"b"}],
               "tray":[{"id":"t1","emoji":"🍎"}],
               "goal":{"type":"allTokens"},
               "solution":[{"token":"t1","slot":"b"}]}""",
        )
        val st0 = Engine.initial(s)
        assertFalse(Engine.isSolved(s, st0))
        val inA = Engine.apply(s, st0, Action.PlaceToken("t1", "a"))
        assertTrue(Engine.isMismatched(s, "a", "t1"))
        assertFalse("a token in a slot with ids [] is a mismatch", Engine.isSolved(s, inA))
        val inB = Engine.apply(s, inA, Action.PlaceToken("t1", "b"))
        assertTrue(Engine.isSolved(s, inB))
        try {
            Engine.apply(s, st0, Action.PlaceToken("nope", "b"))
            fail("unknown token must be refused")
        } catch (e: InvalidAction) {
            // expected
        }
    }

    @Test
    fun ungradedChooseDecodesPromptAndAnswerButIgnoresTheAnswer() {
        val s = step(
            """{"type":"choose","say":"ماذا تتوقع؟","graded":false,"adaptation":"x","_note":"n",
               "prompt":{"say":"انظر"},"answer":["b"],
               "options":[{"id":"a","token":{"id":"a","emoji":"🍎","distractor":true},"value":3},
                          {"id":"b","token":{"id":"b","emoji":"🍌"},"value":5.5}],
               "hints":["١","٢"],
               "solution":[{"pick":"a"}]}""",
        )
        assertFalse(s.graded)
        assertEquals("انظر", s.prompt?.say)
        assertEquals(listOf("b"), s.answer)
        assertEquals(3.0, s.options[0].value ?: 0.0, 0.0001)
        assertTrue(s.options[0].token?.distractor == true)
        val r = Engine.replay(s)
        assertFalse(r.solvedAtStart)
        assertTrue("an ungraded choose is solved by any submitted choice", r.solvedAtEnd)
    }

    @Test
    fun gradedChooseNeedsTheAnswer() {
        val s = step(
            """{"type":"choose","say":"اختر","answer":["b"],
               "options":[{"id":"a"},{"id":"b"}],"solution":[{"pick":"b"}]}""",
        )
        val wrong = Engine.apply(s, Engine.initial(s), Action.Pick("a"))
        assertFalse(Engine.isSolved(s, wrong))
        val right = Engine.apply(s, wrong, Action.Pick("b"))
        assertTrue(Engine.isSolved(s, right))
    }

    @Test
    fun experimentCategoriesScaleDecodesAndZoneGoalWorks() {
        val s = step(
            """{"type":"experiment","say":"جرّب",
               "settings":[{"id":"s1","outcome":1},{"id":"s2","outcome":6.5}],
               "scale":{"kind":"categories","min":0,"max":10,
                        "zone":{"from":5,"to":8,"label":"مناسب"},
                        "categories":[{"value":1,"label":"قليل"},{"value":6,"label":"وسط"}]},
               "goal":{"zone":true},
               "solution":[{"run":"s2"}]}""",
        )
        val scale = s.scale
        assertNotNull(scale)
        assertEquals("categories", scale?.kind)
        assertEquals(2, scale?.categories?.size)
        assertEquals("مناسب", scale?.zone?.label)
        val r = Engine.replay(s)
        assertFalse(r.solvedAtStart)
        assertTrue(r.solvedAtEnd)
        val miss = Engine.apply(s, Engine.initial(s), Action.Run("s1"))
        assertFalse(Engine.isSolved(s, miss))
    }

    @Test
    fun pathNegativeIndicesFollowPythonLists() {
        val s = step(
            """{"type":"path","say":"امشِ","rows":1,"cols":4,"start":{"r":0,"c":0},"target":{"r":0,"c":3},
               "palette":["right","left"],"solution":[{"append":"right"},{"append":"right"},{"append":"right"}]}""",
        )
        var st = Engine.initial(s)
        st = Engine.apply(s, st, Action.PathAppend("right"))
        st = Engine.apply(s, st, Action.PathAppend("left"))
        st = Engine.apply(s, st, Action.PathRemoveAt(-1))
        assertEquals(listOf("right"), (st as StepState.Path).program)
        assertTrue(Engine.replay(s).solvedAtEnd)
        try {
            Engine.apply(s, st, Action.PathAppend("up"))
            fail("a command outside the palette must be refused")
        } catch (e: InvalidAction) {
            // expected
        }
    }
}
