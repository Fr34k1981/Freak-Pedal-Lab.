package com.freakpedallab.mobile

/** Catálogo conceitual do Freak Pedal Lab. Compatibilidade não implica processamento ativo. */
internal object PedalEffectsCatalog {
    enum class Support { NATIVE, UTILITY, EXPANSION }
    data class Effect(
        val name: String,
        val summary: String,
        val description: String,
        val support: Support,
        val controls: List<String>
    )
    data class Group(val name: String, val effects: List<Effect>)

    private fun native(name: String, summary: String, description: String, vararg controls: String) =
        Effect(name, summary, description, Support.NATIVE, controls.toList())
    private fun expansion(name: String, summary: String, description: String, vararg controls: String) =
        Effect(name, summary, description, Support.EXPANSION, controls.toList())

    val groups = listOf(
        Group("Ganho e saturação", listOf(
            expansion("Overdrive", "Saturação leve e quente, como um amplificador valvulado no limite.", "Ideal para blues, rock clássico e para empurrar outro estágio de ganho.", "Drive", "Tone", "Level"),
            expansion("Distorção", "Ganho elevado, som encorpado e agressivo para rock e metal.", "Modelagem de clipping e equalização para diferentes níveis de agressividade.", "Gain", "Tone", "Level"),
            expansion("Fuzz", "Saturação densa, espessa e ruidosa, com caráter vintage.", "Clipping intenso e harmônicos marcantes; diferentes circuitos mudam bastante a resposta.", "Fuzz", "Tone", "Volume"),
            expansion("Boost", "Aumenta volume ou nível de sinal para destacar solos e passagens.", "Pode funcionar como aumento limpo de volume ou empurrar um estágio de saturação.", "Boost", "Level")
        )),
        Group("Modulação", listOf(
            native("Chorus", "Duplica o sinal com atraso e pequenas variações de afinação.", "A Cube Baby oferece Chorus dentro do bloco MOD; os parâmetros seguem o mapeamento específico do aparelho.", "Profundidade/posição MOD"),
            expansion("Flanger", "Cria uma varredura metálica e móvel no som.", "Combina sinal original e cópia com atraso variável e realimentação.", "Rate", "Depth", "Feedback", "Mix"),
            native("Phaser", "Produz uma oscilação suave e espacial nas frequências.", "A Cube Baby oferece Phaser dentro do bloco MOD; não é um pedal independente reordenável.", "Profundidade/posição MOD"),
            expansion("Tremolo", "Oscila o volume de forma rítmica.", "Modulação periódica de amplitude, sincronizável com andamento em uma implementação futura.", "Rate", "Depth", "Wave", "Level"),
            expansion("Vibrato", "Modula continuamente a altura das notas.", "Varia a afinação sem misturar necessariamente o sinal original.", "Rate", "Depth", "Mix")
        )),
        Group("Tempo e ambiência", listOf(
            native("Delay", "Repete as notas após um intervalo, criando ecos e texturas.", "A Cube Baby possui Delay com controles TIME, FB e MIX.", "Time", "Feedback", "Mix"),
            native("Reverb", "Simula reflexões de espaços e acrescenta profundidade.", "A Cube Baby possui controle de Reverb no bloco de ambiência.", "Reverb"),
            expansion("Looper", "Grava trechos tocados e os reproduz em ciclo.", "Exige captura e reprodução de áudio em tempo real; não é um recurso confirmado da Cube Baby padrão.", "Record", "Play/Stop", "Overdub", "Undo", "Clear")
        )),
        Group("Dinâmica, filtro e utilidade", listOf(
            expansion("Compressor", "Controla a diferença entre notas fortes e fracas e aumenta o sustain percebido.", "Processamento dinâmico com detector, threshold e razão de compressão.", "Threshold", "Ratio", "Attack", "Release", "Level"),
            expansion("Wah-wah", "Filtro controlado pelo pé que varre frequências e produz efeito vocal.", "Pode exigir pedal de expressão físico ou controle alternativo por tela.", "Position", "Q", "Range"),
            expansion("Equalizador (EQ)", "Ajusta o equilíbrio entre graves, médios e agudos.", "Equalização gráfica ou paramétrica para moldar o timbre.", "Bass", "Mid", "Treble", "Frequency"),
            Effect("Afinador (Tuner)", "Facilita afinar o instrumento com precisão e pode silenciar o sinal.", "A Cube Baby possui afinador nativo: mantenha B + C pressionados por aproximadamente 2 segundos.", Support.UTILITY, listOf("Referência de afinação", "Mute/Bypass")),
            expansion("Noise Gate / Suppressor", "Reduz ruído e chiado quando você não está tocando.", "Porta de ruído com limiar e tempos de abertura/fechamento.", "Threshold", "Attack", "Release"),
            expansion("Oitavador / Pitch Shifter", "Adiciona oitavas ou altera a altura em intervalos musicais.", "Processamento de pitch em tempo real; qualidade e latência dependem do motor de áudio.", "Interval", "Octave", "Mix", "Tracking")
        ))
    )
}
