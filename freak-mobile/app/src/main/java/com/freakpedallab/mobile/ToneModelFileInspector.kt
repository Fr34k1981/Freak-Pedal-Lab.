package com.freakpedallab.mobile

import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Inspeção local e sem execução de modelos NAM ou IR. */
internal object ToneModelFileInspector {
    data class Report(
        val valid: Boolean,
        val format: String,
        val summary: String,
        val sampleRate: Int? = null,
        val channels: Int? = null,
        val bitDepth: Int? = null,
        val sampleCount: Long? = null,
        val architecture: String? = null,
        val cubeBaby512SampleCandidate: Boolean = false
    )

    private const val MAX_FILE_BYTES = 128L * 1024L * 1024L

    fun inspect(fileName: String, bytes: ByteArray): Report {
        if (bytes.isEmpty()) return Report(false, "desconhecido", "Arquivo vazio.")
        if (bytes.size.toLong() > MAX_FILE_BYTES) {
            return Report(false, "desconhecido", "Arquivo excede o limite de inspeção de 128 MiB.")
        }
        return when (fileName.substringAfterLast('.', "").lowercase()) {
            "wav" -> inspectWav(bytes)
            "nam" -> inspectNam(bytes)
            else -> Report(false, "desconhecido", "Formato não reconhecido. Esta etapa aceita .wav (IR) e .nam (NAM).")
        }
    }

    private fun inspectNam(bytes: ByteArray): Report {
        val text = bytes.toString(Charsets.UTF_8).trim()
        if (!text.startsWith("{") || !text.endsWith("}")) {
            return Report(false, "NAM", "O arquivo não parece conter um documento JSON NAM.")
        }
        fun hasKey(key: String) = Regex("\\\"$key\\\"\\s*:").containsMatchIn(text)
        if (!hasKey("architecture") || !hasKey("weights") || !hasKey("config")) {
            return Report(false, "NAM", "JSON incompleto: cabeçalho, arquitetura, configuração ou pesos não identificados.")
        }
        val architecture = Regex("\\\"architecture\\\"\\s*:\\s*\\\"([^\\\"]+)\\\"")
            .find(text)?.groupValues?.getOrNull(1)
        return Report(true, "NAM", "Estrutura NAM reconhecida. Modelo inspecionado, mas ainda não carregado nem executado no DSP.", architecture = architecture)
    }

    private fun inspectWav(bytes: ByteArray): Report {
        if (bytes.size < 44 || ascii(bytes, 0, 4) != "RIFF" || ascii(bytes, 8, 4) != "WAVE") {
            return Report(false, "WAV/IR", "Cabeçalho RIFF/WAVE inválido ou incompleto.")
        }
        var offset = 12
        var format = -1
        var channels = 0
        var sampleRate = 0
        var bits = 0
        var blockAlign = 0
        var dataSize = -1L
        while (offset + 8 <= bytes.size) {
            val chunkId = ascii(bytes, offset, 4)
            val chunkSize = u32(bytes, offset + 4)
            val body = offset + 8
            if (chunkSize > Int.MAX_VALUE || body.toLong() + chunkSize > bytes.size) {
                return Report(false, "WAV/IR", "Chunk WAV truncado ou com tamanho inválido.")
            }
            when (chunkId) {
                "fmt " -> if (chunkSize >= 16) {
                    format = u16(bytes, body)
                    channels = u16(bytes, body + 2)
                    sampleRate = u32(bytes, body + 4).toInt()
                    blockAlign = u16(bytes, body + 12)
                    bits = u16(bytes, body + 14)
                }
                "data" -> dataSize = chunkSize
            }
            offset = body + chunkSize.toInt() + (chunkSize.toInt() and 1)
        }
        if (format !in listOf(1, 3) || channels <= 0 || sampleRate <= 0 || blockAlign <= 0 || dataSize < 0) {
            return Report(false, "WAV/IR", "WAV sem chunks fmt/data válidos ou codificação não suportada.")
        }
        val supportedBits = if (format == 1) bits in listOf(16, 24, 32) else bits == 32
        if (!supportedBits) return Report(false, "WAV/IR", "Codificação não suportada: formato=$format, $bits bits.")
        if (channels != 1) return Report(false, "WAV/IR", "IR deve ser mono; canais encontrados: $channels.")
        if (sampleRate !in listOf(44_100, 48_000)) {
            return Report(false, "WAV/IR", "Taxa de amostragem não suportada nesta etapa: $sampleRate Hz.")
        }
        if (blockAlign <= 0 || dataSize % blockAlign != 0L) {
            return Report(false, "WAV/IR", "Alinhamento dos dados PCM inválido.")
        }
        val samples = dataSize / blockAlign
        if (samples !in 1..65_536) return Report(false, "WAV/IR", "Comprimento IR fora do limite de inspeção (1 a 65.536 amostras).")
        return Report(
            true, "WAV/IR",
            "IR WAV válido para inspeção local. Ainda não foi aplicado ao áudio.",
            sampleRate, channels, bits, samples,
            cubeBaby512SampleCandidate = samples == 512L
        )
    }

    private fun ascii(bytes: ByteArray, offset: Int, length: Int) =
        String(bytes, offset, length, Charsets.US_ASCII)
    private fun u16(bytes: ByteArray, offset: Int) =
        ByteBuffer.wrap(bytes, offset, 2).order(ByteOrder.LITTLE_ENDIAN).short.toInt() and 0xFFFF
    private fun u32(bytes: ByteArray, offset: Int) =
        ByteBuffer.wrap(bytes, offset, 4).order(ByteOrder.LITTLE_ENDIAN).int.toLong() and 0xFFFF_FFFFL
}
