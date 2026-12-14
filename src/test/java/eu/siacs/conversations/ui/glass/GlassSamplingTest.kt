package eu.siacs.conversations.ui.glass

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class GlassSamplingTest {
    @Test fun calmSettingGatesFastScrollKeyboardAndJumpsAcrossBothLists() = runBlocking {
        val chat = GlassScrollMeter(this)
        val list = GlassScrollMeter(this)
        val original = GlassTuning.lessOften
        GlassPerformance.attach(chat)
        GlassPerformance.attach(list)
        try {
            GlassTuning.putLessOften(true)
            chat.sample(1.1f)
            chat.blur.snapTo(1f)
            list.sample(0f)
            assertTrue(GlassPerformance.lite)
            assertEquals(1f, GlassPerformance.scrollBlur, 0f)
            GlassTuning.putLessOften(false)
            assertFalse(GlassPerformance.lite)
            assertEquals(0f, GlassPerformance.scrollBlur, 0f)

            GlassTuning.putLessOften(true)
            chat.sample(0.7f)
            assertTrue(GlassPerformance.lite)
            chat.sample(0.5f)
            assertFalse(GlassPerformance.lite)
            list.keyboardMoving = true
            assertTrue(GlassPerformance.lite)
            list.keyboardMoving = false
            GlassPerformance.beginProgrammaticScroll()
            try {
                assertTrue(GlassPerformance.lite)
                GlassTuning.putLessOften(false)
                assertFalse(GlassPerformance.lite)
            } finally {
                GlassPerformance.endProgrammaticScroll()
            }
        } finally {
            GlassPerformance.detach(chat)
            GlassPerformance.detach(list)
            GlassTuning.putLessOften(original)
        }
        assertFalse(GlassPerformance.lite)
        assertEquals(0f, GlassPerformance.scrollBlur, 0f)
    }

    @Test fun accessibleSliderClampsAndSnapsToTheSameTicksAsMaterial() {
        val range = 0.85f..1.6f
        assertEquals(0.85f, sliderTarget(0.1f, range, 14)!!, 0.0001f)
        assertEquals(1.05f, sliderTarget(1.06f, range, 14)!!, 0.0001f)
        assertEquals(1.6f, sliderTarget(2f, range, 14)!!, 0.0001f)
        assertEquals(1.06f, sliderTarget(1.06f, range, 0)!!, 0f)
        assertNull(sliderTarget(Float.NaN, range, 14))
    }

    @Test fun simultaneousInkRequestsAreSpacedInsteadOfBurstingOnOneFrame() {
        val budget = GlassReadbackBudget()
        var time = 0L
        repeat(9) { index ->
            time += budget.waitMillis(time)
            assertEquals(index * 32L, time)
            budget.started(time)
        }
        assertEquals(0L, budget.waitMillis(1000L))
    }

    @Test fun surfaceUsesClearOpticsWithATranslucentLayerAndNoFogPass() {
        val surface = LiquidGlassStyle.Surface
        assertNull(surface.frost)
        assertTrue(surface.surfaceAlpha > 0f && surface.surfaceAlpha < 1f)
        assertEquals(LiquidGlassStyle.Button.blur, surface.blur)
        assertNotNull(LiquidGlassStyle.Menu.frost)
    }
}
