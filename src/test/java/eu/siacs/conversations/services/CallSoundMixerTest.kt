package eu.siacs.conversations.services

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CallSoundMixerTest {
    private val rate = 12
    private fun mixer() = CallSoundMixer(
        CallSoundCue.entries.associateWith { cue ->
            ShortArray(if (cue.loop) 30 else 38) { ((cue.ordinal + 1) * 100 + it).toShort() }
        },
        fadeFrames = rate,
        matchCallToneLevel = false,
    )
    private fun CallSoundMixer.frames(count: Int) = ShortArray(count * 2).also(::render)

    @Test fun loopKeepsOriginalPhaseAndDuplicateDoesNotRestart() {
        val mix = mixer()
        mix.select(CallSoundCue.DISCOVERING)
        val first = mix.frames(15)
        mix.select(CallSoundCue.DISCOVERING)
        val second = mix.frames(15)
        assertTrue(first.drop(2) == second.drop(2))
        assertTrue(second[0] > first[0])
    }

    @Test fun crossfadeKeepsPlayingPositionAndUsesEqualPower() {
        val mix = mixer()
        mix.select(CallSoundCue.DISCOVERING)
        mix.frames(5)
        mix.select(CallSoundCue.CALLING)
        val overlap = mix.frames(13)
        assertEquals(110, overlap[0].toInt())
        val expectedMidpoint = kotlin.math.round((122 + 212) / kotlin.math.sqrt(2.0)).toInt()
        assertEquals(expectedMidpoint, overlap[12].toInt())
        assertEquals(224, overlap[24].toInt())
    }

    @Test fun terminalIsReachableFromEveryStageAndCannotBeResurrected() {
        for (cue in CallSoundCue.entries - CallSoundCue.ENDING) {
            val mix = mixer()
            mix.select(cue)
            mix.frames(2)
            mix.select(CallSoundCue.ENDING)
            mix.select(cue)
            assertTrue(mix.frames(19).any { it != 0.toShort() })
            assertFalse(mix.audible)
            mix.select(CallSoundCue.ENDING)
            mix.select(CallSoundCue.CONNECTING)
            assertTrue(mix.frames(12).all { it == 0.toShort() })
        }
    }

    @Test fun newestCueCanInterruptAFadeWithoutResettingTheOldMix() {
        val interrupted = mixer()
        interrupted.select(CallSoundCue.DISCOVERING)
        interrupted.frames(2)
        interrupted.select(CallSoundCue.CALLING)
        val lastAudibleFrame = interrupted.frames(3)[4]
        interrupted.select(CallSoundCue.CONNECTING)
        interrupted.select(CallSoundCue.RINGING) // Late alert must not bring ringing back.
        val next = interrupted.frames(1)[0]
        assertTrue(kotlin.math.abs(next - lastAudibleFrame) <= 3)
        interrupted.frames(25)
        assertTrue(interrupted.audible)
    }

    @Test fun incomingVariantsSurviveDuplicatesAndReleaseIntoConnecting() {
        val bright = mixer()
        val calm = mixer()
        bright.select(CallSoundCue.BRIGHT)
        calm.select(CallSoundCue.CALM)
        assertTrue(bright.frames(15).toList() != calm.frames(15).toList())
        for (mix in listOf(bright, calm)) {
            mix.select(CallSoundCue.CONNECTING)
            mix.select(CallSoundCue.BRIGHT)
            mix.frames(13)
            assertEquals(626, mix.frames(1)[0].toInt())
        }
    }

    @Test fun successiveFullScaleOverlapsKeepHeadroom() {
        val mix = CallSoundMixer(
            CallSoundCue.entries.associateWith { ShortArray(300) { Short.MAX_VALUE } },
            fadeFrames = rate,
        )
        for (cue in listOf(CallSoundCue.BRIGHT, CallSoundCue.CONNECTING, CallSoundCue.ACCEPTED, CallSoundCue.ENDING)) {
            mix.select(cue)
            assertTrue(mix.frames(4).all { it >= 0 })
        }
    }

    @Test fun raisesQuietCallCuesAndPreservesIncomingVariantLevels() {
        val signals = CallSoundCue.entries.associateWith { ShortArray(60) { 1000 } }
        for (cue in listOf(CallSoundCue.DISCOVERING, CallSoundCue.CALLING, CallSoundCue.CONNECTING)) {
            val mix = CallSoundMixer(signals, fadeFrames = rate)
            mix.select(cue)
            mix.frames(2)
            assertEquals(4129, mix.frames(1)[0].toInt())
        }
        for (cue in listOf(CallSoundCue.BRIGHT, CallSoundCue.CALM)) {
            val mix = CallSoundMixer(signals, fadeFrames = rate)
            mix.select(cue)
            mix.frames(2)
            assertEquals(1000, mix.frames(1)[0].toInt())
        }
    }

    @Test fun acceptedPlaysOnceAndActiveTerminationStartsFromSilence() {
        val mix = mixer()
        mix.select(CallSoundCue.ACCEPTED)
        assertTrue(mix.frames(19).any { it != 0.toShort() })
        assertFalse(mix.audible)
        mix.select(CallSoundCue.ACCEPTED)
        assertFalse(mix.audible)
        mix.select(CallSoundCue.ENDING)
        assertEquals(0, mix.frames(1)[0].toInt())
        assertTrue(mix.frames(18).any { it != 0.toShort() })
    }
}
