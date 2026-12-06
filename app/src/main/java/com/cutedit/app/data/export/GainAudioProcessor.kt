package com.cutedit.app.data.export

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Applies constant gain plus linear fade-in / fade-out envelopes to 16-bit PCM audio. It is
 * placed after a ToInt16PcmAudioProcessor in the export chain.
 */
@OptIn(UnstableApi::class)
class GainAudioProcessor(
    private val volume: Float,
    private val fadeInMs: Long,
    private val fadeOutMs: Long,
    private val totalDurationMs: Long,
) : BaseAudioProcessor() {

    private var framesProcessed = 0L
    private var sampleRate = 44_100
    private var channelCount = 2

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        sampleRate = inputAudioFormat.sampleRate
        channelCount = inputAudioFormat.channelCount
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        if (!inputBuffer.hasRemaining() || channelCount <= 0) return
        val size = inputBuffer.remaining()
        val input = inputBuffer.order(ByteOrder.nativeOrder())
        val output = replaceOutputBuffer(size).order(ByteOrder.nativeOrder())
        var samples = 0L
        while (input.remaining() >= 2) {
            val frameIndex = framesProcessed + samples / channelCount
            val gain = gainFor(frameIndex)
            val value = input.short.toInt()
            val scaled = (value * gain).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            output.putShort(scaled.toShort())
            samples++
        }
        output.flip()
        framesProcessed += samples / channelCount
    }

    override fun onFlush() {
        framesProcessed = 0L
    }

    override fun onReset() {
        framesProcessed = 0L
    }

    private fun gainFor(frameIndex: Long): Float {
        var gain = volume.coerceIn(0f, 1f)
        if (fadeInMs > 0) {
            val fadeFrames = fadeInMs * sampleRate / 1000
            if (fadeFrames > 0 && frameIndex < fadeFrames) {
                gain *= frameIndex.toFloat() / fadeFrames
            }
        }
        if (fadeOutMs > 0 && totalDurationMs > 0) {
            val totalFrames = totalDurationMs * sampleRate / 1000
            val fadeFrames = fadeOutMs * sampleRate / 1000
            val fadeStart = totalFrames - fadeFrames
            if (fadeFrames > 0 && frameIndex >= fadeStart) {
                gain *= ((totalFrames - frameIndex).toFloat() / fadeFrames).coerceIn(0f, 1f)
            }
        }
        return gain.coerceIn(0f, 1f)
    }
}
