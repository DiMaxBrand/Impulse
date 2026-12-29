package eu.siacs.conversations.services

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** Render position and envelope share the AudioTrack sample clock. */
internal class CallSoundMixer(
    samples: Map<CallSoundCue, ShortArray>,
    private val fadeFrames: Int = 5760,
    matchCallToneLevel: Boolean = true,
) {
    private class Clip(val pcm: ShortArray, matchCallToneLevel: Boolean) {
        private val peak = pcm.maxOf { abs(it.toInt()) } / 32768.0
        // Use a fixed gain per clip so the original attack, decay and loop timing stay intact.
        // 0.60 peak leaves headroom near the legacy ToneGenerator's 60/100 setting.
        val gain = if (matchCallToneLevel && peak > 0) {
            val rms = sqrt(pcm.sumOf { it.toDouble() * it } / pcm.size) / 32768.0
            minOf(0.126 / rms, 0.60 / peak).coerceAtLeast(1.0)
        } else 1.0
        val scaledPeak = peak * gain
    }

    private class Voice(val cue: CallSoundCue, val clip: Clip, var gain: Double = 0.0,
        var frame: Int = 0, var from: Double = gain)

    private val clips = samples.mapValues { (cue, pcm) -> Clip(pcm, matchCallToneLevel && !cue.incoming) }
    private val voices = mutableListOf<Voice>()
    private var selected: CallSoundCue? = null
    private var remaining = 0
    private var duration = 1
    private var rank = 0
    private var terminal = false
    val audible: Boolean get() = voices.isNotEmpty()

    fun select(cue: CallSoundCue) {
        if (terminal || cue == selected || cue.rank < rank) return
        terminal = cue == CallSoundCue.ENDING
        rank = cue.rank
        selected = cue
        voices.removeAll { it.gain < 0.0001 }
        duration = if (voices.isEmpty()) (fadeFrames / 12).coerceAtLeast(1) else fadeFrames
        remaining = duration
        voices.forEach { it.from = it.gain }
        voices.add(Voice(cue, clips.getValue(cue)))
    }

    fun clear() {
        voices.clear()
    }

    fun render(destination: ShortArray) {
        for (index in destination.indices step 2) {
            val progress = (duration - remaining).toDouble() / duration
            val fadeOut = if (remaining == 0) 0.0 else cos(progress * PI / 2)
            val fadeIn = if (remaining == 0) 1.0 else sin(progress * PI / 2)
            var left = 0.0
            var right = 0.0
            var peakSum = 0.0
            val iterator = voices.iterator()
            while (iterator.hasNext()) {
                val voice = iterator.next()
                val pcm = voice.clip.pcm
                val isCurrent = voice.cue == selected
                voice.gain = if (isCurrent) fadeIn else voice.from * fadeOut
                if (!isCurrent && remaining == 0) {
                    iterator.remove()
                    continue
                }
                val gain = voice.gain * voice.clip.gain
                left += pcm[voice.frame] * gain
                right += pcm[voice.frame + 1] * gain
                peakSum += voice.gain * voice.clip.scaledPeak
                voice.frame += 2
                if (voice.frame == pcm.size) {
                    if (voice.cue.loop) voice.frame = 0 else iterator.remove()
                }
            }
            val scale = 1.0 / maxOf(1.0, peakSum)
            destination[index] = (left * scale).roundToInt().coerceIn(-32768, 32767).toShort()
            destination[index + 1] = (right * scale).roundToInt().coerceIn(-32768, 32767).toShort()
            if (remaining > 0) remaining--
        }
    }
}

enum class CallSoundCue(val rank: Int, val loop: Boolean) {
    DISCOVERING(1, true),
    CALLING(2, true),
    RINGING(3, true),
    BRIGHT(3, true),
    CALM(3, true),
    CONNECTING(4, true),
    ACCEPTED(5, false),
    ENDING(6, false);

    val incoming: Boolean get() = this == BRIGHT || this == CALM
}
