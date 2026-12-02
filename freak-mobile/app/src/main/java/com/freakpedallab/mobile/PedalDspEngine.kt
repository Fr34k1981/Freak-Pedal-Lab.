package com.freakpedallab.mobile

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Processador PCM mono em blocos. Não captura nem reproduz áudio:
 * será conectado ao backend Android/USB de baixa latência numa etapa posterior.
 * Mantenha a mesma instância entre blocos para preservar delays, LFOs e envelopes.
 */
internal class PedalDspEngine(private val sampleRate: Int = 48_000) {
    init { require(sampleRate >= 8_000) { "Taxa de amostragem inválida: $sampleRate" } }
    data class Node(val id: String, val effect: String, val enabled: Boolean = true,
                    val parameters: Map<String, Float> = emptyMap())
    private data class State(var phase: Double = 0.0, var index: Int = 0,
        var low: Float = 0f, var low2: Float = 0f, var previous: Float = 0f,
        var envelope: Float = 0f, var gate: Float = 1f, var loop: FloatArray = FloatArray(0),
        var loopSize: Int = 0, var loopPos: Int = 0)
    private val states = mutableMapOf<String, State>()
    private val delaySize = sampleRate * 2
    private val delays = mutableMapOf<String, FloatArray>()

    fun reset() { states.clear(); delays.clear() }

    fun processBlock(input: FloatArray, chain: List<Node>): FloatArray {
        var audio = input.copyOf()
        for (node in chain) if (node.enabled) {
            val state = states.getOrPut(node.id) { State() }
            val delay = delays.getOrPut(node.id) { FloatArray(delaySize) }
            audio = process(audio, node, state, delay)
        }
        for (i in audio.indices) {
            val sample = audio[i]
            audio[i] = if (sample.isFinite()) sample.coerceIn(-1f, 1f) else 0f
        }
        return audio
    }

    private fun value(n: Node, key: String, default: Float) =
        (n.parameters[key] ?: default).coerceIn(0f, 100f) / 100f

    private fun process(x: FloatArray, n: Node, s: State, d: FloatArray): FloatArray {
        val y = FloatArray(x.size)
        when (n.effect.lowercase()) {
            "overdrive", "distorção", "distortion", "fuzz" -> {
                val drive = when (n.effect.lowercase()) {
                    "overdrive" -> 1f + value(n, "Drive", 45f) * 9f
                    "fuzz" -> 2f + value(n, "Fuzz", 65f) * 22f
                    else -> 1f + value(n, "Gain", 65f) * 18f
                }
                val level = value(n, "Level", value(n, "Volume", 70f))
                for (i in x.indices) {
                    val z = if (n.effect.equals("Fuzz", true)) tanh(x[i] * drive * 2f) else tanh(x[i] * drive)
                    s.low += 0.08f * (z - s.low)
                    y[i] = s.low * (0.35f + level * 1.1f)
                }
            }
            "boost" -> for (i in x.indices) y[i] = x[i] * (1f + value(n,"Boost",50f)*3f) * (0.25f+value(n,"Level",75f)*1.25f)
            "chorus", "flanger", "vibrato" -> {
                val rate = 0.15 + value(n,"Rate",35f)*5.5
                val depth = value(n,"Depth",45f)
                val mix = value(n,"Mix",40f)
                val base = if (n.effect.equals("Flanger",true)) 2.5 else 17.0
                val span = if (n.effect.equals("Flanger",true)) 3.5 else 9.0
                for (i in x.indices) {
                    val ms = base + span*depth*(0.5+0.5*sin(s.phase))
                    val lag = (ms*sampleRate/1000).toInt().coerceIn(1,delaySize-1)
                    val wet = d[(s.index-lag+delaySize)%delaySize]
                    d[s.index] = x[i] + wet*value(n,"Feedback",25f)*0.5f
                    s.index=(s.index+1)%delaySize
                    y[i]=x[i]*(1f-mix)+wet*mix
                    s.phase += 2.0*PI*rate/sampleRate
                    if(s.phase>=2*PI)s.phase-=2*PI
                }
            }
            "phaser" -> for (i in x.indices) {
                val rate=0.1+value(n,"Rate",30f)*4
                val a=(0.08+value(n,"Depth",55f)*0.82*(0.5+0.5*sin(s.phase))).toFloat().coerceIn(0.01f,0.95f)
                val wet=-a*x[i]+s.low+a*s.previous
                s.previous=x[i]; s.low=wet
                val mix=value(n,"Mix",45f); y[i]=x[i]*(1-mix)+wet*mix
                s.phase+=2*PI*rate/sampleRate; if(s.phase>=2*PI)s.phase-=2*PI
            }
            "tremolo" -> for (i in x.indices) {
                val rate=0.5+value(n,"Rate",35f)*9.5
                y[i]=x[i]*(1f-value(n,"Depth",70f)*(0.5f-0.5f*sin(s.phase).toFloat()))
                s.phase+=2*PI*rate/sampleRate; if(s.phase>=2*PI)s.phase-=2*PI
            }
            "delay" -> {
                val lag=( (30+value(n,"Time",35f)*900)*sampleRate/1000).toInt().coerceIn(1,delaySize-1)
                val fb=value(n,"Feedback",35f)*0.88f; val mix=value(n,"Mix",35f)
                for(i in x.indices){val wet=d[(s.index-lag+delaySize)%delaySize];d[s.index]=x[i]+wet*fb;s.index=(s.index+1)%delaySize;y[i]=x[i]*(1-mix)+wet*mix}
            }
            "reverb" -> {
                val room=value(n,"Reverb",45f);val mix=value(n,"Mix",30f)
                // Taps são constantes: não alocar um novo array a cada amostra do áudio.
                val taps = intArrayOf(149,211,263,293)
                for(i in x.indices){var wet=0f;for(t in taps)wet+=d[(s.index-t+delaySize)%delaySize];wet*=0.25f;d[s.index]=x[i]+wet*(0.25f+room*0.68f);s.index=(s.index+1)%delaySize;y[i]=x[i]*(1-mix)+wet*mix}
            }
            "compressor" -> {
                val threshold=0.05f+value(n,"Threshold",45f)*0.009f;val ratio=1+value(n,"Ratio",55f)*9
                val attack=(1f/(sampleRate*(0.002f+value(n,"Attack",15f)*0.0008f))).coerceIn(0.00001f,1f)
                val release=(1f/(sampleRate*(0.01f+value(n,"Release",45f)*0.008f))).coerceIn(0.000001f,0.1f)
                for(i in x.indices){val level=abs(x[i]);s.envelope+=(if(level>s.envelope)attack else release)*(level-s.envelope);val comp=if(s.envelope>threshold)threshold+(s.envelope-threshold)/ratio else s.envelope;val gain=if(s.envelope>0.0001f)comp/s.envelope else 1f;y[i]=x[i]*gain*(0.7f+value(n,"Level",55f)*0.013f)}
            }
            "wah-wah", "wah" -> {
                val cutoff=350+value(n,"Position",50f)*2200;val a=(2*PI*cutoff/sampleRate).toFloat().coerceIn(0.001f,0.95f)
                for(i in x.indices){s.low+=a*(x[i]-s.low);y[i]=s.low+(x[i]-s.low)*(0.4f+value(n,"Q",60f)*1.4f)}
            }
            "equalizador (eq)", "equalizador", "eq" -> {
                val bass=0.5f+value(n,"Bass",50f);val mid=0.5f+value(n,"Mid",50f);val treble=0.5f+value(n,"Treble",50f)
                for(i in x.indices){s.low+=0.035f*(x[i]-s.low);s.low2+=0.22f*(x[i]-s.low2);y[i]=s.low*bass+(s.low2-s.low)*mid+(x[i]-s.low2)*treble}
            }
            "noise gate / suppressor", "noise gate / noise suppressor", "noise gate", "noise suppressor" -> {
                val threshold=0.002f+value(n,"Threshold",20f)*0.0015f
                val attack=(1f/(sampleRate*(0.01f+value(n,"Attack",10f)*0.0008f))).coerceIn(0.00001f,1f)
                val release=(1f/(sampleRate*(0.02f+value(n,"Release",35f)*0.006f))).coerceIn(0.000001f,0.1f)
                for(i in x.indices){val target=if(abs(x[i])>=threshold)1f else 0f;s.gate+=(if(target>s.gate)attack else release)*(target-s.gate);y[i]=x[i]*s.gate}
            }
            "oitavador / pitch shifter", "oitavador", "pitch shifter" -> {
                // Protótipo de oitava superior por retificação; algoritmo provisório, não é pitch shifting de estúdio.
                val mix=value(n,"Mix",45f);for(i in x.indices)y[i]=x[i]*(1-mix)+(abs(x[i])*2-0.5f).coerceIn(-1f,1f)*mix
            }
            "looper" -> {
                val recording=value(n,"Record",0f)>0.5f;val playing=value(n,"Play/Stop",100f)>0.5f
                if(recording){if(s.loop.isEmpty())s.loop=FloatArray(sampleRate*30);for(i in x.indices){if(s.loopSize<s.loop.size)s.loop[s.loopSize++]=x[i];y[i]=x[i]}}
                else if(playing&&s.loopSize>0){for(i in x.indices){y[i]=s.loop[s.loopPos];s.loopPos=(s.loopPos+1)%s.loopSize}}
                else x.copyInto(y)
            }
            "afinador (tuner)", "afinador", "tuner" -> x.copyInto(y)
            else -> x.copyInto(y)
        }
        return y
    }
}
