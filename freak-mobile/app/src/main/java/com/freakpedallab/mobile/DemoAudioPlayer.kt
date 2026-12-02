package com.freakpedallab.mobile

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Three original, synthesized plucked-string demonstration phrases.
 * Audio is rendered locally by Android and passed through the same block DSP engine.
 * These are guitar-like synthesized tones, not recordings of a real guitar.
 */
internal object DemoGuitarClips {
    const val SAMPLE_RATE = 44_100
    val names = listOf("Clean • Arpejo", "Rock • Riff", "Lead • Melodia")

    fun create(index: Int): FloatArray {
        val notes = when (index) {
            1 -> listOf(
                listOf(82.41, 123.47, 164.81) to 0.42,
                listOf(82.41, 123.47, 164.81) to 0.22,
                listOf(98.00, 146.83, 196.00) to 0.42,
                listOf(110.00, 164.81, 220.00) to 0.42,
                listOf(82.41, 123.47, 164.81) to 0.62,
                listOf(98.00, 146.83, 196.00) to 0.42,
                listOf(110.00, 164.81, 220.00) to 0.42,
                listOf(82.41, 123.47, 164.81) to 0.72
            )
            2 -> listOf(
                listOf(329.63) to 0.30, listOf(392.00) to 0.22,
                listOf(440.00) to 0.42, listOf(493.88) to 0.30,
                listOf(440.00) to 0.22, listOf(392.00) to 0.42,
                listOf(329.63) to 0.30, listOf(293.66) to 0.62,
                listOf(329.63) to 0.30, listOf(392.00) to 0.22,
                listOf(440.00) to 0.42, listOf(587.33) to 0.72
            )
            else -> listOf(
                listOf(164.81) to 0.24, listOf(246.94) to 0.24,
                listOf(329.63) to 0.24, listOf(392.00) to 0.24,
                listOf(493.88) to 0.42, listOf(392.00) to 0.24,
                listOf(329.63) to 0.24, listOf(246.94) to 0.42,
                listOf(196.00) to 0.24, listOf(293.66) to 0.24,
                listOf(392.00) to 0.24, listOf(493.88) to 0.24,
                listOf(587.33) to 0.60
            )
        }
        val out = ArrayList<Float>()
        notes.forEachIndexed { noteIndex, (frequencies, duration) ->
            val count = (SAMPLE_RATE * duration).toInt()
            val note = FloatArray(count)
            frequencies.forEachIndexed { voice, frequency ->
                val pluck = pluck(frequency, count, 0x51A7 + index * 97 + noteIndex * 13 + voice)
                for (i in note.indices) note[i] += pluck[i] / frequencies.size
            }
            note.forEachIndexed { i, sample ->
                val attack = (i / (SAMPLE_RATE * 0.008f)).coerceIn(0f, 1f)
                out.add((sample * attack * 0.72f).coerceIn(-0.95f, 0.95f))
            }
            repeat((SAMPLE_RATE * 0.035).toInt()) { out.add(0f) }
        }
        return out.toFloatArray()
    }

    private fun pluck(frequency: Double, count: Int, seed: Int): FloatArray {
        val size = (SAMPLE_RATE / frequency).toInt().coerceAtLeast(2)
        val random = Random(seed)
        val ring = FloatArray(size) { random.nextFloat() * 2f - 1f }
        val result = FloatArray(count)
        var cursor = 0
        for (i in result.indices) {
            val next = (cursor + 1) % size
            val sample = (ring[cursor] + ring[next]) * 0.5f * 0.9965f
            ring[cursor] = sample
            result[i] = sample
            cursor = next
        }
        return result
    }
}

/** Android speaker/headphone playback of demo phrases processed in real time by PedalDspEngine. */
internal class DemoAudioPlayer {
    @Volatile private var running = false
    @Volatile private var currentTrack: AudioTrack? = null
    @Volatile private var effect = "Sem efeito"
    @Volatile private var intensity = 55
    private var worker: Thread? = null

    fun configure(selectedEffect: String, amount: Int) {
        effect = selectedEffect
        intensity = amount.coerceIn(0, 100)
    }

    @Synchronized fun play(clipIndex: Int) {
        stop()
        running = true
        worker = Thread {
            var track: AudioTrack? = null
            try {
                val minBytes = AudioTrack.getMinBufferSize(
                    DemoGuitarClips.SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_FLOAT
                )
                if (minBytes <= 0) throw IllegalStateException("Saída PCM Float não suportada pelo Android.")
                track = AudioTrack.Builder()
                    .setAudioAttributes(AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build())
                    .setAudioFormat(AudioFormat.Builder()
                        .setSampleRate(DemoGuitarClips.SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                        .build())
                    .setBufferSizeInBytes(maxOf(minBytes, 4096 * 4))
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
                currentTrack = track
                val phrase = DemoGuitarClips.create(clipIndex)
                val engine = PedalDspEngine(DemoGuitarClips.SAMPLE_RATE)
                val chunkSize = 512
                track.play()
                var position = 0
                while (running) {
                    val count = minOf(chunkSize, phrase.size - position)
                    if (count <= 0) {
                        position = 0
                        engine.reset()
                        continue
                    }
                    val block = phrase.copyOfRange(position, position + count)
                    val selected = effect
                    val chain = if (selected == "Sem efeito") emptyList() else listOf(
                        PedalDspEngine.Node(
                            id = "demo-$selected",
                            effect = selected,
                            enabled = true,
                            parameters = parametersFor(selected, intensity.toFloat())
                        )
                    )
                    val processed = engine.processBlock(block, chain)
                    val written = track.write(processed, 0, processed.size, AudioTrack.WRITE_BLOCKING)
                    if (written < 0) throw IllegalStateException("Falha na saída de áudio: código $written")
                    position += count
                }
            } catch (_: InterruptedException) {
            } catch (_: Exception) {
                // The UI remains usable; unsupported output is reported by the caller's next test.
            } finally {
                try { track?.pause() } catch (_: Exception) {}
                try { track?.flush() } catch (_: Exception) {}
                try { track?.release() } catch (_: Exception) {}
                if (currentTrack === track) currentTrack = null
                running = false
            }
        }.apply { name = "FreakDemoAudio"; start() }
    }

    @Synchronized fun stop() {
        running = false
    }

    fun isPlaying() = running

    /**
     * Cada pedal recebe somente os controles que realmente comandam seu algoritmo.
     * O slider representa intensidade, mas não pode empurrar todos os parâmetros
     * ao mesmo tempo: isso fazia efeitos diferentes soarem parecidos ou incorretos.
     */
    private fun parametersFor(name: String, amount: Float): Map<String, Float> {
        val a = amount.coerceIn(0f, 100f)
        return when (name.lowercase()) {
            "overdrive" -> mapOf("Drive" to a, "Tone" to 58f, "Level" to 76f)
            "distorção", "distortion" -> mapOf("Gain" to a, "Tone" to 55f, "Level" to 72f)
            "fuzz" -> mapOf("Fuzz" to a, "Tone" to 43f, "Volume" to 72f)
            "boost" -> mapOf("Boost" to a, "Level" to 75f)
            "chorus" -> mapOf("Rate" to 28f, "Depth" to a, "Mix" to 58f, "Feedback" to 8f)
            "flanger" -> mapOf("Rate" to 32f, "Depth" to a, "Mix" to 62f, "Feedback" to (12f + a * 0.35f))
            "phaser" -> mapOf("Rate" to 25f, "Depth" to a, "Mix" to 72f)
            "tremolo" -> mapOf("Rate" to 38f, "Depth" to a)
            "vibrato" -> mapOf("Rate" to 30f, "Depth" to a, "Mix" to 100f)
            "delay" -> mapOf("Time" to 42f, "Feedback" to 25f, "Mix" to a)
            "reverb" -> mapOf("Reverb" to 65f, "Mix" to a)
            "compressor" -> mapOf("Threshold" to (75f - a * 0.65f).coerceIn(8f, 75f),
                "Ratio" to (10f + a * 0.8f), "Attack" to 18f, "Release" to 42f, "Level" to 60f)
            "wah-wah", "wah" -> mapOf("Position" to a, "Q" to 72f)
            "equalizador (eq)", "equalizador", "eq" -> mapOf(
                "Bass" to (50f + (a - 50f) * 0.7f).coerceIn(0f, 100f),
                "Mid" to 50f, "Treble" to (50f + (a - 50f) * 0.7f).coerceIn(0f, 100f))
            "noise gate / suppressor", "noise gate / noise suppressor", "noise gate", "noise suppressor" ->
                mapOf("Threshold" to a, "Attack" to 12f, "Release" to 38f)
            "oitavador / pitch shifter", "oitavador", "pitch shifter" -> mapOf("Mix" to a)
            else -> emptyMap()
        }
    }
}
