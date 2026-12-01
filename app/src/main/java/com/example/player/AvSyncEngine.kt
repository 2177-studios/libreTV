package com.example.player

import android.content.Context
import android.os.Handler
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.DefaultAudioTrackBufferSizeProvider
import androidx.media3.exoplayer.mediacodec.MediaCodecAdapter
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.video.MediaCodecVideoRenderer
import androidx.media3.exoplayer.video.VideoRendererEventListener
import java.nio.ByteBuffer
import kotlin.math.min

/**
 * AudioProcessor inserting a configurable, frame-aligned circular ring buffer delay (0..1000 ms)
 * into the decoded linear PCM pipeline before AudioTrack submission.
 *
 * When a broadcast stream or Bluetooth path causes the audio to play AHEAD of video ("son en avance"),
 * setting delayMs > 0 delays audio frames cleanly while feeding silence during buffer priming so
 * AudioTrack never underruns and ExoPlayer's MediaClock stays monotonically locked at 1.0x.
 */
@OptIn(UnstableApi::class)
class AudioSyncDelayProcessor(
    initialDelayMs: Int = 0
) : BaseAudioProcessor() {

    @Volatile
    var delayMs: Int = initialDelayMs.coerceIn(0, MAX_DELAY_MS)
        set(value) {
            field = value.coerceIn(0, MAX_DELAY_MS)
        }

    private var frameSize: Int = 0
    private var sampleRate: Int = 0
    private var silenceByte: Byte = 0
    private var ringBuffer: ByteArray = ByteArray(0)
    private var readIndex: Int = 0
    private var writeIndex: Int = 0
    private var bufferedBytes: Int = 0

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding == Format.NO_VALUE ||
            !Util.isEncodingLinearPcm(inputAudioFormat.encoding) ||
            inputAudioFormat.bytesPerFrame <= 0 ||
            inputAudioFormat.sampleRate <= 0
        ) {
            frameSize = 0
            sampleRate = 0
            ringBuffer = ByteArray(0)
            readIndex = 0
            writeIndex = 0
            bufferedBytes = 0
            return AudioProcessor.AudioFormat.NOT_SET
        }

        frameSize = inputAudioFormat.bytesPerFrame
        sampleRate = inputAudioFormat.sampleRate
        silenceByte = if (inputAudioFormat.encoding == C.ENCODING_PCM_8BIT) 0x80.toByte() else 0

        // Allocate 2 seconds of headroom (max 1s delay + large incoming buffer chunks)
        val capacityBytes = (sampleRate * 2).coerceAtLeast(1) * frameSize
        if (ringBuffer.size != capacityBytes) {
            ringBuffer = ByteArray(capacityBytes)
        }
        readIndex = 0
        writeIndex = 0
        bufferedBytes = 0
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining <= 0) return

        val currentFrameSize = frameSize
        if (currentFrameSize <= 0 || ringBuffer.isEmpty()) {
            val out = replaceOutputBuffer(remaining)
            out.put(inputBuffer)
            out.flip()
            return
        }

        val wholeBytes = (remaining / currentFrameSize) * currentFrameSize
        if (wholeBytes <= 0) return

        val targetDelayFrames = (delayMs.toLong() * sampleRate / 1000L).toInt()
        val targetDelayBytes = (targetDelayFrames * currentFrameSize)
            .coerceIn(0, ringBuffer.size - currentFrameSize)

        // Zero-copy fast path when delay is off and ring is already drained
        if (targetDelayBytes == 0 && bufferedBytes == 0) {
            val out = replaceOutputBuffer(wholeBytes)
            val originalLimit = inputBuffer.limit()
            inputBuffer.limit(inputBuffer.position() + wholeBytes)
            out.put(inputBuffer)
            inputBuffer.limit(originalLimit)
            out.flip()
            return
        }

        ensureCapacityForIncoming(wholeBytes)
        writeIntoRing(inputBuffer, wholeBytes)

        // If user lowered the delay slider while buffered, discard oldest stale frames instead of
        // sending a burst to AudioTrack (avoids speed-up glitches and audio lag)
        if (bufferedBytes > targetDelayBytes + wholeBytes) {
            val excessBytes = ((bufferedBytes - (targetDelayBytes + wholeBytes)) / currentFrameSize) * currentFrameSize
            if (excessBytes > 0) {
                advanceReadIndex(excessBytes)
            }
        }

        val availableRealBytes = (bufferedBytes - targetDelayBytes).coerceAtLeast(0)
        val realBytesToEmit = ((min(wholeBytes, availableRealBytes)) / currentFrameSize) * currentFrameSize
        val silenceBytesToEmit = wholeBytes - realBytesToEmit

        val out = replaceOutputBuffer(wholeBytes)
        if (silenceBytesToEmit > 0) {
            repeat(silenceBytesToEmit) {
                out.put(silenceByte)
            }
        }
        if (realBytesToEmit > 0) {
            readFromRing(out, realBytesToEmit)
        }
        out.flip()
    }

    override fun onQueueEndOfStream() {
        val currentFrameSize = frameSize
        if (bufferedBytes > 0 && currentFrameSize > 0) {
            val flushBytes = (bufferedBytes / currentFrameSize) * currentFrameSize
            if (flushBytes > 0) {
                val out = replaceOutputBuffer(flushBytes)
                readFromRing(out, flushBytes)
                out.flip()
            }
        }
    }

    override fun onFlush() {
        readIndex = 0
        writeIndex = 0
        bufferedBytes = 0
    }

    override fun onReset() {
        readIndex = 0
        writeIndex = 0
        bufferedBytes = 0
        frameSize = 0
        sampleRate = 0
        ringBuffer = ByteArray(0)
    }

    private fun ensureCapacityForIncoming(incomingBytes: Int) {
        val needed = bufferedBytes + incomingBytes
        if (needed <= ringBuffer.size) return

        // Expand ring buffer linearly preserving active buffered audio in contiguous order
        val newCap = ((needed + frameSize * 1024) / frameSize) * frameSize
        val expanded = ByteArray(newCap)
        if (bufferedBytes > 0) {
            val firstPart = min(bufferedBytes, ringBuffer.size - readIndex)
            System.arraycopy(ringBuffer, readIndex, expanded, 0, firstPart)
            val secondPart = bufferedBytes - firstPart
            if (secondPart > 0) {
                System.arraycopy(ringBuffer, 0, expanded, firstPart, secondPart)
            }
        }
        ringBuffer = expanded
        readIndex = 0
        writeIndex = bufferedBytes % newCap
    }

    private fun writeIntoRing(src: ByteBuffer, byteCount: Int) {
        val cap = ringBuffer.size
        val firstPart = min(byteCount, cap - writeIndex)
        src.get(ringBuffer, writeIndex, firstPart)
        val secondPart = byteCount - firstPart
        if (secondPart > 0) {
            src.get(ringBuffer, 0, secondPart)
        }
        writeIndex = (writeIndex + byteCount) % cap
        bufferedBytes += byteCount
    }

    private fun readFromRing(dst: ByteBuffer, byteCount: Int) {
        val cap = ringBuffer.size
        val firstPart = min(byteCount, cap - readIndex)
        dst.put(ringBuffer, readIndex, firstPart)
        val secondPart = byteCount - firstPart
        if (secondPart > 0) {
            dst.put(ringBuffer, 0, secondPart)
        }
        advanceReadIndex(byteCount)
    }

    private fun advanceReadIndex(byteCount: Int) {
        if (byteCount <= 0 || ringBuffer.isEmpty()) return
        val clamped = min(byteCount, bufferedBytes)
        readIndex = (readIndex + clamped) % ringBuffer.size
        bufferedBytes -= clamped
    }

    companion object {
        const val MAX_DELAY_MS = 1000
    }
}

/**
 * Custom RenderersFactory combining:
 * 1) Strict PCM AudioSink with tight hardware buffers (100-250ms) and AudioSyncDelayProcessor
 *    (zero offload / zero AudioTrack speed resampling skew).
 * 2) SyncableMediaCodecVideoRenderer capable of delaying video frame release cleanly in
 *    real time when audio lags behind video ("son en retard").
 * 3) Async MediaCodec buffer queueing + decoder fallback for smooth high-bitrate decoding.
 */
@OptIn(UnstableApi::class)
class SyncRenderersFactory(
    context: Context,
    private val audioDelayProcessor: AudioSyncDelayProcessor,
    private val videoDelayMsProvider: () -> Int
) : DefaultRenderersFactory(context) {

    init {
        setEnableDecoderFallback(true)
        forceEnableMediaCodecAsynchronousQueueing()
        setAllowedVideoJoiningTimeMs(5_000L)
    }

    override fun buildAudioSink(
        context: Context,
        enableFloatOutput: Boolean,
        enableAudioTrackPlaybackParams: Boolean
    ): AudioSink {
        val bufferSizeProvider = DefaultAudioTrackBufferSizeProvider.Builder()
            .setMinPcmBufferDurationUs(100_000)
            .setMaxPcmBufferDurationUs(250_000)
            .setPcmBufferMultiplicationFactor(2)
            .build()

        return DefaultAudioSink.Builder(context)
            .setEnableFloatOutput(false)
            .setEnableAudioTrackPlaybackParams(false)
            .setAudioTrackBufferSizeProvider(bufferSizeProvider)
            .setAudioProcessors(arrayOf(audioDelayProcessor))
            .build()
    }

    override fun buildVideoRenderers(
        context: Context,
        extensionRendererMode: Int,
        mediaCodecSelector: MediaCodecSelector,
        enableDecoderFallback: Boolean,
        eventHandler: Handler,
        eventListener: VideoRendererEventListener,
        allowedVideoJoiningTimeMs: Long,
        out: ArrayList<Renderer>
    ) {
        val videoRenderer = SyncableMediaCodecVideoRenderer(
            context = context,
            codecAdapterFactory = codecAdapterFactory,
            mediaCodecSelector = mediaCodecSelector,
            allowedJoiningTimeMs = allowedVideoJoiningTimeMs,
            enableDecoderFallback = enableDecoderFallback,
            eventHandler = eventHandler,
            eventListener = eventListener,
            maxDroppedFramesToNotify = MAX_DROPPED_VIDEO_FRAME_COUNT_TO_NOTIFY,
            videoDelayMsProvider = videoDelayMsProvider
        )
        out.add(videoRenderer)

        if (extensionRendererMode == EXTENSION_RENDERER_MODE_OFF) {
            return
        }
        // Keep base factory extension discovery behavior when extension renderers are requested
        val fallbackOut = ArrayList<Renderer>()
        super.buildVideoRenderers(
            context,
            extensionRendererMode,
            mediaCodecSelector,
            enableDecoderFallback,
            eventHandler,
            eventListener,
            allowedVideoJoiningTimeMs,
            fallbackOut
        )
        if (fallbackOut.size > 1) {
            out.addAll(fallbackOut.drop(1))
        }
    }
}

@OptIn(UnstableApi::class)
private class SyncableMediaCodecVideoRenderer(
    context: Context,
    codecAdapterFactory: MediaCodecAdapter.Factory,
    mediaCodecSelector: MediaCodecSelector,
    allowedJoiningTimeMs: Long,
    enableDecoderFallback: Boolean,
    eventHandler: Handler,
    eventListener: VideoRendererEventListener,
    maxDroppedFramesToNotify: Int,
    private val videoDelayMsProvider: () -> Int
) : MediaCodecVideoRenderer(
    context,
    codecAdapterFactory,
    mediaCodecSelector,
    allowedJoiningTimeMs,
    enableDecoderFallback,
    eventHandler,
    eventListener,
    maxDroppedFramesToNotify
) {
    override fun processOutputBuffer(
        positionUs: Long,
        elapsedRealtimeUs: Long,
        codec: MediaCodecAdapter?,
        buffer: ByteBuffer?,
        bufferIndex: Int,
        bufferFlags: Int,
        sampleCount: Int,
        bufferPresentationTimeUs: Long,
        isDecodeOnlyBuffer: Boolean,
        isLastBuffer: Boolean,
        format: Format
    ): Boolean {
        val delayMs = videoDelayMsProvider().coerceIn(0, AudioSyncDelayProcessor.MAX_DELAY_MS)
        val delayUs = delayMs * 1_000L
        val adjustedPositionUs = if (delayUs > 0L) {
            (positionUs - delayUs).coerceAtLeast(0L)
        } else {
            positionUs
        }

        return super.processOutputBuffer(
            adjustedPositionUs,
            elapsedRealtimeUs,
            codec,
            buffer,
            bufferIndex,
            bufferFlags,
            sampleCount,
            bufferPresentationTimeUs,
            isDecodeOnlyBuffer,
            isLastBuffer,
            format
        )
    }
}
