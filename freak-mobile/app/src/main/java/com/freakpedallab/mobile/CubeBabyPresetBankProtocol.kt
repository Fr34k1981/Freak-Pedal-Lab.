package com.freakpedallab.mobile

/**
 * Protocolo de leitura da memória A/B/C do Cube Baby.
 *
 * O mapa (memória 5, endereço 0, 48 bytes) foi documentado e exercitado
 * no projeto comunitário ToneHub Hardware Core. Esta classe só constrói
 * consulta SysEx e decodifica resposta: não contém operações de escrita.
 */
internal object CubeBabyPresetBankProtocol {
    const val MEMORY_BANK = 5
    const val BANK_ADDRESS = 0
    const val SLOT_SIZE = 16
    const val SLOT_COUNT = 3
    const val BANK_SIZE = SLOT_SIZE * SLOT_COUNT
    const val READ_COMMAND = 0x23

    data class PresetSlot(
        val name: String,
        val type: Int,
        val gain: Int,
        val tone: Int,
        val reverb: Int,
        val feedback: Int,
        val volume: Int,
        val time: Int,
        val mix: Int,
        val modulation: Int,
        val cabinet: Int,
        val irEnabled: Int,
        val delayEnabled: Int,
        val toneEnabled: Int,
        val trailing: ByteArray,
        val raw: ByteArray
    )

    data class PresetBank(val slots: List<PresetSlot>, val raw: ByteArray)

    /** Consulta somente leitura dos 3 presets; nenhum byte de memória é alterado. */
    fun buildReadRequest(): ByteArray {
        val content = ByteArray(8)
        content[0] = MEMORY_BANK.toByte()
        writeUInt32LE(content, 1, BANK_ADDRESS)
        content[5] = BANK_SIZE.toByte()
        return CubeBabySysExProtocol.buildFrame(READ_COMMAND, content)
    }

    fun decodeResponse(message: ByteArray): PresetBank? {
        val frame = CubeBabySysExProtocol.parseSysEx(message) ?: return null
        if (frame.command != READ_COMMAND || frame.data.size != 8 + BANK_SIZE) return null
        val memory = frame.data[0].toInt() and 0xFF
        val address = readUInt32LE(frame.data, 1)
        val length = (frame.data[5].toInt() and 0xFF) or
            ((frame.data[6].toInt() and 0xFF) shl 8) or
            ((frame.data[7].toInt() and 0xFF) shl 16)
        if (memory != MEMORY_BANK || address != BANK_ADDRESS.toLong() || length != BANK_SIZE) return null

        val bankBytes = frame.data.copyOfRange(8, 8 + BANK_SIZE)
        val slots = (0 until SLOT_COUNT).map { index ->
            val raw = bankBytes.copyOfRange(index * SLOT_SIZE, (index + 1) * SLOT_SIZE)
            fun u(offset: Int) = raw[offset].toInt() and 0xFF
            PresetSlot(
                name = listOf("A", "B", "C")[index],
                type = u(0),
                gain = u(1),
                tone = u(2),
                reverb = u(3),
                feedback = u(4),
                volume = u(5),
                time = u(6),
                mix = u(7),
                modulation = u(8),
                cabinet = u(9),
                irEnabled = u(10),
                delayEnabled = u(11),
                toneEnabled = u(12),
                trailing = raw.copyOfRange(13, 16),
                raw = raw
            )
        }
        return PresetBank(slots, bankBytes)
    }

    private fun writeUInt32LE(target: ByteArray, offset: Int, value: Int) {
        for (i in 0..3) target[offset + i] = ((value ushr (8 * i)) and 0xFF).toByte()
    }

    private fun readUInt32LE(source: ByteArray, offset: Int): Long =
        (source[offset].toLong() and 0xFF) or
            ((source[offset + 1].toLong() and 0xFF) shl 8) or
            ((source[offset + 2].toLong() and 0xFF) shl 16) or
            ((source[offset + 3].toLong() and 0xFF) shl 24)
}
