package com.freakpedallab.mobile

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PedalDspEngineTest {
    @Test fun emptyChainIsTransparentAndDoesNotModifyInput() {
        val input = floatArrayOf(-0.8f, -0.1f, 0f, 0.2f, 0.9f)
        val original = input.copyOf()
        val output = PedalDspEngine().processBlock(input, emptyList())
        assertArrayEquals(original, output, 0.000001f)
        assertArrayEquals(original, input, 0.000001f)
    }

    @Test fun disabledPedalIsTransparent() {
        val input = FloatArray(256) { (it % 17 - 8) / 10f }
        val node = PedalDspEngine.Node("off", "distortion", enabled = false)
        assertArrayEquals(input, PedalDspEngine().processBlock(input, listOf(node)), 0.000001f)
    }

    @Test fun nonFiniteSamplesAreSilencedAndOutputIsBounded() {
        val input = floatArrayOf(Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY, 12f, -12f)
        val output = PedalDspEngine().processBlock(input, emptyList())
        assertArrayEquals(floatArrayOf(0f, 0f, 0f, 1f, -1f), output, 0.000001f)
        assertTrue(output.all { it.isFinite() && it in -1f..1f })
    }

    @Test fun distortionProducesFiniteBoundedSignal() {
        val input = FloatArray(4096) { kotlin.math.sin(it * 0.071).toFloat() * 0.8f }
        val node = PedalDspEngine.Node("drive", "distortion", parameters = mapOf("Gain" to 100f))
        val output = PedalDspEngine().processBlock(input, listOf(node))
        assertEquals(input.size, output.size)
        assertTrue(output.all { it.isFinite() && it in -1f..1f })
        assertTrue(output.zip(input.toList()).any { (a, b) -> kotlin.math.abs(a - b) > 0.05f })
    }

    @Test fun delayReturnsAnEchoAtConfiguredTime() {
        val engine = PedalDspEngine(48_000)
        val input = FloatArray(2_000)
        input[0] = 0.5f
        val delay = PedalDspEngine.Node(
            "delay", "delay",
            parameters = mapOf("Time" to 0f, "Feedback" to 50f, "Mix" to 100f)
        )
        val output = engine.processBlock(input, listOf(delay))
        assertTrue("O eco deve aparecer após aproximadamente 30 ms", output.drop(1_400).any { kotlin.math.abs(it) > 0.05f })
    }

    @Test fun resetRestoresDeterministicReverbState() {
        val input = FloatArray(2_048) { if (it == 0) 0.8f else 0f }
        val reverb = PedalDspEngine.Node("room", "reverb", parameters = mapOf("Mix" to 80f))
        val engine = PedalDspEngine()
        val first = engine.processBlock(input, listOf(reverb))
        engine.reset()
        val second = engine.processBlock(input, listOf(reverb))
        assertArrayEquals(first, second, 0.000001f)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsAnInvalidSampleRate() {
        PedalDspEngine(1_000)
    }
}
