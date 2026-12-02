package com.freakpedallab.mobile

/**
 * IDs estáveis compartilhados entre o catálogo Kotlin e o DSP C++.
 * 0 significa que o efeito não tem implementação nativa mapeada.
 */
internal object NativePedalMapping {
    private val ids = mapOf(
        "Overdrive" to 1,
        "Distorção" to 2,
        "Fuzz" to 3,
        "Boost" to 4,
        "Chorus" to 5,
        "Flanger" to 6,
        "Phaser" to 7,
        "Tremolo" to 8,
        "Vibrato" to 9,
        "Delay" to 10,
        "Reverb" to 11,
        "Compressor" to 12,
        "Wah-wah" to 13,
        "Equalizador (EQ)" to 14,
        "Noise Gate / Suppressor" to 15,
        "Oitavador / Pitch Shifter" to 16,
        "Looper" to 17,
        "Afinador (Tuner)" to 18
    )

    fun effectId(name: String): Int = ids[name] ?: 0
    fun supports(name: String): Boolean = effectId(name) != 0
}
