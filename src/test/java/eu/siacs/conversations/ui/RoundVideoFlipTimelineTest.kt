package eu.siacs.conversations.ui

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class RoundVideoFlipTimelineTest {
    @get:Rule val files = TemporaryFolder()

    @Test fun preservesMediaBytesAndRoundTripsMarkers() {
        val file = files.newFile("clip.mp4")
        val media = byteArrayOf(1, 2, 3, 4)
        file.writeBytes(media)
        RoundVideoFlipTimeline.append(file, listOf(1500, 510, 1500, -1, 60001))
        assertArrayEquals(media, file.readBytes().copyOfRange(0, media.size))
        assertEquals(listOf(510, 1500), RoundVideoFlipTimeline.read(file))
    }

    @Test fun ignoresMissingOrCorruptBoxes() {
        val file = files.newFile("plain.mp4")
        assertEquals(emptyList<Int>(), RoundVideoFlipTimeline.read(file))
        RoundVideoFlipTimeline.append(file, listOf(500))
        val damaged = file.readBytes()
        damaged[8] = 0
        file.writeBytes(damaged)
        assertEquals(emptyList<Int>(), RoundVideoFlipTimeline.read(file))
    }

    @Test fun turnIsSymmetricAndPeaksAtTheMarker() {
        val markers = listOf(500, 1500)
        assertEquals(0f, RoundVideoFlipTimeline.turnAt(markers, 100), 0f)
        assertEquals(1f, RoundVideoFlipTimeline.turnAt(markers, 1500), 0f)
        assertEquals(RoundVideoFlipTimeline.turnAt(markers, 430),
            RoundVideoFlipTimeline.turnAt(markers, 570), 0f)
    }
}
