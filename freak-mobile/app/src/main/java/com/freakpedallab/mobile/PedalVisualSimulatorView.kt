package com.freakpedallab.mobile

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View
import kotlin.math.PI
import kotlin.math.sin

/**
 * Osciloscópio de demonstração: gera uma senoide sintética e compara a forma
 * original com a saída do PedalDspEngine. Não representa áudio capturado.
 */
internal class PedalVisualSimulatorView(context: Context) : View(context) {
    private val inputPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF28CDFF.toInt(); style = Paint.Style.STROKE; strokeWidth = 3.2f
    }
    private val outputPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFBE41FF.toInt(); style = Paint.Style.STROKE; strokeWidth = 3.2f
    }
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF34394F.toInt(); style = Paint.Style.STROKE; strokeWidth = 1f
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFE8EAF5.toInt(); textSize = 27f; style = Paint.Style.FILL
    }
    private var effect = "Overdrive"
    private var intensity = 55
    private val input = FloatArray(8192)
    private var output = FloatArray(8192)

    init { setLayerType(View.LAYER_TYPE_SOFTWARE, null); refreshSignal() }

    fun setSimulation(effectName: String, amount: Int) {
        effect = effectName
        intensity = amount.coerceIn(0, 100)
        refreshSignal()
        invalidate()
    }

    private fun refreshSignal() {
        val sampleRate = 8_000
        for (i in input.indices) {
            val fundamental = sin(2.0 * PI * 220.0 * i / sampleRate)
            val harmonic = 0.16 * sin(2.0 * PI * 440.0 * i / sampleRate)
            input[i] = ((fundamental + harmonic) * 0.42).toFloat()
        }
        val key = when (effect.lowercase()) {
            "overdrive" -> "Drive"
            "distorção" -> "Gain"
            "fuzz" -> "Fuzz"
            "boost" -> "Boost"
            "chorus", "flanger", "vibrato", "phaser", "tremolo" -> "Depth"
            "delay" -> "Mix"
            "reverb" -> "Mix"
            "compressor" -> "Ratio"
            "wah-wah" -> "Position"
            "equalizador (eq)" -> "Treble"
            "noise gate / suppressor" -> "Threshold"
            "oitavador / pitch shifter" -> "Mix"
            else -> "Mix"
        }
        val engine = PedalDspEngine(sampleRate)
        val node = PedalDspEngine.Node(
            id = "visual-demo",
            effect = effect,
            enabled = true,
            parameters = mapOf(key to intensity.toFloat(), "Level" to 65f, "Volume" to 65f,
                "Rate" to 38f, "Feedback" to 28f, "Time" to 35f,
                "Reverb" to intensity.toFloat(), "Q" to 60f,
                "Bass" to 50f, "Mid" to 50f, "Treble" to intensity.toFloat(),
                "Attack" to 20f, "Release" to 45f)
        )
        output = if (effect.equals("Looper", true)) {
            val record = node.copy(parameters = node.parameters + ("Record" to 100f) + ("Play/Stop" to 0f))
            engine.processBlock(input, listOf(record))
            val play = node.copy(parameters = node.parameters + ("Record" to 0f) + ("Play/Stop" to 100f))
            engine.processBlock(FloatArray(input.size), listOf(play))
        } else engine.processBlock(input, listOf(node))
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val bounds = RectF(0f, 0f, width.toFloat(), height.toFloat())
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF0D0F1A.toInt() }
        canvas.drawRoundRect(bounds, 22f, 22f, bg)
        val left = 24f
        val right = width - 24f
        val top = 62f
        val bottom = height - 34f
        for (i in 0..8) {
            val x = left + (right - left) * i / 8f
            canvas.drawLine(x, top, x, bottom, gridPaint)
        }
        for (i in 0..4) {
            val y = top + (bottom - top) * i / 4f
            canvas.drawLine(left, y, right, y, gridPaint)
        }
        textPaint.textSize = 25f
        canvas.drawText("ENTRADA • SINAL DE TESTE", left, 35f, textPaint)
        val pathIn = Path()
        val pathOut = Path()
        val center = (top + bottom) / 2f
        val scale = (bottom - top) * 0.43f
        for (i in input.indices) {
            val x = left + (right - left) * i / (input.size - 1f)
            val y1 = center - input[i] * scale
            val y2 = center - output[i] * scale
            if (i == 0) { pathIn.moveTo(x, y1); pathOut.moveTo(x, y2) }
            else { pathIn.lineTo(x, y1); pathOut.lineTo(x, y2) }
        }
        canvas.drawPath(pathIn, inputPaint)
        canvas.drawPath(pathOut, outputPaint)
        textPaint.textSize = 22f
        textPaint.color = 0xFFBE41FF.toInt()
        canvas.drawText("SAÍDA • ${effect.uppercase()} • ${intensity}%", left, height - 9f, textPaint)
    }
}
