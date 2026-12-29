package eu.siacs.conversations.services

import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import eu.siacs.conversations.R
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

/** Owned by a CallIntegration, including the proposal-to-RTP handoff. */
internal class ExperimentalCallSounds(private val context: Context, private val onFailure: Runnable) {
    private sealed interface Command {
        data class Cue(val cue: CallSoundCue) : Command
        data object Silence : Command
        data object Stop : Command
    }

    private val commands = LinkedBlockingQueue<Command>()
    @Volatile private var failed = false
    @Volatile private var closed = false
    @Volatile private var callFocusAllowed = true
    private var worker: Thread? = null
    private var highestRank = 0
    @Volatile private var incomingSilenced = false

    @Synchronized
    fun play(cue: CallSoundCue): Boolean {
        if (failed) return false
        if (closed || cue.rank <= highestRank || (cue.incoming && incomingSilenced)) return true
        highestRank = cue.rank
        if (cue != CallSoundCue.ENDING) claim()
        if (owner !== this) return true
        commands.offer(Command.Cue(cue))
        if (worker == null) worker = Thread(::run, "Impulse call sounds").apply { start() }
        return true
    }

    @Synchronized
    fun silence() {
        if (highestRank > CallSoundCue.BRIGHT.rank) return
        incomingSilenced = true
        commands.offer(Command.Silence)
    }

    fun onCallFocusChanged(granted: Boolean) {
        callFocusAllowed = granted
        if (!granted) commands.offer(Command.Silence)
    }

    @Synchronized
    fun close() {
        if (closed) return
        closed = true
        commands.offer(Command.Stop)
    }

    // Change ownership without holding another session's monitor.
    private fun claim() {
        synchronized(ownership) {
            if (owner !== this) {
                owner?.commands?.offer(Command.Stop)
                owner = this
            }
        }
    }

    private fun canPlay(audio: AudioManager, ringing: Boolean): Boolean {
        val notifications = context.getSystemService(NotificationManager::class.java)
        val filter = notifications.currentInterruptionFilter
        return audio.ringerMode == AudioManager.RINGER_MODE_NORMAL &&
            filter == NotificationManager.INTERRUPTION_FILTER_ALL &&
            audio.getStreamVolume(if (ringing) AudioManager.STREAM_RING else AudioManager.STREAM_VOICE_CALL) > 0
    }

    private fun run() {
        val audio = context.getSystemService(AudioManager::class.java)
        var track: AudioTrack? = null
        var focus: AudioFocusRequest? = null
        var incoming = false
        var terminal = false
        var playbackFailed = false
        var writtenFrames = 0L
        var checkPolicyAt = 0L
        var policyAllowsAudio = false
        fun releaseTrack(discard: Boolean) {
            val old = track
            track = null
            writtenFrames = 0L
            try {
                if (discard) {
                    old?.pause()
                    old?.flush()
                }
            } finally {
                old?.release()
                focus?.let(audio::abandonAudioFocusRequest)
                focus = null
            }
        }
        try {
            val mixer = CallSoundMixer(loadSamples(context))
            val buffer = ShortArray(480) // 5 ms of stereo PCM
            while (!closed && owner === this) {
                var command = if (mixer.audible) commands.poll() else commands.poll(30, TimeUnit.SECONDS)
                if (command == null && !mixer.audible) {
                    if (terminal) break
                    continue
                }
                while (command != null) {
                    when (command) {
                        Command.Stop -> return
                        Command.Silence -> {
                            mixer.clear()
                            releaseTrack(true)
                        }
                        is Command.Cue -> {
                            terminal = command.cue == CallSoundCue.ENDING
                            val ring = command.cue.incoming
                            if (ring != incoming) releaseTrack(true)
                            incoming = ring
                            checkPolicyAt = 0L
                            mixer.select(command.cue)
                        }
                    }
                    command = commands.poll()
                }
                if (!mixer.audible) continue
                val now = SystemClock.elapsedRealtime()
                if (now >= checkPolicyAt) {
                    policyAllowsAudio = canPlay(audio, incoming)
                    checkPolicyAt = now + 60L
                }
                if (!policyAllowsAudio || (incoming && incomingSilenced) || (!incoming && !callFocusAllowed)) {
                    mixer.clear()
                    releaseTrack(true)
                    if (terminal) break
                    continue
                }
                if (track == null) {
                    val attributes = AudioAttributes.Builder()
                        .setUsage(if (incoming) AudioAttributes.USAGE_NOTIFICATION_RINGTONE
                            else AudioAttributes.USAGE_VOICE_COMMUNICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
                    if (incoming) {
                        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                            .setAudioAttributes(attributes)
                            .setOnAudioFocusChangeListener({ change ->
                                if (change < 0) silence()
                            }, Handler(Looper.getMainLooper())).build()
                        check(audio.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                            "Android did not grant incoming ringtone audio focus"
                        }
                        focus = request
                    }
                    val minimum = AudioTrack.getMinBufferSize(
                        48000, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT,
                    )
                    check(minimum > 0) { "Unsupported call-tone audio configuration" }
                    val output = AudioTrack.Builder().setAudioAttributes(attributes)
                        .setAudioFormat(AudioFormat.Builder().setSampleRate(48000)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
                        .setBufferSizeInBytes(maxOf(minimum, buffer.size * 4))
                        .setTransferMode(AudioTrack.MODE_STREAM).build()
                    track = output
                    check(output.state == AudioTrack.STATE_INITIALIZED)
                    output.play()
                }
                val output = checkNotNull(track)
                mixer.render(buffer)
                check(output.write(buffer, 0, buffer.size, AudioTrack.WRITE_BLOCKING) == buffer.size)
                writtenFrames += buffer.size / 2
                if (!mixer.audible && commands.isEmpty()) {
                    // Drain only the last queued samples (one-shot tails).
                    val deadline = SystemClock.elapsedRealtime() + 150L
                    while (!closed && owner === this && commands.isEmpty() &&
                        (output.playbackHeadPosition.toLong() and 0xffffffffL) < writtenFrames &&
                        SystemClock.elapsedRealtime() < deadline) Thread.sleep(5)
                    if (commands.isEmpty()) {
                        releaseTrack(false)
                        if (terminal) break
                    }
                }
            }
        } catch (e: Exception) {
            failed = true
            playbackFailed = true
            Log.w("ImpulseCallSounds", "Experimental tone playback failed", e)
        } finally {
            runCatching { releaseTrack(true) }
            synchronized(ownership) { if (owner === this) owner = null }
            if (playbackFailed && !closed) Handler(Looper.getMainLooper()).post(onFailure)
        }
    }

    companion object {
        private val ownership = Any()
        private val resourceLock = Any()
        @Volatile private var owner: ExperimentalCallSounds? = null
        @Volatile private var bank: Map<CallSoundCue, ShortArray>? = null

        @JvmStatic fun shutdown() { owner?.close() }

        private fun loadSamples(context: Context): Map<CallSoundCue, ShortArray> = synchronized(resourceLock) {
            bank?.let { return@synchronized it }
            mapOf(
                CallSoundCue.DISCOVERING to R.raw.call_discovering,
                CallSoundCue.CALLING to R.raw.call_calling,
                CallSoundCue.RINGING to R.raw.call_remote_ringing,
                CallSoundCue.BRIGHT to R.raw.call_incoming_bright,
                CallSoundCue.CALM to R.raw.call_incoming_calm,
                CallSoundCue.CONNECTING to R.raw.call_connecting,
                CallSoundCue.ACCEPTED to R.raw.call_accepted,
                CallSoundCue.ENDING to R.raw.call_hang_up,
            ).mapValues { (_, resource) ->
                val bytes = context.resources.openRawResource(resource).use { it.readBytes() }
                val data = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
                require(data.getInt(0) == 0x46464952 && data.getInt(8) == 0x45564157)
                var offset = 12
                while (offset + 8 <= bytes.size) {
                    val size = data.getInt(offset + 4)
                    require(size >= 0 && size <= bytes.size - offset - 8)
                    if (data.getInt(offset) == 0x61746164) {
                        require(size > 0 && size % 4 == 0)
                        data.position(offset + 8)
                        return@mapValues ShortArray(size / 2).also { data.asShortBuffer().get(it) }
                    }
                    offset += 8 + size + (size and 1)
                }
                error("Missing PCM data chunk")
            }.also { bank = it }
        }
    }
}
