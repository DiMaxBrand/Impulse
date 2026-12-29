package eu.siacs.conversations.services

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Render position and envelope share the AudioTrack sample clock. */
internal class CallSoundMixer(private val samples: Map<CallSoundCue, ShortArray>, private val fadeFrames: Int = 5760) {
    private class Voice(val cue: CallSoundCue, var gain: Double, var frame: Int = 0, var from: Double = gain)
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
        voices.add(Voice(cue, 0.0))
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
            var totalGain = 0.0
            val iterator = voices.iterator()
            while (iterator.hasNext()) {
                val voice = iterator.next()
                val pcm = samples.getValue(voice.cue)
                val isCurrent = voice.cue == selected
                voice.gain = if (isCurrent) fadeIn else voice.from * fadeOut
                if (!isCurrent && remaining == 0) {
                    iterator.remove()
                    continue
                }
                val gain = voice.gain * voice.cue.volume
                left += pcm[voice.frame] * gain
                right += pcm[voice.frame + 1] * gain
                totalGain += gain
                voice.frame += 2
                if (voice.frame == pcm.size) {
                    if (voice.cue.loop) voice.frame = 0 else iterator.remove()
                }
            }
            val scale = 1.0 / maxOf(1.0, totalGain)
            destination[index] = (left * scale).roundToInt().coerceIn(-32768, 32767).toShort()
            destination[index + 1] = (right * scale).roundToInt().coerceIn(-32768, 32767).toShort()
            if (remaining > 0) remaining--
        }
    }
}

enum class CallSoundCue(val rank: Int, val loop: Boolean, val volume: Double) {
    DISCOVERING(1, true, 0.64),
    CALLING(2, true, 0.64),
    RINGING(3, true, 0.68),
    BRIGHT(3, true, 1.0),
    CALM(3, true, 1.0),
    CONNECTING(4, true, 0.64),
    ACCEPTED(5, false, 0.72),
    ENDING(6, false, 0.75);

    val incoming: Boolean get() = this == BRIGHT || this == CALM
}
