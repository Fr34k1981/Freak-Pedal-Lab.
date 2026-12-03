package com.freakpedallab.mobile

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager

/**
 * Seleciona somente endpoints USB Audio reais apresentados pelo Android.
 * O loopback nativo nunca faz fallback para microfone ou alto-falante internos.
 */
internal object UsbOboeLoopback {
    private fun isUsbSource(device: AudioDeviceInfo) = device.isSource &&
        device.type in setOf(AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_ACCESSORY)

    private fun isUsbSink(device: AudioDeviceInfo) = device.isSink &&
        device.type in setOf(AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_ACCESSORY)


    fun configure(context: Context): String {
        if (!NativeAudioBridge.available) return "ERRO: backend Oboe indisponível."
        NativeAudioBridge.stop()
        val prefs = context.getSharedPreferences("freak_mobile_presets", Context.MODE_PRIVATE)
        val requested = (prefs.getString("virtual_pedal_board", "") ?: "")
            .split("|").filter { it.isNotBlank() }
        val catalog = PedalEffectsCatalog.groups.flatMap { it.effects }.associateBy { it.name }
        val nodes = requested.mapNotNull { name ->
            val effect = catalog[name] ?: return@mapNotNull null
            val id = NativePedalMapping.effectId(name)
            if (id == 0) null else effect
        }
        if (nodes.size > 18) return "ERRO: a cadeia excede 18 pedais."
        val ids = nodes.map { NativePedalMapping.effectId(it.name) }.toIntArray()
        val values = FloatArray(nodes.size * 4) { 50f }
        val enabled = BooleanArray(nodes.size)
        nodes.forEachIndexed { nodeIndex, effect ->
            effect.controls.forEachIndexed { controlIndex, controlName ->
                val slot = NativePedalMapping.parameterSlot(effect.name, controlName)
                if (slot != null && slot in 0..3) {
                    values[nodeIndex * 4 + slot] = prefs.getInt(
                        "virtual_param_${effect.name}_${controlIndex}", 50
                    ).coerceIn(0, 100).toFloat()
                }
            }
            enabled[nodeIndex] = prefs.getBoolean("pedal_on_${effect.name}", true)
        }
        val report = NativeAudioBridge.configure(ids, values, enabled)
        return if (nodes.size == requested.size) report
            else report + "\nPedais não reconhecidos ignorados: ${requested.size - nodes.size}"
    }

    fun start(context: Context): String {
        if (!NativeAudioBridge.available) return "BACKEND NATIVO INDISPONÍVEL\nA biblioteca Oboe não foi carregada."
        val dspReport = configure(context)
        if (dspReport.startsWith("ERRO")) return dspReport
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val inputs = audio.getDevices(AudioManager.GET_DEVICES_INPUTS).filter(::isUsbSource)
        val outputs = audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).filter(::isUsbSink)
        if (inputs.isEmpty()) return "ENTRADA USB AUDIO NÃO DISPONÍVEL\nO Android não expôs uma fonte USB. Nenhum microfone interno será usado."
        if (outputs.isEmpty()) return "SAÍDA USB AUDIO NÃO DISPONÍVEL\nO Android não expôs um destino USB. Nenhum alto-falante interno será usado."

        val policyInputs = inputs.map { UsbAudioRoutePolicy.Endpoint(it.id, it.productName.toString(), it.sampleRates.toList()) }
        val policyOutputs = outputs.map { UsbAudioRoutePolicy.Endpoint(it.id, it.productName.toString(), it.sampleRates.toList()) }
        val pairing = UsbAudioRoutePolicy.pair(policyInputs, policyOutputs)
            ?: return "NÃO FOI POSSÍVEL ASSOCIAR ENTRADA E SAÍDA USB COM SEGURANÇA.\n" +
                "Entradas: " + inputs.joinToString { "${it.productName} (ID ${it.id})" } +
                "\nSaídas: " + outputs.joinToString { "${it.productName} (ID ${it.id})" }

        val input = inputs.first { it.id == pairing.input.id }
        val output = outputs.first { it.id == pairing.output.id }
        val rate = pairing.sampleRate
        return try {
            dspReport + "\n" + NativeAudioBridge.start(input.id, output.id, rate) +
                "\n\nEntrada: ${input.productName} (ID ${input.id})" +
                "\nSaída: ${output.productName} (ID ${output.id})" +
                (if (pairing.usedFallbackRate) "\nAVISO: endpoints não anunciaram taxa comum; Oboe tentará conversão de formato.\n" else "") +
                "\nDSP EXTERNO: a cadeia selecionada é processada no celular antes da saída USB. Pitch Shifter experimental, Looper e afinador continuam em bypass técnico."
        } catch (error: Exception) {
            "FALHA AO INICIAR OBOE: ${error.javaClass.simpleName} • ${error.message ?: "sem detalhes"}"
        }
    }

    fun stop(): String {
        return try {
            if (!NativeAudioBridge.available) "BACKEND OBOE NÃO CARREGADO."
            else {
                NativeAudioBridge.stop()
                "LOOPBACK USB PARADO. Streams fechados."
            }
        } catch (error: Throwable) {
            "FALHA AO PARAR: ${error.javaClass.simpleName} • ${error.message ?: "sem detalhes"}"
        }
    }

    fun stats(): String {
        return try {
            if (!NativeAudioBridge.available) "BACKEND OBOE NÃO CARREGADO."
            else NativeAudioBridge.stats()
        } catch (error: Throwable) {
            "ESTATÍSTICAS INDISPONÍVEIS: ${error.javaClass.simpleName}"
        }
    }
}
