package com.freakpedallab.mobile

import android.content.Context
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.media.AudioDeviceInfo
import android.media.AudioManager

/**
 * Inventário USB e de rotas de áudio em modo estritamente passivo.
 * Não reivindica interfaces, não abre endpoints e não transmite dados.
 */
internal object UsbAdvancedDiagnostic {
    fun describe(context: Context): String {
        val usb = context.getSystemService(Context.USB_SERVICE) as UsbManager
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val devices = usb.deviceList.values.toList()
        val out = StringBuilder()
        out.append("FREAK PEDAL LAB • DIAGNÓSTICO USB AVANÇADO\n")
        out.append("INVENTÁRIO PASSIVO • NENHUM DADO ENVIADO\n")
        out.append("Dispositivos USB encontrados: ").append(devices.size).append("\n")
        if (devices.isEmpty()) out.append("\nNenhum dispositivo USB está enumerado pelo Android.")

        devices.forEachIndexed { deviceIndex, device ->
            appendDevice(out, device, deviceIndex, usb.hasPermission(device))
        }

        val audioDevices = audio.getDevices(AudioManager.GET_DEVICES_ALL)
        val usbInputs = audioDevices.filter { it.isSource && isUsbAudioType(it.type) }
        val usbOutputs = audioDevices.filter { it.isSink && isUsbAudioType(it.type) }
        out.append("\n\n========== ROTAS DE ÁUDIO DO ANDROID ==========\n")
        out.append("Dispositivos de áudio visíveis: ").append(audioDevices.size).append("\n")
        out.append("Entradas USB reconhecidas: ").append(usbInputs.size).append("\n")
        out.append("Saídas USB reconhecidas: ").append(usbOutputs.size).append("\n")
        (usbInputs + usbOutputs).distinctBy { it.id }.forEach { info ->
            out.append("\n• ").append(info.productName ?: "USB Audio")
                .append(" | ID ").append(info.id)
                .append(" | ").append(if (info.isSource) "ENTRADA " else "")
                .append(if (info.isSink) "SAÍDA" else "").append("\n")
            out.append("  Canais: ").append(info.channelCounts.joinToString().ifEmpty { "não informado" }).append("\n")
            out.append("  Taxas: ").append(info.sampleRates.joinToString().ifEmpty { "não informadas" }).append("\n")
            out.append("  Codificações: ").append(info.encodings.joinToString().ifEmpty { "não informadas" }).append("\n")
        }

        out.append("\n========== INTERPRETAÇÃO ==========\n")
        out.append("• Interface USB Audio e rota Android são verificações diferentes.\n")
        out.append("• Classe USB Audio + endpoints isócronos são indícios; streaming ainda precisa ser testado.\n")
        out.append("• MIDI exige confirmar interface MIDIStreaming e validar o protocolo.\n")
        out.append("• Esta versão não abre streams, não mede latência e não executa teste sonoro.\n")
        out.append("• Nenhum comando MIDI/SysEx, gravação de preset, IR ou firmware foi realizado.\n")
        return out.toString()
    }

    private fun appendDevice(out: StringBuilder, device: UsbDevice, index: Int, hasPermission: Boolean) {
        out.append("\n\n========== DISPOSITIVO ").append(index + 1).append(" ==========\n")
        out.append("Nome: ").append(device.deviceName).append("\n")
        out.append("VID: 0x").append(hex(device.vendorId)).append("  PID: 0x").append(hex(device.productId)).append("\n")
        out.append("Fabricante: ").append(device.manufacturerName ?: "não informado").append("\n")
        out.append("Produto: ").append(device.productName ?: "não informado").append("\n")
        out.append("Classe do dispositivo: ").append(device.deviceClass).append(" • ").append(className(device.deviceClass)).append("\n")
        out.append("Interfaces: ").append(device.interfaceCount).append("\n")
        out.append("Permissão Android: ").append(if (hasPermission) "concedida" else "não concedida").append("\n")
        var audioControl = 0
        var audioStreaming = 0
        var midiStreaming = 0
        var isoEndpoints = 0
        for (i in 0 until device.interfaceCount) {
            val intf = device.getInterface(i)
            val cls = intf.interfaceClass
            val sub = intf.interfaceSubclass
            if (cls == 1 && sub == 1) audioControl++
            if (cls == 1 && sub == 2) audioStreaming++
            if (cls == 1 && sub == 3) midiStreaming++
            out.append("\nInterface ").append(i)
                .append(" • classe ").append(cls).append(" (").append(className(cls)).append(")")
                .append(" • subclasse ").append(sub).append(" (").append(subclassName(cls, sub)).append(")")
                .append(" • protocolo ").append(intf.interfaceProtocol)
                .append(" • endpoints ").append(intf.endpointCount).append("\n")
            for (e in 0 until intf.endpointCount) {
                val ep = intf.getEndpoint(e)
                val direction = if (ep.direction == UsbConstants.USB_DIR_IN) "IN" else "OUT"
                val transfer = when (ep.type) {
                    UsbConstants.USB_ENDPOINT_XFER_CONTROL -> "CONTROL"
                    UsbConstants.USB_ENDPOINT_XFER_ISOC -> { isoEndpoints++; "ISÓCRONO" }
                    UsbConstants.USB_ENDPOINT_XFER_BULK -> "BULK"
                    UsbConstants.USB_ENDPOINT_XFER_INT -> "INTERRUPÇÃO"
                    else -> "DESCONHECIDO"
                }
                out.append("  Endpoint ").append(e)
                    .append(": ").append(direction).append(" • ").append(transfer)
                    .append(" • endereço 0x").append(ep.address.toString(16).uppercase())
                    .append(" • pacote máx. ").append(ep.maxPacketSize)
                    .append(" • intervalo ").append(ep.interval).append("\n")
            }
        }
        out.append("\nResumo: AudioControl=").append(audioControl)
            .append(" | AudioStreaming=").append(audioStreaming)
            .append(" | MIDIStreaming=").append(midiStreaming)
            .append(" | endpoints isócronos=").append(isoEndpoints).append("\n")
        out.append("Indício USB Audio: ").append(if (audioStreaming > 0 && isoEndpoints > 0) "PRESENTE — requer teste" else "NÃO CONFIRMADO").append("\n")
        out.append("Indício USB MIDI: ").append(if (midiStreaming > 0) "PRESENTE — requer validação" else "NÃO CONFIRMADO").append("\n")
    }

    private fun isUsbAudioType(type: Int): Boolean =
        type == AudioDeviceInfo.TYPE_USB_DEVICE ||
        type == AudioDeviceInfo.TYPE_USB_HEADSET ||
        type == AudioDeviceInfo.TYPE_USB_ACCESSORY

    private fun className(value: Int): String = when (value) {
        1 -> "ÁUDIO"
        3 -> "HID"
        8 -> "ARMAZENAMENTO"
        255 -> "ESPECÍFICA DO FABRICANTE"
        else -> "OUTRA/ESPECÍFICA"
    }

    private fun subclassName(clazz: Int, value: Int): String =
        if (clazz != 1) "—" else when (value) {
            1 -> "AUDIO CONTROL"
            2 -> "AUDIO STREAMING"
            3 -> "MIDI STREAMING"
            else -> "OUTRA"
        }

    private fun hex(value: Int) = value.toString(16).uppercase().padStart(4, '0')
}
