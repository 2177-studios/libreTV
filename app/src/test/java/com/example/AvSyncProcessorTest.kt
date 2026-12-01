package com.example

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import com.example.player.AudioSyncDelayProcessor
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

@OptIn(UnstableApi::class)
class AvSyncProcessorTest {

    private fun pcmBuffer(values: ShortArray): ByteBuffer {
        val buf = ByteBuffer.allocateDirect(values.size * 2).order(ByteOrder.nativeOrder())
        values.forEach { buf.putShort(it) }
        buf.flip()
        return buf
    }

    private fun readShorts(buf: ByteBuffer): ShortArray {
        val ordered = buf.slice().order(ByteOrder.nativeOrder())
        val count = ordered.remaining() / 2
        return ShortArray(count) { ordered.getShort() }
    }

    @Test
    fun zeroDelay_passesFramesThroughDirectly() {
        val processor = AudioSyncDelayProcessor(initialDelayMs = 0)
        // 1000 Hz, mono, 16-bit PCM -> 1 frame == 1 ms == 2 bytes
        val format = AudioProcessor.AudioFormat(1000, 1, C.ENCODING_PCM_16BIT)
        val outFormat = processor.configure(format)
        assertEquals(format, outFormat)
        assertTrue(processor.isActive)
        processor.flush(AudioProcessor.StreamMetadata.DEFAULT)

        val input = shortArrayOf(11, 22, 33, 44, 55)
        processor.queueInput(pcmBuffer(input))

        val output = readShorts(processor.output)
        assertArrayEquals(input, output)
    }

    @Test
    fun positiveDelay_primesWithSilenceThenEmitsExactDelayedSamples() {
        val processor = AudioSyncDelayProcessor(initialDelayMs = 4) // 4 ms == 4 frames @ 1000 Hz
        val format = AudioProcessor.AudioFormat(1000, 1, C.ENCODING_PCM_16BIT)
        processor.configure(format)
        processor.flush(AudioProcessor.StreamMetadata.DEFAULT)

        // First 4 frames should emit 4 silence frames while buffering [10, 20, 30, 40]
        processor.queueInput(pcmBuffer(shortArrayOf(10, 20, 30, 40)))
        assertArrayEquals(shortArrayOf(0, 0, 0, 0), readShorts(processor.output))

        // Next 4 frames should emit buffered [10, 20, 30, 40] while buffering [50, 60, 70, 80]
        processor.queueInput(pcmBuffer(shortArrayOf(50, 60, 70, 80)))
        assertArrayEquals(shortArrayOf(10, 20, 30, 40), readShorts(processor.output))

        // Flushing discards stale ring samples cleanly
        processor.flush(AudioProcessor.StreamMetadata.DEFAULT)
        processor.queueInput(pcmBuffer(shortArrayOf(1, 2, 3, 4)))
        assertArrayEquals(shortArrayOf(0, 0, 0, 0), readShorts(processor.output))

        // Lowering delay back to 0 drops stale buffer cleanly and emits live samples immediately
        processor.delayMs = 0
        processor.queueInput(pcmBuffer(shortArrayOf(90, 100)))
        assertArrayEquals(shortArrayOf(90, 100), readShorts(processor.output))
    }

    @Test
    fun endOfStream_drainsRemainingDelayedFrames() {
        val processor = AudioSyncDelayProcessor(initialDelayMs = 3)
        val format = AudioProcessor.AudioFormat(1000, 1, C.ENCODING_PCM_16BIT)
        processor.configure(format)
        processor.flush(AudioProcessor.StreamMetadata.DEFAULT)

        processor.queueInput(pcmBuffer(shortArrayOf(7, 8, 9)))
        assertArrayEquals(shortArrayOf(0, 0, 0), readShorts(processor.output))

        processor.queueEndOfStream()
        assertArrayEquals(shortArrayOf(7, 8, 9), readShorts(processor.output))
    }
}
