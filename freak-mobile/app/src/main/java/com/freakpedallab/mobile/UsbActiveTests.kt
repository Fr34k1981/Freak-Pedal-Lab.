package com.freakpedallab.mobile

import android.content.Context
import android.hardware.usb.UsbConstants
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.hardware.usb.UsbManager
import android.os.Process
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

internal object UsbMidiMonitor {
    fun inspect(context: Context, callback: (String) -> Unit) {
        Thread {
            Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
            val usb = context.getSystemService(Context.USB_SERVICE) as UsbManager
            val report = StringBuilder("FREAK PEDAL LAB • MONITOR MIDI IN\nLEITURA SOMENTE • 5 SEGUNDOS\n")
            var claimed = 0
            var packets = 0
            for (device in usb.deviceList.values) {
                if (!usb.hasPermission(device)) {
                    report.append("\nSem permissão USB: ").append(device.deviceName)
                    continue
                }
                val conn = usb.openDevice(device) ?: continue
                try {
                    for (i in 0 until device.interfaceCount) {
                        val intf = device.getInterface(i)
                        if (intf.interfaceClass != 1 || intf.interfaceSubclass != 3) continue
                        val eps = (0 until intf.endpointCount).map { intf.getEndpoint(it) }.filter {
                            it.direction == UsbConstants.USB_DIR_IN &&
                                it.type == UsbConstants.USB_ENDPOINT_XFER_BULK
                        }
                        if (eps.isEmpty()) {
                            val hasInterruptIn = (0 until intf.endpointCount).map { intf.getEndpoint(it) }.any {
                                it.direction == UsbConstants.USB_DIR_IN &&
                                    it.type == UsbConstants.USB_ENDPOINT_XFER_INT
                            }
                            if (hasInterruptIn) report.append("\\nInterface ").append(i)
                                .append(": endpoint MIDI IN do tipo interrupt detectado; monitoramento não iniciado porque este leitor usa bulk.")
                            continue
                        }
                        if (!conn.claimInterface(intf, true)) {
                            report.append("\nNão foi possível reivindicar interface MIDI ").append(i)
                            continue
                        }
                        claimed++
                        for (ep in eps) {
                            val until = System.currentTimeMillis() + 5000L
                            val data = ByteArray(max(4, ep.maxPacketSize))
                            var received = 0
                            while (System.currentTimeMillis() < until && packets < 30) {
                                val n = conn.bulkTransfer(ep, data, data.size, 250)
                                if (n > 0) {
                                    var p = 0
                                    while (p + 3 < n && packets < 30) {
                                        report.append("\nIF ").append(i).append(" • CIN ")
                                            .append((data[p].toInt() and 15).toString(16).uppercase())
                                            .append(" • ")
                                            .append((0..3).joinToString(" ") { "%02X".format(data[p + it].toInt() and 255) })
                                        packets++
                                        received++
                                        p += 4
                                    }
                                }
                            }
                            report.append("\nEndpoint IN 0x").append(ep.address.toString(16).uppercase())
                                .append(": ").append(received).append(" pacote(s)")
                        }
                        conn.releaseInterface(intf)
                    }
                } catch (e: Exception) {
                    report.append("\nErro MIDI: ").append(e.javaClass.simpleName).append(" ").append(e.message ?: "")
                } finally {
                    conn.close()
                }
            }
            report.append("\n\nInterfaces monitoradas: ").append(claimed).append(" • Pacotes: ").append(packets)
            if (claimed == 0) report.append("\nNenhuma interface MIDI IN pôde ser monitorada.")
            if (claimed > 0 && packets == 0) report.append("\nNenhum pacote apareceu nesta janela. Isso não prova ausência de MIDI.")
            report.append("\nNenhum endpoint OUT foi escrito. Protocolo de controle não validado.")
            callback(report.toString())
        }.start()
    }
}

internal object UsbAudioActiveTest {
    private fun usbInput(d: AudioDeviceInfo) = d.isSource &&
        (d.type == AudioDeviceInfo.TYPE_USB_DEVICE || d.type == AudioDeviceInfo.TYPE_USB_HEADSET || d.type == AudioDeviceInfo.TYPE_USB_ACCESSORY)
    private fun usbOutput(d: AudioDeviceInfo) = d.isSink &&
        (d.type == AudioDeviceInfo.TYPE_USB_DEVICE || d.type == AudioDeviceInfo.TYPE_USB_HEADSET || d.type == AudioDeviceInfo.TYPE_USB_ACCESSORY)

    fun capture(context: Context, callback: (String) -> Unit) {
        Thread {
            Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
            val am = context.getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager
            val input = am.getDevices(android.media.AudioManager.GET_DEVICES_INPUTS).firstOrNull { usbInput(it) }
            if (input == null) {
                callback("ENTRADA USB NÃO DISPONÍVEL\nAndroid não apresentou uma entrada USB Audio. Nenhuma captura foi iniciada.")
                return@Thread
            }
            val rate = if (input.sampleRates.contains(48000)) 48000 else if (input.sampleRates.contains(44100)) 44100 else 48000
            val min = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            if (min <= 0) {
                callback("Entrada USB listada, mas PCM16 mono em " + rate + " Hz foi recusado. Código " + min)
                return@Thread
            }
            var rec: AudioRecord? = null
            try {
                rec = AudioRecord.Builder().setAudioSource(MediaRecorder.AudioSource.UNPROCESSED)
                    .setAudioFormat(AudioFormat.Builder().setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_IN_MONO)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
                    .setBufferSizeInBytes(max(min * 2, rate / 2)).build()
                if (!rec.setPreferredDevice(input)) {
                    callback("Rota USB não confirmada. Captura cancelada para não usar o microfone do celular.")
                    rec.release()
                    return@Thread
                }
                rec.startRecording()
                Thread.sleep(120)
                val routedInput = rec.routedDevice
                if (routedInput == null || routedInput.id != input.id) {
                    try { rec.stop() } catch (_: Exception) {}
                    callback("ROTA USB NÃO CONFIRMADA\\nO Android não confirmou a Cube Baby como entrada efetiva. Captura cancelada; o microfone interno não será usado.")
                    return@Thread
                }
                val buffer = ShortArray(max(256, rate / 4))
                val end = System.currentTimeMillis() + 3000L
                var count = 0L
                var sum = 0.0
                var peak = 0
                while (System.currentTimeMillis() < end) {
                    val n = rec.read(buffer, 0, buffer.size, AudioRecord.READ_BLOCKING)
                    if (n > 0) {
                        count += n
                        for (i in 0 until n) {
                            val v = buffer[i].toInt()
                            peak = max(peak, kotlin.math.abs(v))
                            sum += v.toDouble() * v.toDouble()
                        }
                    } else if (n < 0) break
                }
                rec.stop()
                val rms = if (count == 0L) 0.0 else sqrt(sum / count) / 32768.0
                val peakDb = if (peak == 0) -120.0 else 20.0 * kotlin.math.log10(peak / 32768.0)
                val rmsDb = if (rms == 0.0) -120.0 else 20.0 * kotlin.math.log10(rms)
                callback("CAPTURA USB CONCLUÍDA\nEntrada: " + input.productName + "\nTaxa: " + rate +
                    " Hz • PCM16 mono\nAmostras: " + count + "\nRMS: " + "%.1f".format(rmsDb) +
                    " dBFS\nPico: " + "%.1f".format(peakDb) + " dBFS\n\nToque a guitarra durante os 3 segundos. Esta etapa comprova captura, não latência.")
            } catch (e: Exception) {
                callback("FALHA NA CAPTURA USB: " + e.javaClass.simpleName + " • " + (e.message ?: "sem detalhes"))
            } finally {
                try { rec?.release() } catch (_: Exception) {}
            }
        }.start()
    }

    fun playTone(context: Context, callback: (String) -> Unit) {
        Thread {
            Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
            val am = context.getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager
            val output = am.getDevices(android.media.AudioManager.GET_DEVICES_OUTPUTS).firstOrNull { usbOutput(it) }
            if (output == null) {
                callback("SAÍDA USB NÃO DISPONÍVEL\nAndroid não apresentou uma saída USB Audio. Nenhum som foi reproduzido.")
                return@Thread
            }
            val rate = 48000
            val min = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT)
            if (min <= 0) {
                callback("Saída USB listada, mas PCM16 estéreo em 48 kHz foi recusado. Código " + min)
                return@Thread
            }
            val frames = rate / 2
            val pcm = ShortArray(frames * 2)
            for (i in 0 until frames) {
                val sample = (sin(2.0 * PI * 440.0 * i / rate) * 2600.0).toInt().toShort()
                pcm[i * 2] = sample
                pcm[i * 2 + 1] = sample
            }
            var track: AudioTrack? = null
            try {
                track = AudioTrack.Builder()
                    .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                    .setAudioFormat(AudioFormat.Builder().setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
                    .setBufferSizeInBytes(max(min, pcm.size * 2)).setTransferMode(AudioTrack.MODE_STATIC).build()
                if (!track.setPreferredDevice(output)) {
                    callback("Android não confirmou o roteamento para " + output.productName + ". Tom cancelado para evitar saída no alto-falante do celular.")
                    track.release()
                    return@Thread
                }
                val written = track.write(pcm, 0, pcm.size, AudioTrack.WRITE_BLOCKING)
                if (written <= 0) {
                    callback("Falha ao carregar tom na saída USB. Código " + written)
                    track.release()
                    return@Thread
                }
                track.play()
                Thread.sleep(120)
                val routedOutput = track.routedDevice
                if (routedOutput == null || routedOutput.id != output.id) {
                    try { track.stop() } catch (_: Exception) {}
                    callback("ROTA USB NÃO CONFIRMADA\nO Android não confirmou a saída USB efetiva. Tom interrompido para evitar reprodução em outro alto-falante.")
                    return@Thread
                }
                Thread.sleep(530)
                track.stop()
                callback("TOM ENVIADO PELA ROTA USB CONFIRMADA\nSaída: " + routedOutput.productName + "\n440 Hz • 48 kHz • estéreo • PCM16\nDuração aproximada: 0,5 s • nível baixo (-22 dBFS aprox.)\n\nA confirmação da rota não substitui a confirmação auditiva. Latência ainda não foi medida.")
            } catch (e: Exception) {
                callback("FALHA NA SAÍDA USB: " + e.javaClass.simpleName + " • " + (e.message ?: "sem detalhes"))
            } finally {
                try { track?.release() } catch (_: Exception) {}
            }
        }.start()
    }
}
