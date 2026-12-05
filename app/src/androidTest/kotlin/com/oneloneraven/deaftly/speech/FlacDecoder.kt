package com.oneloneraven.deaftly.speech

import android.media.MediaCodec
import android.media.MediaExtractor
import java.io.File
import java.nio.ByteOrder

private const val TIMEOUT_MICROS = 10_000L
private const val PCM_SCALE = 32_768f

internal object FlacDecoder {
    fun decode(file: File): FloatArray {
        val extractor = MediaExtractor().apply { setDataSource(file.path) }
        val format = extractor.getTrackFormat(0)
        extractor.selectTrack(0)
        val codec = MediaCodec.createDecoderByType(checkNotNull(format.getString(android.media.MediaFormat.KEY_MIME)))
        codec.configure(format, null, null, 0)
        codec.start()
        val samples = ArrayList<Short>()
        val info = MediaCodec.BufferInfo()
        var inputDone = false
        var outputDone = false
        try {
            while (!outputDone) {
                if (!inputDone) inputDone = queueInput(extractor, codec)
                val index = codec.dequeueOutputBuffer(info, TIMEOUT_MICROS)
                if (index >= 0) {
                    val buffer = checkNotNull(codec.getOutputBuffer(index)).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                    repeat(info.size / 2) { samples += buffer.get() }
                    codec.releaseOutputBuffer(index, false)
                    outputDone = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
                }
            }
        } finally {
            codec.stop()
            codec.release()
            extractor.release()
        }
        return FloatArray(samples.size) { samples[it] / PCM_SCALE }
    }

    private fun queueInput(
        extractor: MediaExtractor,
        codec: MediaCodec,
    ): Boolean {
        val index = codec.dequeueInputBuffer(TIMEOUT_MICROS)
        if (index < 0) return false
        val size = extractor.readSampleData(checkNotNull(codec.getInputBuffer(index)), 0)
        val ended = size < 0
        if (ended) {
            codec.queueInputBuffer(index, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
        } else {
            codec.queueInputBuffer(index, 0, size, extractor.sampleTime, 0)
            extractor.advance()
        }
        return ended
    }
}
