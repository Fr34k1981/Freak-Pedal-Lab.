package com.freakpedallab.mobile

/**
 * Catálogo documentado do M-VAVE/Cuvave Cube Baby padrão.
 *
 * Os nomes são referências dos slots de fábrica descritos nos manuais.
 * Não representam uma cadeia DSP reordenável nem pedais independentes.
 * Os índices seguem os valores dos parâmetros do equipamento: TYPE 0..8
 * e CABINET 0..8 (0 = IR desligado; 1..8 = gabinetes).
 */
internal object CubeBabyCatalog {
    data class Preamp(val value: Int, val name: String, val family: String)
    data class Cabinet(val value: Int, val name: String, val description: String)

    val preamps = listOf(
        Preamp(0, "Power-Zone Clean", "Clean"),
        Preamp(1, "US Gold 100 Clean", "Clean"),
        Preamp(2, "Two Stone Coral OD", "Overdrive"),
        Preamp(3, "Doctor3 B", "Overdrive"),
        Preamp(4, "Cali JP A", "Overdrive"),
        Preamp(5, "Day Tripper OD", "Distortion"),
        Preamp(6, "Shittcow Dist", "Distortion"),
        Preamp(7, "Wo Stone Coral OD", "Distortion"),
        Preamp(8, "Mr Smith Dist", "Distortion")
    )

    val cabinets = listOf(
        Cabinet(0, "IR DESLIGADO", "Sem resposta de impulso"),
        Cabinet(1, "Line 6 Vetta", "Gabinete 1×12"),
        Cabinet(2, "Marshall 1960AV", "Gabinete 4×12"),
        Cabinet(3, "Marshall 1960A T75 / LA610", "Gabinete 4×12"),
        Cabinet(4, "VHT Deliverance", "Gabinete 2×12"),
        Cabinet(5, "Soldano", "Gabinete 2×12"),
        Cabinet(6, "Peavey 5150 + Mesa Oversized", "Gabinete 4×12"),
        Cabinet(7, "JSX KT77 + Mesa Stiletto", "AKG C1000 • 4×12"),
        Cabinet(8, "Diezel V30 SM57", "Soldano HR PowerAmp • 4×12")
    )

    const val TYPE_MAX = 8
    const val GAIN_MAX = 7
    const val TONE_MAX = 15
    const val MOD_MAX = 15
    const val TIME_MAX = 31
    const val FEEDBACK_MAX = 127
    const val MIX_MAX = 118
    const val REVERB_MAX = 15
    const val VOLUME_MAX = 127
    const val CABINET_MAX = 8
    const val MOD_OFF = 8

    fun modulationName(value: Int): String = when (value) {
        in 0..6 -> "CHORUS"
        7, 8 -> "DESLIGADO"
        else -> "PHASER"
    }
}
