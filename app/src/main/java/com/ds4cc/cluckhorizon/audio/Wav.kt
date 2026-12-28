package com.ds4cc.cluckhorizon.audio

import java.nio.ByteBuffer
import java.nio.ByteOrder

object Wav {
    /** 16-bit PCM RIFF file contents. */
    fun encode(pcm: ShortArray, rate: Int, channels: Int = 1): ByteArray {
        val bytes = pcm.size * 2
        val out = ByteBuffer.allocate(HEADER + bytes).order(ByteOrder.LITTLE_ENDIAN)
        out.put("RIFF".toByteArray()).putInt(36 + bytes).put("WAVE".toByteArray())
        out.put("fmt ".toByteArray()).putInt(16).putShort(1).putShort(channels.toShort())
        out.putInt(rate).putInt(rate * channels * 2).putShort((channels * 2).toShort()).putShort(16)
        out.put("data".toByteArray()).putInt(bytes)
        for (s in pcm) out.putShort(s)
        return out.array()
    }

    const val HEADER = 44
}
