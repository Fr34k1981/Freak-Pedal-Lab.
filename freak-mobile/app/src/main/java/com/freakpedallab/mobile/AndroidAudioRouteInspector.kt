package com.freakpedallab.mobile

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager

/**
 * Diagnóstico somente leitura dos dispositivos de áudio visíveis ao Android.
 * Não abre streams, não captura áudio e não envia comandos USB/MIDI à Cube Baby.
 */
internal object AndroidAudioRouteInspector {
    fun describe(context: Context): String {
        val manager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val devices = manager.getDevices(AudioManager.GET_DEVICES_ALL)
        val out = StringBuilder()
        out.append("FREAK PEDAL LAB • DIAGNÓSTICO DE ÁUDIO\n")
        out.append("Leitura do Android AudioManager • sem transmissão de dados\n\n")
        out.append("Baixa latência declarada: ")
            .append(manager.getProperty("android.media.property.SUPPORT_AUDIO_LOW_LATENCY") ?: "não informado")
            .append("\n")
        out.append("Taxa de saída padrão: ")
            .append(manager.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE) ?: "não informada")
            .append(" Hz\n")
        out.append("Buffer de saída: ")
            .append(manager.getProperty(AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER) ?: "não informado")
            .append(" frames\n")
        out.append("\nDISPOSITIVOS VISÍVEIS: ").append(devices.size).append("\n")
        if (devices.isEmpty()) out.append("Nenhum dispositivo de áudio listado pelo Android.\n")
        devices.forEachIndexed { index, device ->
            out.append("\n[").append(index + 1).append("] ")
                .append(deviceTypeName(device.type)).append("\n")
            out.append("  ID: ").append(device.id).append("\n")
            out.append("  Nome: ").append(device.productName ?: "não informado").append("\n")
            out.append("  Direção: ")
                .append(if (device.isSource) "ENTRADA " else "")
                .append(if (device.isSink) "SAÍDA" else "")
                .append("\n")
            out.append("  Canais: ").append(device.channelCounts.joinToString().ifEmpty { "não informado" }).append("\n")
            out.append("  Taxas: ").append(device.sampleRates.joinToString().ifEmpty { "não informadas" }).append("\n")
            out.append("  Encodings: ").append(device.encodings.joinToString().ifEmpty { "não informados" }).append("\n")
        }
        val usbInputs = devices.filter { it.isSource && isUsbType(it.type) }
        val usbOutputs = devices.filter { it.isSink && isUsbType(it.type) }
        out.append("\nRESULTADO PARA USB ÁUDIO\n")
        out.append("Entradas USB reconhecidas: ").append(usbInputs.size).append("\n")
        out.append("Saídas USB reconhecidas: ").append(usbOutputs.size).append("\n")
        if (usbInputs.isEmpty()) {
            out.append("O Android não expôs uma entrada USB de áudio nesta leitura. ")
                .append("A enumeração USB da Cube Baby, sozinha, não comprova entrada de guitarra por áudio USB.\n")
        } else {
            out.append("Há entrada(s) USB de áudio visível(is). Ainda será necessário confirmar ")
                .append("formato, taxa, canais, rota e compatibilidade com a Cube Baby.\n")
        }
        out.append("\nEste diagnóstico não abre o microfone nem inicia processamento em tempo real.")
        return out.toString()
    }

    private fun isUsbType(type: Int): Boolean =
        type == AudioDeviceInfo.TYPE_USB_DEVICE ||
        type == AudioDeviceInfo.TYPE_USB_HEADSET ||
        type == AudioDeviceInfo.TYPE_USB_ACCESSORY

    private fun deviceTypeName(type: Int): String = when (type) {
        AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> "Alto-falante interno de chamada"
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Alto-falante interno"
        AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Fone com fio e microfone"
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> "Fone com fio"
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "Bluetooth SCO"
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "Bluetooth A2DP"
        AudioDeviceInfo.TYPE_USB_DEVICE -> "USB Audio Device"
        AudioDeviceInfo.TYPE_USB_HEADSET -> "USB Headset"
        AudioDeviceInfo.TYPE_USB_ACCESSORY -> "USB Accessory"
        AudioDeviceInfo.TYPE_BUILTIN_MIC -> "Microfone interno"
        AudioDeviceInfo.TYPE_TELEPHONY -> "Telefonia"
        AudioDeviceInfo.TYPE_HDMI -> "HDMI"
        AudioDeviceInfo.TYPE_LINE_ANALOG -> "Entrada/saída analógica"
        AudioDeviceInfo.TYPE_LINE_DIGITAL -> "Entrada/saída digital"
        AudioDeviceInfo.TYPE_AUX_LINE -> "AUX"
        else -> "Tipo Android $type"
    }
}
