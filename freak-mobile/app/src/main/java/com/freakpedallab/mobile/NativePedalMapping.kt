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


    private val parameterSlots = mapOf(
        "Overdrive" to mapOf("Drive" to 0, "Tone" to 1, "Level" to 2),
        "Distorção" to mapOf("Gain" to 0, "Tone" to 1, "Level" to 2),
        "Fuzz" to mapOf("Fuzz" to 0, "Tone" to 1, "Volume" to 2),
        "Boost" to mapOf("Boost" to 0, "Level" to 1),
        "Chorus" to mapOf("Profundidade/posição MOD" to 0),
        "Flanger" to mapOf("Rate" to 0, "Depth" to 1, "Feedback" to 2, "Mix" to 3),
        "Phaser" to mapOf("Profundidade/posição MOD" to 0),
        "Tremolo" to mapOf("Rate" to 0, "Depth" to 1, "Level" to 3),
        "Vibrato" to mapOf("Rate" to 1, "Depth" to 0),
        "Delay" to mapOf("Time" to 0, "Feedback" to 1, "Mix" to 2),
        "Reverb" to mapOf("Reverb" to 0),
        "Compressor" to mapOf("Threshold" to 0, "Ratio" to 1, "Attack" to 2, "Release" to 3),
        "Wah-wah" to mapOf("Position" to 0, "Q" to 1),
        "Equalizador (EQ)" to mapOf("Bass" to 0, "Mid" to 1, "Treble" to 2),
        "Noise Gate / Suppressor" to mapOf("Threshold" to 0, "Attack" to 1, "Release" to 2),
        "Oitavador / Pitch Shifter" to mapOf("Mix" to 2)
    )

    /** Retorna o slot realmente consumido pelo DSP nativo; null = controle ainda sem implementação. */
    fun parameterSlot(effectName: String, controlName: String): Int? =
        parameterSlots[effectName]?.get(controlName)

    private val realtimeImplementedIds = (1..15).toSet()

    fun effectId(name: String): Int = ids[name] ?: 0
    fun supports(name: String): Boolean = effectId(name) != 0
    fun hasRealtimeImplementation(name: String): Boolean = effectId(name) in realtimeImplementedIds
    fun isTechnicalBypass(name: String): Boolean = effectId(name) in setOf(16, 17, 18)
}
