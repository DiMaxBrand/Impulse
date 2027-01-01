package eu.siacs.conversations.ui

import java.io.File
import java.io.RandomAccessFile
import java.util.UUID
import kotlin.math.abs

internal data class RoundVideoFlip(val closedAtMs: Int, val opensAtMs: Int) {
    val coverFrameMs: Int get() = (closedAtMs - 125).coerceAtLeast(0)

    fun offsetBy(ms: Int) = RoundVideoFlip(closedAtMs + ms, opensAtMs + ms)
}

/** A trailing ISO BMFF UUID box. Standard MP4 readers skip this private box. */
internal object RoundVideoFlipTimeline {
    private val id = UUID.fromString("a7e42c2c-f4df-4ae2-90be-402aaf635fb2")
    private val legacyId = UUID.fromString("a7e42c2c-f4df-4ae2-90be-402aaf635fb1")
    private const val boxType = 0x75756964 // uuid
    private const val maxMarkers = 64
    private const val boxBytes = 28 + maxMarkers * 8
    private const val legacyBoxBytes = 28 + maxMarkers * 4

    fun append(file: File, markers: List<RoundVideoFlip>) {
        val times = markers.filter(::valid).distinct().sortedBy { it.closedAtMs }.take(maxMarkers)
        if (times.isEmpty()) return
        RandomAccessFile(file, "rw").use { out ->
            val end = out.length()
            out.seek(end)
            try {
                out.writeInt(boxBytes)
                out.writeInt(boxType)
                out.writeLong(id.mostSignificantBits)
                out.writeLong(id.leastSignificantBits)
                out.writeInt(times.size)
                repeat(maxMarkers) {
                    val marker = times.getOrNull(it)
                    out.writeInt(marker?.closedAtMs ?: 0)
                    out.writeInt(marker?.opensAtMs ?: 0)
                }
            } catch (e: java.io.IOException) {
                out.setLength(end)
                throw e
            }
        }
    }

    fun read(file: File): List<RoundVideoFlip> = try {
        RandomAccessFile(file, "r").use {
            it.readBox(boxBytes, id, legacy = false) ?: it.readBox(legacyBoxBytes, legacyId, legacy = true)
        }.orEmpty()
    } catch (_: java.io.IOException) {
        emptyList()
    }

    private fun RandomAccessFile.readBox(size: Int, uuid: UUID, legacy: Boolean): List<RoundVideoFlip>? {
        if (length() < size) return null
        seek(length() - size)
        if (readInt() != size || readInt() != boxType ||
            readLong() != uuid.mostSignificantBits || readLong() != uuid.leastSignificantBits
        ) return null
        val count = readInt()
        if (count !in 1..maxMarkers) return null
        return List(count) {
            val closed = readInt()
            RoundVideoFlip(closed, if (legacy) closed else readInt())
        }.takeIf { values ->
            values.all(::valid) && values.zipWithNext().all { (a, b) -> a.opensAtMs <= b.closedAtMs }
        }
    }

    private fun valid(flip: RoundVideoFlip): Boolean =
        flip.closedAtMs in 1..60_000 && flip.opensAtMs in flip.closedAtMs..60_000

    fun turnAt(markers: List<RoundVideoFlip>, positionMs: Int): Float {
        var turn = 0f
        for (flip in markers) {
            val phase = when {
                positionMs < flip.closedAtMs ->
                    (1f - (flip.closedAtMs - positionMs) / 150f).coerceAtLeast(0f)
                positionMs > flip.closedAtMs ->
                    -(1f - (positionMs - flip.closedAtMs) / 170f).coerceAtLeast(0f)
                else -> 1f
            }
            if (abs(phase) > abs(turn)) turn = phase
        }
        // Reopen from the opposite edge, when the footage is already hidden.
        return turn * abs(turn) * (3f - 2f * abs(turn))
    }

    fun blurAt(flip: RoundVideoFlip, positionMs: Int, renderedPositionMs: Int = positionMs): Float {
        val opacity = minOf(
            (positionMs - (flip.closedAtMs - 125)) / 95f,
            1f - (minOf(positionMs, renderedPositionMs) - flip.opensAtMs) / 110f,
        ).coerceIn(0f, 1f)
        return opacity * opacity * (3f - 2f * opacity)
    }
}
