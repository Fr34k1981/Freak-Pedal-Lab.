package com.freakpedallab.mobile

/** Implementação apenas do enquadramento SysEx documentado no editor comunitário Cube Baby AC. */
internal object CubeBabySysExProtocol {
    data class Frame(val command: Int, val data: ByteArray)

    private val magic = byteArrayOf(0x00, 0x59)

    fun buildInfoRequest(): ByteArray = buildFrame(0x11, byteArrayOf())

    fun buildFrame(command: Int, data: ByteArray): ByteArray {
        require(command in 0..0x7F) { "Comando MIDI inválido" }
        require(data.size <= 0xFFFFFF) { "Payload SysEx muito grande" }
        val raw = ByteArray(2 + 1 + 3 + data.size + 1)
        raw[0] = magic[0]
        raw[1] = magic[1]
        raw[2] = command.toByte()
        raw[3] = (data.size and 0xFF).toByte()
        raw[4] = ((data.size shr 8) and 0xFF).toByte()
        raw[5] = ((data.size shr 16) and 0xFF).toByte()
        data.copyInto(raw, 6)
        raw[raw.lastIndex] = checksum(data).toByte()
        val packed = pack7(raw)
        return byteArrayOf(0xF0.toByte()) + packed + byteArrayOf(0xF7.toByte())
    }

    fun parseSysEx(message: ByteArray): Frame? {
        if (message.size < 3 || message.first() != 0xF0.toByte() || message.last() != 0xF7.toByte()) return null
        val raw = unpack7(message.copyOfRange(1, message.size - 1))
        if (raw.size < 7 || raw[0] != magic[0] || raw[1] != magic[1]) return null
        val command = raw[2].toInt() and 0x7F
        val length = (raw[3].toInt() and 0xFF) or
            ((raw[4].toInt() and 0xFF) shl 8) or
            ((raw[5].toInt() and 0xFF) shl 16)
        if (length < 0 || raw.size < 7 + length) return null
        val data = raw.copyOfRange(6, 6 + length)
        if ((raw[6 + length].toInt() and 0xFF) != checksum(data)) return null
        return Frame(command, data)
    }

    fun pack7(data: ByteArray): ByteArray {
        val out = ArrayList<Byte>()
        var accumulator = 0
        var bits = 0
        for (byte in data) {
            accumulator = accumulator or ((byte.toInt() and 0xFF) shl bits)
            bits += 8
            while (bits >= 7) {
                out.add((accumulator and 0x7F).toByte())
                accumulator = accumulator ushr 7
                bits -= 7
            }
        }
        if (bits > 0) out.add((accumulator and 0x7F).toByte())
        return out.toByteArray()
    }

    fun unpack7(data: ByteArray): ByteArray {
        val out = ArrayList<Byte>()
        var accumulator = 0
        var bits = 0
        for (byte in data) {
            accumulator = accumulator or ((byte.toInt() and 0x7F) shl bits)
            bits += 7
            while (bits >= 8) {
                out.add((accumulator and 0xFF).toByte())
                accumulator = accumulator ushr 8
                bits -= 8
            }
        }
        return out.toByteArray()
    }

    private fun checksum(data: ByteArray): Int = data.fold(0) { sum, byte ->
        (sum + (byte.toInt() and 0xFF)) and 0xFF
    }.inv() and 0xFF
}
