package com.freakpedallab.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UsbAudioRoutePolicyTest {
    private fun endpoint(id: Int, name: String, vararg rates: Int) =
        UsbAudioRoutePolicy.Endpoint(id, name, rates.toList())

    @Test fun prefersMatchingProductNames() {
        val input = endpoint(1, "Cube Baby", 44_100, 48_000)
        val output = endpoint(2, "cube baby", 48_000)
        val otherInput = endpoint(3, "Other USB", 48_000)
        val selected = UsbAudioRoutePolicy.pair(listOf(input, otherInput), listOf(output))
        assertEquals(1, selected?.input?.id)
        assertEquals(2, selected?.output?.id)
        assertEquals(48_000, selected?.sampleRate)
        assertFalse(selected!!.usedFallbackRate)
    }

    @Test fun singlePairCanUseFallbackRateWhenNoCommonRateIsAdvertised() {
        val selected = UsbAudioRoutePolicy.pair(
            listOf(endpoint(1, "USB IN", 44_100)),
            listOf(endpoint(2, "USB OUT", 96_000))
        )
        assertEquals(48_000, selected?.sampleRate)
        assertTrue(selected!!.usedFallbackRate)
    }

    @Test fun ambiguousEndpointsAreRejected() {
        val inputs = listOf(endpoint(1, "IN A", 48_000), endpoint(2, "IN B", 48_000))
        val outputs = listOf(endpoint(3, "OUT A", 48_000), endpoint(4, "OUT B", 48_000))
        assertNull(UsbAudioRoutePolicy.pair(inputs, outputs))
    }

    @Test fun prefers44100When48000IsNotCommon() {
        val selected = UsbAudioRoutePolicy.pair(
            listOf(endpoint(1, "USB", 44_100, 96_000)),
            listOf(endpoint(2, "usb", 44_100))
        )
        assertEquals(44_100, selected?.sampleRate)
        assertFalse(selected!!.usedFallbackRate)
    }
}
