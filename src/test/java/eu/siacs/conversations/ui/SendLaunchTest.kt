package eu.siacs.conversations.ui

import androidx.compose.ui.geometry.Rect
import androidx.compose.animation.core.TargetBasedAnimation
import androidx.compose.animation.core.VectorConverter
import androidx.compose.runtime.mutableStateOf
import org.junit.Assert.*
import org.junit.Test

class SendLaunchTest {
    private val composer = Rect(30f, 700f, 330f, 760f)
    private val bubble = Rect(100f, 530f, 350f, 650f)

    @Test fun textAndSmallVoiceOriginsArriveAtExactDestination() {
        for (source in listOf(composer, Rect(40f, 710f, 83f, 729f))) {
            assertRect(source, SendLaunchMotion.rect(source, bubble, 0f, 3f))
            assertRect(bubble, SendLaunchMotion.rect(source, bubble, 1f, 3f))
            for (frame in 0..120) {
                val rect = SendLaunchMotion.rect(source, bubble, frame / 120f, 3f)
                assertTrue(rect.width.isFinite() && rect.width > 0f)
                assertTrue(rect.height.isFinite() && rect.height > 0f)
            }
        }
        assertTrue(SendLaunchMotion.DURATION_MS in 800..999)
    }

    @Test fun wobbleChangesDirectionButSettlesWithoutResidualOffset() {
        assertEquals(0f, SendLaunchMotion.wobble(0f, 60f), 0.001f)
        assertEquals(0f, SendLaunchMotion.wobble(1f, 60f), 0.001f)
        assertTrue(SendLaunchMotion.wobble(0.125f, 60f) > 0f)
        assertTrue(SendLaunchMotion.wobble(0.375f, 60f) < 0f)
        assertEquals(0f, SendLaunchMotion.material(0f), 0f)
        assertEquals(1f, SendLaunchMotion.material(1f), 0f)
        assertTrue(SendLaunchMotion.material(0.7f) in 0.1f..0.9f)
    }

    @Test fun spaceIsSharedOnlyWhenThereAreMessagesOnBothSides() {
        assertEquals(-60f to 60f, SendLaunchMotion.displacement(120f, true, true))
        assertEquals(-120f to 0f, SendLaunchMotion.displacement(120f, true, false))
        assertEquals(0f to 120f, SendLaunchMotion.displacement(120f, false, true))
        assertEquals(0f to 0f, SendLaunchMotion.displacement(120f, false, false))
    }

    @Test fun rapidSendPreservesCurrentVisualPositionsAndOldFlightCannotCancelNewOne() {
        val state = SendLaunchState()
        val tops = mutableStateOf(mapOf<Any, Float>("old" to 500f))
        state.rowTops = tops
        state.enqueue("first", "chat", composer, "one", false)
        val first = state.flights.single()
        tops.value = mapOf("old" to 440f)
        assertEquals(60f, state.offset("old"), 0f)
        state.enqueue("second", "chat", composer, "two", false)
        tops.value = mapOf("old" to 380f)
        assertEquals(120f, state.offset("old"), 0f)
        state.finish(first)
        assertTrue(state.contains("second"))
        assertEquals(120f, state.offset("old"), 0f)
        state.clear()
        assertTrue(state.flights.isEmpty())
        assertEquals(Rect.Zero, state.textOrigin)
        assertEquals(0f, state.offset("old"), 0f)
    }

    @Test fun missingIdentityOrGeometryAndDuplicateSendsDoNotLaunch() {
        val state = SendLaunchState()
        state.enqueue(null, "chat", composer, "one", false)
        state.enqueue("one", null, composer, "one", false)
        state.enqueue("one", "chat", Rect.Zero, "one", false)
        assertTrue(state.flights.isEmpty())
        state.enqueue("one", "chat", composer, "one", false)
        state.enqueue("one", "chat", composer, "one", false)
        assertEquals(1, state.flights.size)
    }

    @Test fun expressiveSpringCarriesComposerAndVoiceTimerToTheSameExactRow() {
        val spring = TargetBasedAnimation(SendLaunchMotion.expressiveSpring, Float.VectorConverter, 0f, 1f)
        for (source in listOf(composer, Rect(40f, 710f, 83f, 729f))) {
            assertRect(source, SendLaunchMotion.expressiveRect(source, bubble, 0f))
            for (frame in 0..120) {
                val progress = spring.getValueFromNanos(spring.durationNanos * frame / 120)
                val rect = SendLaunchMotion.expressiveRect(source, bubble, progress)
                assertTrue(rect.width.isFinite() && rect.width > 0f)
                assertTrue(rect.height.isFinite() && rect.height > 0f)
                // Expressive travels straight to its own bubble without the Glass wobble.
                assertEquals(source.center.x + (bubble.center.x - source.center.x) * progress, rect.center.x, 0.001f)
                if (frame == 120) assertRect(bubble, rect)
            }
        }
    }

    @Test fun sentDraftIsClearedEvenIfTheRowNeverAppearsAndCancellationLeavesTheNextDraftAlone() {
        val state = ConversationScreenState()
        state.sendLaunches.textOrigin = composer
        state.setInput("  one ")
        state.onTextSent("one", "first", "chat", fullEffects = true)
        assertEquals("", state.getInput())
        val first = state.sendLaunches.flights.single()
        assertEquals(0f, state.sendLaunches.hintAlpha(), 0f)
        assertEquals("one", first.sourceText)
        state.setInput("two")
        state.onTextSent("two", "second", "chat", fullEffects = true)
        assertEquals(listOf("one", "two"), state.sendLaunches.flights.map { it.sourceText })
        state.setInput("three")
        state.sendLaunches.finish(first)
        state.sendLaunches.clear()
        assertEquals(1f, state.sendLaunches.hintAlpha(), 0f)
        assertEquals("three", state.getInput())
    }

    @Test fun noMotionMissingGeometryAndAStaleCallbackNeverLaunch() {
        val state = ConversationScreenState()
        state.setInput("one")
        state.onTextSent("one", "first", "chat", fullEffects = true)
        assertEquals("", state.getInput())
        state.sendLaunches.textOrigin = composer
        state.setInput("two")
        state.onTextSent("one", "first", "chat", fullEffects = true)
        assertEquals("two", state.getInput())
        state.onTextSent("two", "second", "chat", fullEffects = false)
        assertEquals("", state.getInput())
        assertTrue(state.sendLaunches.flights.isEmpty())
    }

    private fun assertRect(expected: Rect, actual: Rect) {
        assertEquals(expected.left, actual.left, 0.001f)
        assertEquals(expected.top, actual.top, 0.001f)
        assertEquals(expected.right, actual.right, 0.001f)
        assertEquals(expected.bottom, actual.bottom, 0.001f)
    }
}
