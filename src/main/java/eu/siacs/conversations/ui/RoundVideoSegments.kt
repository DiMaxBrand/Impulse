package eu.siacs.conversations.ui

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import java.io.File
import java.nio.ByteBuffer

/** Append clips from the same CameraX session without re-encoding. */
internal fun joinRoundVideo(first: File, second: File, output: File): Int {
    val muxer = MediaMuxer(output.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
    try {
        val info = MediaMetadataRetriever()
        val durationUs: Long
        try {
            info.setDataSource(first.absolutePath)
            durationUs = requireNotNull(info.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)).toLong() * 1000
            val rotation = info.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toInt() ?: 0
            muxer.setOrientationHint(rotation)
        } finally {
            info.release()
        }
        val tracks = mutableMapOf<String, Int>()
        listOf(first, second).forEachIndexed { index, file ->
            val extractor = MediaExtractor()
            try {
                extractor.setDataSource(file.absolutePath)
                val sourceTracks = mutableMapOf<Int, Int>()
                for (track in 0 until extractor.trackCount) {
                    val format = extractor.getTrackFormat(track)
                    val mime = requireNotNull(format.getString(MediaFormat.KEY_MIME))
                    if (mime.startsWith("audio/") || mime.startsWith("video/")) {
                        sourceTracks[track] = if (index == 0) {
                            muxer.addTrack(format).also { tracks[mime] = it }
                        } else requireNotNull(tracks[mime])
                        extractor.selectTrack(track)
                    }
                }
                require(sourceTracks.isNotEmpty() && sourceTracks.size == tracks.size)
                if (index == 0) muxer.start()
                val bufferInfo = MediaCodec.BufferInfo()
                var buffer = ByteBuffer.allocateDirect(2 * 1024 * 1024)
                while (extractor.sampleTrackIndex >= 0) {
                    if (android.os.Build.VERSION.SDK_INT >= 28) {
                        val sampleSize = extractor.sampleSize.toInt()
                        if (sampleSize < 0) break
                        if (sampleSize > buffer.capacity()) buffer = ByteBuffer.allocateDirect(sampleSize)
                    }
                    buffer.clear()
                    val size = extractor.readSampleData(buffer, 0)
                    if (size < 0) break
                    bufferInfo.set(0, size, extractor.sampleTime + if (index == 0) 0L else durationUs,
                        extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC)
                    muxer.writeSampleData(sourceTracks.getValue(extractor.sampleTrackIndex), buffer, bufferInfo)
                    extractor.advance()
                }
            } finally {
                extractor.release()
            }
        }
        muxer.stop()
        return (durationUs / 1000).toInt()
    } finally {
        muxer.release()
    }
}
