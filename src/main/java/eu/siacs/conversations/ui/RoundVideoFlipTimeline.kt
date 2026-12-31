package eu.siacs.conversations.ui

import java.io.File
import java.io.RandomAccessFile
import java.util.UUID
import kotlin.math.abs

/** A trailing ISO BMFF UUID box. Standard MP4 readers skip this private box. */
internal object RoundVideoFlipTimeline {
    private val id = UUID.fromString("a7e42c2c-f4df-4ae2-90be-402aaf635fb1")
    private const val boxType = 0x75756964 // uuid
    private const val maxMarkers = 64
    private const val boxBytes = 28 + maxMarkers * 4
    private const val halfTurnMs = 140

    fun append(file: File, markers: List<Int>) {
        val times = markers.filter { it in 1..60_000 }.distinct().sorted().take(maxMarkers)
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
                repeat(maxMarkers) { out.writeInt(times.getOrElse(it) { 0 }) }
            } catch (e: java.io.IOException) {
                out.setLength(end)
                throw e
            }
        }
    }

    fun read(file: File): List<Int> = try {
        RandomAccessFile(file, "r").use { input ->
            if (input.length() < boxBytes) return emptyList()
            input.seek(input.length() - boxBytes)
            if (input.readInt() != boxBytes || input.readInt() != boxType ||
                input.readLong() != id.mostSignificantBits || input.readLong() != id.leastSignificantBits
            ) return emptyList()
            val count = input.readInt()
            if (count !in 1..maxMarkers) return emptyList()
            List(count) { input.readInt() }.takeIf { values ->
                values.all { it in 1..60_000 } && values.zipWithNext().all { (a, b) -> a < b }
            }.orEmpty()
        }
    } catch (_: java.io.IOException) {
        emptyList()
    }

    fun turnAt(markers: List<Int>, positionMs: Int): Float {
        val distance = markers.minOfOrNull { abs(it - positionMs) } ?: return 0f
        val p = (1f - distance.toFloat() / halfTurnMs).coerceIn(0f, 1f)
        return p * p * (3f - 2f * p)
    }
}
