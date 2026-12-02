package com.freakpedallab.mobile

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CubeBabySysExProtocolTest {
    private fun hex(value: String): ByteArray =
        value.trim().split(Regex("\\s+")).map { it.toInt(16).toByte() }.toByteArray()

    @Test
    fun infoRequestMatchesCapturedCubeBabyFrame() {
        assertArrayEquals(
            hex("F0 00 32 45 00 00 00 40 7F F7"),
            CubeBabySysExProtocol.buildInfoRequest()
        )
    }

    @Test
    fun sevenBitPackingRoundTripsEveryByteValue() {
        val source = ByteArray(256) { it.toByte() }
        assertArrayEquals(source, CubeBabySysExProtocol.unpack7(CubeBabySysExProtocol.pack7(source)))
        assertTrue(CubeBabySysExProtocol.pack7(source).all { (it.toInt() and 0x80) == 0 })
    }

    @Test
    fun capturedIdentifyResponseParsesWithValidChecksum() {
        val response = hex(
            "F0 00 32 45 58 01 00 40 29 49 1C 0D 7A 54 65 50 3A 62 4A 09 0A 26 2C 1E " +
                "10 20 40 00 01 12 60 04 0A 15 2C 5C 40 11 43 07 F7"
        )
        val frame = CubeBabySysExProtocol.parseSysEx(response)
        assertNotNull(frame)
        assertEquals(0x11, frame!!.command)
        assertTrue(String(frame.data, 0, 14, Charsets.US_ASCII).startsWith("SINCO-CubeBaby"))
    }

    @Test
    fun corruptedChecksumIsRejected() {
        val corrupted = CubeBabySysExProtocol.buildInfoRequest()
        corrupted[corrupted.lastIndex - 1] = (corrupted[corrupted.lastIndex - 1].toInt() xor 1).toByte()
        assertEquals(null, CubeBabySysExProtocol.parseSysEx(corrupted))
    }
}
