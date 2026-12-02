package com.freakpedallab.mobile

/** Fontes públicas e tipos de modelos para descoberta de timbres.
 * Esta biblioteca indexa referências; não afirma que os arquivos já são carregados pelo DSP.
 */
internal object ToneModelLibrary {
    data class Source(
        val name: String,
        val kind: String,
        val description: String,
        val compatibleEffects: List<String>,
        val format: String,
        val url: String,
        val status: String
    )

    val sources = listOf(
        Source(
            "TONE3000 • comunidade de timbres",
            "Biblioteca comunitária",
            "Catálogo comunitário de capturas e timbres compartilhados. É o primeiro lugar para procurar modelos de amplificadores e equipamentos.",
            listOf("Overdrive", "Distorção", "Fuzz", "Boost", "Amplificador"),
            "NAM e outros formatos publicados pelos autores",
            "https://www.tone3000.com/",
            "Pesquisa externa • importação ainda não integrada"
        ),
        Source(
            "TONE3000 API • integração oficial",
            "Catálogo e autenticação",
            "Integração oficial com OAuth 2.0 + PKCE para descoberta e acesso a modelos NAM e IR. O aplicativo deve usar o fluxo Select/Load Tone ou API autorizada, respeitar atribuição, licença, limites e termos. Chaves secretas nunca podem ser embutidas no APK.",
            listOf("Overdrive", "Distorção", "Fuzz", "Boost", "Amplificador", "IR / Cabinet"),
            "NAM A1/A2, IR WAV e outros formatos listados pela API",
            "https://www.tone3000.com/api",
            "API documentada • inspeção de arquivo local em desenvolvimento • OAuth/integração pendentes"
        ),
        Source(
            "Neural Amp Modeler (NAM)",
            "Modelagem neural",
            "Formato de captura neural voltado principalmente a amplificadores, pré-amplificadores e equipamentos não lineares. O arquivo de modelo não é um preset comum de pedal. O runtime precisa declarar suporte à arquitetura do arquivo: A1 ou A2.",
            listOf("Overdrive", "Distorção", "Fuzz", "Boost", "Amplificador"),
            ".nam • A1/A2 conforme runtime",
            "https://github.com/sdatkinson/NeuralAmpModelerCore",
            "Core C++ MIT identificado • inspeção NAM local • runtime Android/NDK pendente"
        ),
        Source(
            "GuitarML • PedalNetRT",
            "Modelagem neural de pedais",
            "Projeto de referência para modelos neurais de efeitos de guitarra, especialmente circuitos de saturação. A compatibilidade depende do modelo treinado e do runtime. Licença GPL-3.0: avaliar obrigações antes de incorporar código derivado.",
            listOf("Overdrive", "Distorção", "Fuzz"),
            "Modelos do ecossistema GuitarML",
            "https://github.com/GuitarML/PedalNetRT",
            "Referência técnica • runtime Android pendente • licença GPL-3.0"
        ),
        Source(
            "GuitarML • SmartAmpPro",
            "Modelagem de amplificadores",
            "Projeto de modelagem de amplificadores e timbres. Útil para estudar a cadeia amp/cab e comparar abordagens de captura.",
            listOf("Amplificador", "Pré-amplificador", "Distorção"),
            "Modelos do projeto",
            "https://github.com/GuitarML/SmartAmpPro",
            "Referência técnica • importação pendente"
        )
    )

    val effectFilters = listOf(
        "Todos", "Overdrive", "Distorção", "Fuzz", "Boost",
        "Chorus", "Flanger", "Phaser", "Tremolo", "Vibrato",
        "Delay", "Reverb", "Compressor", "Wah-wah", "Equalizador (EQ)",
        "Noise Gate / Suppressor", "Oitavador / Pitch Shifter", "Amplificador"
    )
}
