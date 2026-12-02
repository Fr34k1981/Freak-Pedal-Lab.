package com.freakpedallab.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class ToneModelFileInspectorTest {
    private fun wav(channels: Int = 1, rate: Int = 48_000, bits: Int = 16, samples: Int = 512): ByteArray {
        val bytesPerSample = bits / 8
        val dataBytes = samples * channels * bytesPerSample
        val b = ByteBuffer.allocate(44 + dataBytes).order(ByteOrder.LITTLE_ENDIAN)
        fun tag(s: String) { b.put(s.toByteArray(Charsets.US_ASCII)) }
        tag("RIFF"); b.putInt(36 + dataBytes); tag("WAVE"); tag("fmt ")
        b.putInt(16); b.putShort(1); b.putShort(channels.toShort()); b.putInt(rate)
        b.putInt(rate * channels * bytesPerSample); b.putShort((channels * bytesPerSample).toShort())
        b.putShort(bits.toShort()); tag("data"); b.putInt(dataBytes)
        repeat(dataBytes) { b.put(0) }
        return b.array()
    }

    @Test fun acceptsMono48kPcmIrAndFlags512SampleCandidate() {
        val report = ToneModelFileInspector.inspect("cabinet.wav", wav())
        assertTrue(report.valid)
        assertEquals(48_000, report.sampleRate)
        assertEquals(512L, report.sampleCount)
        assertTrue(report.cubeBaby512SampleCandidate)
    }

    @Test fun rejectsStereoIr() {
        val report = ToneModelFileInspector.inspect("stereo.wav", wav(channels = 2))
        assertFalse(report.valid)
        assertTrue(report.summary.contains("mono"))
    }

    @Test fun rejectsUnsupportedSampleRate() {
        val report = ToneModelFileInspector.inspect("ir.wav", wav(rate = 96_000))
        assertFalse(report.valid)
    }

    @Test fun recognizesNamJsonStructureWithoutClaimingItWasLoaded() {
        val json = """{"version":"0.5.0","architecture":"WaveNet","config":{},"weights":[]}"""
        val report = ToneModelFileInspector.inspect("amp.nam", json.toByteArray())
        assertTrue(report.valid)
        assertEquals("WaveNet", report.architecture)
        assertTrue(report.summary.contains("não foi carregado"))
    }

    @Test fun rejectsTruncatedWav() {
        val report = ToneModelFileInspector.inspect("broken.wav", byteArrayOf(1, 2, 3))
        assertFalse(report.valid)
    }
}
