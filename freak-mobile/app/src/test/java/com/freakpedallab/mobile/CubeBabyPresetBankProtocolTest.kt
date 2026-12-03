package com.freakpedallab.mobile

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class CubeBabyPresetBankProtocolTest {
    @Test
    fun readRequestTargetsOnlyTheThreePresetBankBytes() {
        val frame = CubeBabySysExProtocol.parseSysEx(CubeBabyPresetBankProtocol.buildReadRequest())
        assertNotNull(frame)
        assertEquals(CubeBabyPresetBankProtocol.READ_COMMAND, frame!!.command)
        assertEquals(8, frame.data.size)
        assertEquals(5, frame.data[0].toInt() and 0xFF)
        assertEquals(0, frame.data[1].toInt() and 0xFF)
        assertEquals(48, frame.data[5].toInt() and 0xFF)
        assertEquals(0, frame.data[6].toInt() and 0xFF)
        assertEquals(0, frame.data[7].toInt() and 0xFF)
    }

    @Test
    fun decodesThreePresetSlotsWithoutChangingTheirRawBytes() {
        val bank = ByteArray(48) { (it + 1).toByte() }
        val content = ByteArray(8 + bank.size)
        content[0] = 5
        content[5] = 48
        bank.copyInto(content, 8)
        val response = CubeBabySysExProtocol.buildFrame(0x23, content)

        val decoded = CubeBabyPresetBankProtocol.decodeResponse(response)
        assertNotNull(decoded)
        assertEquals(listOf("A", "B", "C"), decoded!!.slots.map { it.name })
        assertEquals(1, decoded.slots[0].type)
        assertEquals(17, decoded.slots[1].type)
        assertEquals(33, decoded.slots[2].type)
        assertArrayEquals(bank, decoded.raw)
        assertArrayEquals(bank.copyOfRange(16, 32), decoded.slots[1].raw)
    }

    @Test
    fun decodesPublishedCapturedPresetBankFixture() {
        val hex = "05030306056405070808010101000000050304064173185008080101010000000600030a59440b0a0805010101000000"
        val bankBytes = hex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        assertEquals(48, bankBytes.size)
        val content = ByteArray(8 + bankBytes.size)
        content[0] = 5
        content[5] = 48
        bankBytes.copyInto(content, 8)

        val decoded = CubeBabyPresetBankProtocol.decodeResponse(
            CubeBabySysExProtocol.buildFrame(0x23, content)
        )
        assertNotNull(decoded)
        val (a, b, c) = decoded!!.slots
        assertEquals(5, a.type)
        assertEquals(3, a.gain)
        assertEquals(100, a.volume)
        assertEquals(3, b.gain)
        assertEquals(115, b.volume)
        assertEquals(6, c.type)
        assertEquals(5, c.cabinet)
        assertArrayEquals(bankBytes, decoded.raw)
    }

    @Test
    fun rejectsWrongMemoryAddressOrLength() {
        val content = ByteArray(8 + 48)
        content[0] = 4
        content[5] = 48
        assertNull(CubeBabyPresetBankProtocol.decodeResponse(CubeBabySysExProtocol.buildFrame(0x23, content)))
    }

    @Test
    fun rejectsIdentityAndMalformedResponses() {
        assertNull(CubeBabyPresetBankProtocol.decodeResponse(CubeBabySysExProtocol.buildInfoRequest()))
        assertNull(CubeBabyPresetBankProtocol.decodeResponse(byteArrayOf(0xF0.toByte(), 0xF7.toByte())))
    }
}
