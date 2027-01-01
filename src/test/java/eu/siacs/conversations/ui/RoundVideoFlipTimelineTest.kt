package eu.siacs.conversations.ui

import java.io.RandomAccessFile
import java.util.UUID
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class RoundVideoFlipTimelineTest {
    @get:Rule val files = TemporaryFolder()

    @Test fun preservesMediaBytesAndRoundTripsIntervals() {
        val file = files.newFile("clip.mp4")
        val media = byteArrayOf(1, 2, 3, 4)
        val first = RoundVideoFlip(510, 600)
        val second = RoundVideoFlip(1500, 2100).offsetBy(300)
        file.writeBytes(media)
        RoundVideoFlipTimeline.append(file, listOf(second, first, second, RoundVideoFlip(-1, 10)))
        assertArrayEquals(media, file.readBytes().copyOfRange(0, media.size))
        assertEquals(listOf(first, second), RoundVideoFlipTimeline.read(file))
    }

    @Test fun readsLegacyPointMarkerAsAnInstantaneousFlip() {
        val file = files.newFile("legacy.mp4")
        val id = UUID.fromString("a7e42c2c-f4df-4ae2-90be-402aaf635fb1")
        RandomAccessFile(file, "rw").use {
            it.writeInt(28 + 64 * 4)
            it.writeInt(0x75756964)
            it.writeLong(id.mostSignificantBits)
            it.writeLong(id.leastSignificantBits)
            it.writeInt(1)
            it.writeInt(500)
            repeat(63) { _ -> it.writeInt(0) }
        }
        assertEquals(listOf(RoundVideoFlip(500, 500)), RoundVideoFlipTimeline.read(file))
    }

    @Test fun ignoresMissingOrCorruptBoxes() {
        val file = files.newFile("plain.mp4")
        assertEquals(emptyList<RoundVideoFlip>(), RoundVideoFlipTimeline.read(file))
        RoundVideoFlipTimeline.append(file, listOf(RoundVideoFlip(500, 1000)))
        val damaged = file.readBytes()
        damaged[8] = 0
        file.writeBytes(damaged)
        assertEquals(emptyList<RoundVideoFlip>(), RoundVideoFlipTimeline.read(file))
    }

    @Test fun rotationKeepsMovingWhileBlurCoversTheCameraSwitch() {
        val markers = listOf(RoundVideoFlip(500, 1100))
        assertEquals(0f, RoundVideoFlipTimeline.turnAt(markers, 350), 0f)
        assertEquals(0.5f, RoundVideoFlipTimeline.turnAt(markers, 425), 0.001f)
        assertEquals(1f, RoundVideoFlipTimeline.turnAt(markers, 500), 0f)
        assertEquals(-0.5f, RoundVideoFlipTimeline.turnAt(markers, 585), 0.001f)
        assertEquals(0f, RoundVideoFlipTimeline.turnAt(markers, 670), 0f)
        assertEquals(375, markers.single().coverFrameMs)
        assertEquals(0, RoundVideoFlip(30, 400).coverFrameMs)
        assertEquals(0f, RoundVideoFlipTimeline.blurAt(markers.single(), 375), 0f)
        assertEquals(1f, RoundVideoFlipTimeline.blurAt(markers.single(), 470), 0f)
        assertEquals(1f, RoundVideoFlipTimeline.blurAt(markers.single(), 1100), 0f)
        assertEquals(0.5f, RoundVideoFlipTimeline.blurAt(markers.single(), 1155), 0.001f)
        assertEquals(0f, RoundVideoFlipTimeline.blurAt(markers.single(), 1210), 0f)
    }

    @Test fun blurDoesNotRevealUntilPlaybackRendersTheHandoff() {
        val flip = RoundVideoFlip(500, 1100)
        assertEquals(1f, RoundVideoFlipTimeline.blurAt(flip, 1300, 1099), 0f)
        assertEquals(0.5f, RoundVideoFlipTimeline.blurAt(flip, 1300, 1155), 0.001f)
        assertEquals(0f, RoundVideoFlipTimeline.blurAt(flip, 1300, 1210), 0f)
    }

}
