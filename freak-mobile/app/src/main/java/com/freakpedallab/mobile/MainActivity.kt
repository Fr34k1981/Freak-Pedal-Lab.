package com.freakpedallab.mobile

import android.app.Activity
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Build
import android.os.Bundle
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * Passive USB inventory only.
 *
 * This first milestone deliberately does not claim MIDI communication and
 * does not send control, SysEx, memory-write, IR, or firmware commands.
 */
class MainActivity : Activity() {
    private lateinit var usbManager: UsbManager
    private lateinit var output: TextView
    private val permissionAction by lazy { "$packageName.USB_PERMISSION" }

    private val permissionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != permissionAction) return
            val device = if (Build.VERSION.SDK_INT >= 33) {
                intent.getParcelableExtra(UsbManager.EXTRA_DEVICE, UsbDevice::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(UsbManager.EXTRA_DEVICE)
            }
            val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
            output.text = if (device != null && granted) {
                describeDevice(device, "Permissão USB concedida. Inventário passivo:")
            } else {
                "Permissão USB não concedida. Nenhum dado foi enviado ao dispositivo."
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        usbManager = getSystemService(Context.USB_SERVICE) as UsbManager

        val title = TextView(this).apply {
            text = "FREAK PEDAL LAB  •  MOBILE"
            textSize = 20f
            setPadding(20, 24, 20, 8)
        }
        val subtitle = TextView(this).apply {
            text = "Diagnóstico USB passivo — versão 0.1.0"
            textSize = 14f
            setPadding(20, 0, 20, 16)
        }
        output = TextView(this).apply {
            textSize = 14f
            setTextIsSelectable(true)
            setPadding(20, 16, 20, 24)
            text = "Conecte a Cube Baby com um cabo USB-OTG e toque em “Examinar USB”."
        }
        val scanButton = Button(this).apply {
            text = "Examinar USB"
            setOnClickListener { scanDevices() }
        }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(title)
            addView(subtitle)
            addView(scanButton, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(16, 8, 16, 8) })
            addView(output)
        }
        setContentView(ScrollView(this).apply { addView(content) })
    }

    override fun onStart() {
        super.onStart()
        val filter = IntentFilter(permissionAction)
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(permissionReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(permissionReceiver, filter)
        }
    }

    override fun onStop() {
        try {
            unregisterReceiver(permissionReceiver)
        } catch (_: IllegalArgumentException) {
            // Receiver was not registered.
        }
        super.onStop()
    }

    private fun scanDevices() {
        val devices = usbManager.deviceList.values.toList()
        if (devices.isEmpty()) {
            output.text = "Nenhum dispositivo USB encontrado.\n\nVerifique o cabo OTG, a conexão e a alimentação da pedaleira."
            return
        }

        val report = devices.joinToString("\n\n------------------------------\n\n") { device ->
            describeDevice(device, "Dispositivo detectado:")
        }
        output.text = report
    }

    private fun describeDevice(device: UsbDevice, heading: String): String {
        val builder = StringBuilder()
        builder.appendLine(heading)
        builder.appendLine("Nome: ${device.deviceName}")
        builder.appendLine("VID: 0x${device.vendorId.toString(16).uppercase().padStart(4, '0')}")
        builder.appendLine("PID: 0x${device.productId.toString(16).uppercase().padStart(4, '0')}")
        builder.appendLine("Fabricante: ${device.manufacturerName ?: "não informado"}")
        builder.appendLine("Produto: ${device.productName ?: "não informado"}")
        builder.appendLine("Interfaces: ${device.interfaceCount}")
        builder.appendLine("Permissão: ${if (usbManager.hasPermission(device)) "concedida" else "não concedida"}")

        var possibleMidi = false
        for (i in 0 until device.interfaceCount) {
            val intf = device.getInterface(i)
            builder.appendLine("\nInterface $i:")
            builder.appendLine("  Classe: ${intf.interfaceClass}")
            builder.appendLine("  Subclasse: ${intf.interfaceSubclass}")
            builder.appendLine("  Protocolo: ${intf.interfaceProtocol}")
            if (intf.interfaceClass == 1 && intf.interfaceSubclass == 3) {
                possibleMidi = true
                builder.appendLine("  Indício: interface USB Audio/MIDI (confirmar endpoints e protocolo)")
            }
            for (e in 0 until intf.endpointCount) {
                val endpoint = intf.getEndpoint(e)
                val direction = if (endpoint.direction == UsbConstants.USB_DIR_IN) "IN" else "OUT"
                val type = when (endpoint.type) {
                    UsbConstants.USB_ENDPOINT_XFER_BULK -> "BULK"
                    UsbConstants.USB_ENDPOINT_XFER_INT -> "INTERRUPT"
                    UsbConstants.USB_ENDPOINT_XFER_ISOC -> "ISOCHRONOUS"
                    UsbConstants.USB_ENDPOINT_XFER_CONTROL -> "CONTROL"
                    else -> "UNKNOWN"
                }
                builder.appendLine("  Endpoint $e: $direction / $type / endereço 0x${endpoint.address.toString(16)}")
            }
        }

        builder.appendLine("\nClassificação: ${if (possibleMidi) "possível interface MIDI — ainda não testada" else "MIDI não identificado pela classe/subclasse"}")
        if (!usbManager.hasPermission(device)) {
            builder.appendLine("\nSolicitando permissão Android para inspecionar o dispositivo…")
            requestUsbPermission(device)
        }
        return builder.toString()
    }

    private fun requestUsbPermission(device: UsbDevice) {
        val intent = Intent(permissionAction).setPackage(packageName)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
        val permissionIntent = PendingIntent.getBroadcast(this, 0, intent, flags)
        usbManager.requestPermission(device, permissionIntent)
    }
}
