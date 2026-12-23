package com.oneloneraven.deaftly.ocr.paddle

import android.content.res.AssetManager
import java.nio.ByteBuffer

internal class NativePaddleOcr {
    external fun create(
        assets: AssetManager,
        modelDirectory: String,
        detSide: Int,
        threads: Int,
        fp16: Boolean,
    ): Long

    external fun release(handle: Long)

    external fun recognise(
        handle: Long,
        pixels: ByteBuffer,
        widthHeightStrideRotation: IntArray,
    ): Int

    external fun geometry(handle: Long): FloatArray

    external fun texts(handle: Long): Array<String>

    external fun timings(handle: Long): DoubleArray

    private companion object {
        init {
            System.loadLibrary("deaftly_native")
        }
    }
}
