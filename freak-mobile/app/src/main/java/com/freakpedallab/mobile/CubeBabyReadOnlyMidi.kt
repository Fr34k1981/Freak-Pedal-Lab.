package com.freakpedallab.mobile

import android.content.Context
import android.media.midi.MidiDevice
import android.media.midi.MidiDeviceInfo
import android.media.midi.MidiInputPort
import android.media.midi.MidiManager
import android.media.midi.MidiOutputPort
import android.media.midi.MidiReceiver
import android.os.Build
import android.os.Handler
import android.os.Looper
import java.io.ByteArrayOutputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Identificação MIDI SysEx somente leitura.
 * Envia exclusivamente CMD_INFO (0x11); nunca lê/escreve memória nem altera preset/IR/firmware.
 */
internal object CubeBabyReadOnlyMidi {
    fun identify(context: Context, callback: (String) -> Unit) {
        Thread {
            var device: MidiDevice? = null
            var input: MidiInputPort? = null
            var output: MidiOutputPort? = null
            try {
                if (!context.packageManager.hasSystemFeature("android.software.midi")) {
                    callback("ANDROID MIDI NÃO DISPONÍVEL\nEste aparelho não declarou suporte ao serviço MIDI do Android.")
                    return@Thread
                }
                val manager = context.getSystemService(Context.MIDI_SERVICE) as? MidiManager
                if (manager == null) {
                    callback("SERVIÇO MIDI INDISPONÍVEL")
                    return@Thread
                }
                val infos = if (Build.VERSION.SDK_INT >= 33) {
                    manager.getDevicesForTransport(MidiManager.TRANSPORT_MIDI_BYTE_STREAM).toList()
                } else {
                    @Suppress("DEPRECATION")
                    manager.devices.toList()
                }.filter { it.type == MidiDeviceInfo.TYPE_USB }

                if (infos.isEmpty()) {
                    callback("CUBE BABY NÃO ENUMERADA COMO USB MIDI\nO Android ainda não apresentou uma porta MIDI USB. Isso não prova que o hardware não tenha MIDI.")
                    return@Thread
                }
                val candidates = infos.filter { info ->
                    val props = info.properties
                    val identity = listOf(
                        props.getString(MidiDeviceInfo.PROPERTY_NAME),
                        props.getString(MidiDeviceInfo.PROPERTY_PRODUCT),
                        props.getString(MidiDeviceInfo.PROPERTY_MANUFACTURER)
                    ).joinToString(" ").lowercase()
                    identity.contains("cube") || identity.contains("smartlink") ||
                        identity.contains("usb2.0 device")
                }
                val chosen = when {
                    candidates.size == 1 -> candidates.first()
                    candidates.isEmpty() && infos.size == 1 -> infos.first()
                    else -> {
                        callback("PORTA MIDI USB AMBÍGUA\n" + infos.joinToString("\n") { info ->
                            val props = info.properties
                            "• ${props.getString(MidiDeviceInfo.PROPERTY_NAME) ?: "USB MIDI"} — IN ${info.inputPortCount} / OUT ${info.outputPortCount}"
                        } + "\n\nNenhuma mensagem foi enviada.")
                        return@Thread
                    }
                }
                if (chosen.inputPortCount < 1 || chosen.outputPortCount < 1) {
                    callback("PORTAS MIDI INCOMPLETAS\nDispositivo: ${chosen.properties.getString(MidiDeviceInfo.PROPERTY_NAME)}\nPortas de entrada do dispositivo: ${chosen.inputPortCount}\nPortas de saída do dispositivo: ${chosen.outputPortCount}\nNenhuma mensagem foi enviada.")
                    return@Thread
                }

                val opened = CountDownLatch(1)
                var openFailure: String? = null
                manager.openDevice(chosen, { openedDevice ->
                    device = openedDevice
                    if (openedDevice == null) openFailure = "Android não conseguiu abrir a porta MIDI USB."
                    opened.countDown()
                }, Handler(Looper.getMainLooper()))
                if (!opened.await(4, TimeUnit.SECONDS)) {
                    callback("TEMPO ESGOTADO AO ABRIR MIDI USB\nNenhuma mensagem foi enviada.")
                    return@Thread
                }
                if (openFailure != null || device == null) {
                    callback("FALHA AO ABRIR MIDI\n${openFailure ?: "Dispositivo não abriu."}")
                    return@Thread
                }

                input = device!!.openInputPort(0)
                output = device!!.openOutputPort(0)
                if (input == null || output == null) {
                    callback("PORTA MIDI OCUPADA OU INDISPONÍVEL\nNão foi possível abrir as portas necessárias. Nenhuma mensagem SysEx foi enviada.")
                    return@Thread
                }

                val received = CountDownLatch(1)
                val response = arrayOfNulls<CubeBabySysExProtocol.Frame>(1)
                val rawResponse = arrayOfNulls<ByteArray>(1)
                val accumulator = ByteArrayOutputStream()
                val receiver = object : MidiReceiver() {
                    override fun onSend(msg: ByteArray, offset: Int, count: Int, timestamp: Long) {
                        synchronized(accumulator) {
                            for (i in offset until offset + count) {
                                val value = msg[i]
                                if ((value.toInt() and 0xFF) == 0xF0) accumulator.reset()
                                accumulator.write(value.toInt())
                                if ((value.toInt() and 0xFF) == 0xF7) {
                                    val bytes = accumulator.toByteArray()
                                    val frame = CubeBabySysExProtocol.parseSysEx(bytes)
                                    if (frame != null && frame.command == 0x11) {
                                        response[0] = frame
                                        rawResponse[0] = bytes
                                        received.countDown()
                                    }
                                    accumulator.reset()
                                }
                            }
                        }
                    }
                }
                output!!.connect(receiver)
                val request = CubeBabySysExProtocol.buildInfoRequest()
                input!!.send(request, 0, request.size)
                if (!received.await(2500, TimeUnit.MILLISECONDS)) {
                    callback("MIDI USB ABERTO, MAS SEM RESPOSTA AO CMD_INFO (0x11)\nDispositivo: ${chosen.properties.getString(MidiDeviceInfo.PROPERTY_NAME)}\nPedido SysEx enviado; nenhuma gravação ou alteração foi executada.\nA ausência de resposta não confirma incompatibilidade: pode haver diferenças de porta, firmware ou protocolo.")
                    return@Thread
                }
                val frame = response[0]!!
                val signature = String(frame.data, 0, minOf(14, frame.data.size), Charsets.US_ASCII)
                callback("RESPOSTA DE IDENTIFICAÇÃO MIDI RECEBIDA\nDispositivo Android: ${chosen.properties.getString(MidiDeviceInfo.PROPERTY_NAME) ?: "USB MIDI"}\nAssinatura: ${signature}\nCMD: 0x11 • Checksum SysEx válido\nDados: ${frame.data.joinToString(" ") { "%02X".format(it.toInt() and 0xFF) }}\n\nIMPORTANTE: identificação recebida; mapa de memória e compatibilidade do modelo ainda não foram validados. Nenhum preset, IR ou firmware foi alterado.")
            } catch (error: Exception) {
                callback("DIAGNÓSTICO MIDI INTERROMPIDO\n${error.javaClass.simpleName}: ${error.message ?: "sem detalhes"}\nNenhuma escrita de memória foi solicitada.")
            } finally {
                try { input?.close() } catch (_: Exception) {}
                try { output?.close() } catch (_: Exception) {}
                try { device?.close() } catch (_: Exception) {}
            }
        }.start()
    }
}
