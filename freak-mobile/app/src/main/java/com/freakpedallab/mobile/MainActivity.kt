package com.freakpedallab.mobile

import android.app.Activity
import android.app.AlertDialog
import android.app.PendingIntent
import android.content.*
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.hardware.usb.*
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*

/** Pedalboard UI. Control writes remain local; USB diagnostics identify the pedal and read the A/B/C preset bank without writing. */
class MainActivity : Activity() {
    private lateinit var usbManager: UsbManager
    private lateinit var output: TextView
    private lateinit var usbStatus: TextView
    private lateinit var effectPanel: LinearLayout
    private val permissionAction by lazy { packageName + ".USB_PERMISSION" }
    private var selectedEffect = "DRIVE"
    private var selectedPreset = "Clean Glass"
    private val purple = Color.rgb(190, 65, 255)
    private val cyan = Color.rgb(40, 205, 255)
    private val panel = Color.rgb(22, 24, 39)
    private val muted = Color.rgb(160, 168, 190)
    private val prefs by lazy { getSharedPreferences("freak_mobile_presets", MODE_PRIVATE) }
    private val demoAudioPlayer by lazy { DemoAudioPlayer() }

    private val permissionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != permissionAction) return
            val device = if (Build.VERSION.SDK_INT >= 33)
                intent.getParcelableExtra(UsbManager.EXTRA_DEVICE, UsbDevice::class.java)
            else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(UsbManager.EXTRA_DEVICE)
            }
            val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
            if (device != null && granted) {
                usbStatus.text = "● USB CONECTADA • " + hex(device.vendorId) + ":" + hex(device.productId)
                output.text = describeDevice(device)
            } else {
                usbStatus.text = "USB NÃO AUTORIZADA"
                output.text = "Permissão USB não concedida. Nenhum dado foi enviado."
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        usbManager = getSystemService(Context.USB_SERVICE) as UsbManager
        window.statusBarColor = Color.rgb(7, 8, 17)
        window.navigationBarColor = Color.rgb(7, 8, 17)
        selectedEffect = prefs.getString("selected_effect", "DRIVE") ?: "DRIVE"
        selectedPreset = prefs.getString("selected_preset", "Clean Glass") ?: "Clean Glass"
        buildInterface()
        refreshUsbStatus()
    }

    override fun onPause() {
        UsbOboeLoopback.stop()
        super.onPause()
    }

    private fun buildInterface() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(7, 8, 17))
        }
        val scroll = ScrollView(this)
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(18))
        }
        scroll.addView(page)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, dp(5))
        }
        header.addView(label("✦", 34f, cyan, true))
        val brand = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        brand.addView(label("FREAK", 29f, Color.WHITE, true))
        brand.addView(label("PEDAL LAB", 19f, purple, true))
        brand.addView(label("ROCK • CREATE • PLAY", 9f, muted, true))
        header.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))
        val unicornBadge = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(5), dp(8), dp(5))
            background = rounded(Color.rgb(39, 25, 57), purple, 14)
        }
        unicornBadge.addView(label("🦄", 27f, Color.WHITE, true))
        unicornBadge.addView(label("MAGIC", 8f, cyan, true))
        header.addView(unicornBadge)
        header.addView(label("MOBILE 0.32.0", 10f, purple, true))
        page.addView(header)
        val quickMenu = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("PEDAL", "AMPLIFICADORES", "EFEITOS", "IR CAB", "PRESETS").forEach { item ->
            val b = Button(this).apply { text = item; textSize = 7f; setTextColor(Color.WHITE); typeface = Typeface.create("sans-serif", Typeface.BOLD_ITALIC)
                background = rounded(Color.rgb(35,25,53), purple, 8)
                setOnClickListener { openSection(item) }
            }
            quickMenu.addView(b, LinearLayout.LayoutParams(0, dp(42), 1f).apply { setMargins(dp(2), 0, dp(2), dp(8)) })
        }
        page.addView(quickMenu)

        page.addView(section("ESTÚDIO • MÓDULOS"))
        val moduleRows = listOf(
            listOf("EDITOR DE PEDAL", "BIBLIOTECA DE TIMBRES"),
            listOf("CATÁLOGO DE PEDAIS", "FREAK IA"),
            listOf("MÚSICAS", "REPERTÓRIOS"),
            listOf("FERRAMENTAS MUSICAIS", "ESTÚDIO DE IR"),
            listOf("CENTRAL DA PEDALEIRA", "AJUDA E GUIA"),
            listOf("SIMULADOR VISUAL", "ANALISADOR DE SINAL")
        )
        moduleRows.forEach { row ->
            val line = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            row.forEach { module ->
                line.addView(action(module) {
                    when (module) {
                        "EDITOR DE PEDAL" -> openSection("PEDAL")
                        "CATÁLOGO DE PEDAIS" -> openSection("CATÁLOGO")
                        "FREAK IA" -> openSection("FREAK IA")
                        "BIBLIOTECA DE TIMBRES" -> openSection("BIBLIOTECA DE TIMBRES")
                        "MÚSICAS" -> showModuleDialog("MÚSICAS", "Organize músicas e associe a elas os timbres criados. O cadastro será ampliado nas próximas etapas.")
                        "REPERTÓRIOS" -> showModuleDialog("REPERTÓRIOS", "Monte listas de músicas para ensaios e apresentações. A troca automática de timbres ainda não está conectada.")
                        "FERRAMENTAS MUSICAIS" -> showToolsDialog()
                        "ESTÚDIO DE IR" -> openSection("IR CAB")
                        "CENTRAL DA PEDALEIRA" -> { scanDevices(); showModuleDialog("CENTRAL DA PEDALEIRA", "Diagnóstico USB em modo de leitura. A identificação MIDI CMD_INFO é somente leitura; controle e gravação de presets continuam bloqueados.") }
                        "SIMULADOR VISUAL" -> openSection("SIMULADOR VISUAL")
                        "ANALISADOR DE SINAL" -> showModuleDialog("ANALISADOR DE SINAL", "O simulador visual já permite comparar uma senoide de teste com a saída calculada pelo motor DSP. A análise de áudio real virá após a integração da entrada.")
                        else -> showAboutDialog()
                    }
                }, LinearLayout.LayoutParams(0, dp(48), 1f).apply { setMargins(dp(3), dp(2), dp(3), dp(6)) })
            }
            page.addView(line)
        }
        page.addView(label("🦄  SEU SOM. SUA MAGIA. SEU CONTROLE.  ✨", 11f, muted, true).apply {
            gravity = Gravity.END
            setPadding(0, 0, dp(3), dp(14))
        })

        val deviceCard = card()
        deviceCard.addView(label("CUBE BABY", 22f, Color.WHITE, true))
        usbStatus = label("USB NÃO CONECTADA", 16f, Color.rgb(255, 190, 55), true)
        usbStatus.setPadding(0, dp(8), 0, dp(4))
        deviceCard.addView(usbStatus)
        deviceCard.addView(label("VID 301A • PID 5555 • 7 interfaces (última leitura)", 12f, muted))
        page.addView(deviceCard)

        page.addView(section("CADEIA DE EFEITOS • CUBE BABY"))
        val chain = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val blocks = listOf(
            "PREAMP" to driveColorForHome(),
            "MOD / DELAY" to purple,
            "REVERB / IR" to cyan,
            "VOLUME" to Color.rgb(55,220,115)
        )
        blocks.forEach { (name, tint) ->
            val tile = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(3), dp(9), dp(3), dp(9))
                background = rounded(panel, tint, 11)
                setOnClickListener { openSection("PEDAL") }
            }
            tile.addView(label("◆", 20f, tint, true))
            tile.addView(label(name, 9f, Color.WHITE, true))
            chain.addView(tile, LinearLayout.LayoutParams(0, dp(70), 1f).apply {
                setMargins(dp(2), 0, dp(2), 0)
            })
        }
        page.addView(chain)
        page.addView(label("Toque em qualquer bloco para abrir a mesa completa e ajustar todos os parâmetros.", 10f, muted).apply {
            setPadding(0, dp(5), 0, dp(8))
        })
        page.addView(section("CENAS A / B / C"))
        val scenes = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("A", "B", "C").forEach { scene -> scenes.addView(action("CENA " + scene) { loadScene(scene) }, LinearLayout.LayoutParams(0, dp(44), 1f).apply { setMargins(dp(3), 0, dp(3), 0) }) }
        page.addView(scenes)
        page.addView(action("GUARDAR CENA ATUAL") { chooseSceneToSave() }, LinearLayout.LayoutParams(-1, dp(42)).apply { bottomMargin = dp(10) })

        effectPanel = card()
        page.addView(effectPanel)
        showEffectPanel()

        page.addView(section("TIMBRES"))
        val presets = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("Clean Glass", "Blues Drive", "Classic Rock").forEachIndexed { index, name ->
            val tint = listOf(Color.rgb(255,174,40), cyan, purple)[index]
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(8), dp(10), dp(5), dp(9))
                background = rounded(if (selectedPreset == name) Color.rgb(54,37,28) else panel, tint, 10)
                setOnClickListener {
                    applyPreset(name)
                    buildInterface()
                }
            }
            item.addView(label("★", 18f, tint, true))
            item.addView(label(name, 11f, Color.WHITE, true))
            item.addView(label("▂ ▅ ▇ ▃", 11f, tint))
            presets.addView(item, LinearLayout.LayoutParams(0, dp(88), 1f).apply {
                setMargins(dp(3), 0, dp(3), 0)
            })
        }
        page.addView(presets)
        page.addView(action("SALVAR AJUSTES DESTE TIMBRE") {
            prefs.edit().putString("selected_preset", selectedPreset).apply()
            Toast.makeText(this, "Ajustes de " + selectedPreset + " salvos neste celular", Toast.LENGTH_SHORT).show()
        }, LinearLayout.LayoutParams(-1, dp(44)).apply { bottomMargin = dp(14) })

        page.addView(label("🦄  CONTINUE TOCANDO  ✦  ESPALHE A MAGIA  🦄", 12f, purple, true).apply { setPadding(0, dp(14), 0, dp(8)) })
        page.addView(section("CONEXÃO E INVESTIGAÇÃO"))
        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        actions.addView(action("EXAMINAR USB") { scanDevices() }, LinearLayout.LayoutParams(0, dp(46), 1f))
        actions.addView(action("LER DESCRITORES") { inspectDescriptors() }, LinearLayout.LayoutParams(0, dp(46), 1f).apply { leftMargin = dp(8) })
        page.addView(actions)
        page.addView(label("MIDI CMD_INFO: SOMENTE LEITURA • CONTROLES VISUAIS NÃO ALTERAM A PEDALEIRA", 10f, Color.rgb(255,190,55), true).apply {
            setPadding(dp(3), dp(12), dp(3), dp(8))
        })
        output = label("Relatório USB aparecerá aqui quando você examinar o dispositivo.", 12f, muted)
        output.setTextIsSelectable(true)
        output.gravity = Gravity.START or Gravity.CENTER_VERTICAL
        output.textAlignment = TextView.TEXT_ALIGNMENT_VIEW_START
        output.justificationMode = android.text.Layout.JUSTIFICATION_MODE_INTER_WORD
        output.setLineSpacing(dp(3).toFloat(), 1.0f)
        output.setPadding(dp(12), dp(12), dp(12), dp(12))
        output.background = rounded(Color.rgb(13,15,26), Color.rgb(48,53,73), 10)
        page.addView(output)

        val nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(4), dp(9), dp(4), dp(9))
            setBackgroundColor(Color.rgb(12,13,25))
        }
        listOf("▣\nPEDAL", "☷\nTIMBRES", "♧\nUSB", "⚙\nAJUSTES").forEachIndexed { i, name ->
            nav.addView(label(name, 11f, if (i == 0) purple else muted, true).apply {
                gravity = Gravity.CENTER
                setPadding(dp(5), dp(3), dp(5), dp(3))
                setOnClickListener { openSection(listOf("PEDAL", "TIMBRES", "USB", "AJUSTES")[i]) }
            }, LinearLayout.LayoutParams(0, -2, 1f))
        }
        root.addView(nav)
        setContentView(root)
    }

    private fun openSection(name: String) {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.rgb(7, 8, 17)); setPadding(dp(18), dp(16), dp(18), dp(16)) }
        val scroll = ScrollView(this)
        val page = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(page)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        page.addView(action("‹ VOLTAR AO INÍCIO") { buildInterface() }, LinearLayout.LayoutParams(-1, dp(46)))
        page.addView(label(name, 28f, purple, true).apply { setPadding(0, dp(22), 0, dp(12)) })
        when (name) {
            "PEDAL" -> {
                effectPanel = card(); page.addView(effectPanel); showEffectPanel()
                page.addView(label("Todos os controles compartilham o mesmo estado de timbre.", 10f, muted))
            }
            "AMPLIFICADORES" -> showAmplifierPage(page)
            "EFEITOS" -> showEffectsPage(page)
            "CATÁLOGO" -> showPedalCatalogPage(page)
            "SIMULADOR VISUAL" -> showVisualSimulatorPage(page)
            "IR CAB" -> showIrPage(page)
            "PRESETS", "TIMBRES" -> showPresetsPage(page)
            "BIBLIOTECA DE TIMBRES" -> showToneLibraryPage(page)
            "FREAK IA" -> {
                page.addView(label("INTELIGÊNCIA DE TIMBRES", 16f, cyan, true))
                page.addView(label("Encontre modelos e referências por tipo de pedal. Nesta etapa, a IA organiza fontes e compatibilidades; a análise automática de áudio e a execução de modelos ainda serão integradas.", 11f, muted))
                page.addView(action("ABRIR BIBLIOTECA DE MODELOS") { openSection("BIBLIOTECA DE TIMBRES") }, LinearLayout.LayoutParams(-1, dp(48)))
            }
            "USB" -> {
                usbStatus = label("USB", 16f, Color.YELLOW, true)
                page.addView(usbStatus)
                output = label("Relatório USB", 12f, muted)
                output.setTextIsSelectable(true)
                output.gravity = Gravity.START
                output.textAlignment = TextView.TEXT_ALIGNMENT_VIEW_START
                page.addView(output)
                page.addView(action("EXAMINAR DISPOSITIVO") { scanDevices() }, LinearLayout.LayoutParams(-1, dp(48)))
                page.addView(action("DIAGNÓSTICO AVANÇADO • SOMENTE LEITURA") {
                    output.text = UsbAdvancedDiagnostic.describe(this)
                }, LinearLayout.LayoutParams(-1, dp(48)))
                page.addView(action("LER DESCRITORES BRUTOS • SOMENTE LEITURA") { inspectDescriptors() }, LinearLayout.LayoutParams(-1, dp(48)))
                page.addView(action("ROTAS DE ÁUDIO DO ANDROID") {
                    output.text = AndroidAudioRouteInspector.describe(this)
                }, LinearLayout.LayoutParams(-1, dp(48)))
                page.addView(section("IDENTIFICAÇÃO MIDI • SOMENTE LEITURA"))
                page.addView(action("IDENTIFICAR + LER PRESETS A/B/C") {
                    output.text = "Abrindo MIDI USB: identificação e leitura somente leitura dos 3 presets A/B/C (48 bytes). Nenhuma gravação será feita..."
                    CubeBabyReadOnlyMidi.identify(this) { result -> runOnUiThread { output.text = result } }
                }, LinearLayout.LayoutParams(-1, dp(48)))
                page.addView(label("Este teste identifica o pedal e consulta os 3 presets A/B/C (48 bytes) em modo somente leitura. Não grava nem altera preset, IR ou firmware.", 10f, muted))
                page.addView(section("TESTES ATIVOS • SEM COMANDOS DE CONFIGURAÇÃO"))
                page.addView(action("MONITORAR MIDI IN • 5 SEGUNDOS") {
                    output.text = "Monitorando somente MIDI IN por 5 segundos. Nenhuma mensagem será enviada."
                    UsbMidiMonitor.inspect(this) { result -> runOnUiThread { output.text = result } }
                }, LinearLayout.LayoutParams(-1, dp(48)))
                page.addView(action("TESTAR ENTRADA DE ÁUDIO USB • 3 SEGUNDOS") {
                    if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                        output.text = "Preparando captura USB..."
                        UsbAudioActiveTest.capture(this) { result -> runOnUiThread { output.text = result } }
                    } else {
                        requestPermissions(arrayOf(android.Manifest.permission.RECORD_AUDIO), 4101)
                        output.text = "Autorize o microfone; depois toque novamente no teste de entrada USB."
                    }
                }, LinearLayout.LayoutParams(-1, dp(48)))
                page.addView(action("TESTAR SAÍDA USB • TOM BAIXO") {
                    output.text = "Preparando teste de saída USB..."
                    UsbAudioActiveTest.playTone(this) { result -> runOnUiThread { output.text = result } }
                }, LinearLayout.LayoutParams(-1, dp(48)))
                page.addView(section("OBoe • PROCESSAMENTO EXTERNO USB"))
                page.addView(action("INICIAR DSP EXTERNO • CADEIA ATUAL") {
                    if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                        output.text = "Abrindo entrada e saída USB nativas em segundo plano..."
                        Thread {
                            val result = UsbOboeLoopback.start(this)
                            runOnUiThread { if (!isFinishing) output.text = result }
                        }.start()
                    } else {
                        requestPermissions(arrayOf(android.Manifest.permission.RECORD_AUDIO), 4102)
                        output.text = "Autorize a captura de áudio e depois toque novamente em INICIAR DSP EXTERNO."
                    }
                }, LinearLayout.LayoutParams(-1, dp(48)))
                page.addView(action("ESTATÍSTICAS DO LOOPBACK") {
                    output.text = UsbOboeLoopback.stats()
                }, LinearLayout.LayoutParams(-1, dp(48)))
                page.addView(action("PARAR LOOPBACK USB") {
                    output.text = UsbOboeLoopback.stop()
                }, LinearLayout.LayoutParams(-1, dp(48)))
                page.addView(label("O áudio entra pela USB, passa pela cadeia virtual selecionada no DSP nativo e retorna à saída USB. Não usa microfone nem alto-falante internos como fallback. Para aplicar mudanças na cadeia, pare e inicie novamente. Looper e afinador ainda ficam em bypass; latência e estabilidade precisam de teste físico.", 10f, Color.rgb(255,190,55)))
                scanDevices()
            }
            "AJUSTES" -> { page.addView(label("FREAK PEDAL LAB MOBILE • 0.32.0", 15f, cyan, true)); page.addView(action("SOBRE E SEGURANÇA") { showAboutDialog() }, LinearLayout.LayoutParams(-1, dp(48))) }
        }
        val nav = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setBackgroundColor(Color.rgb(12, 13, 25)) }
        listOf("PEDAL", "AMP", "EFEITOS", "CATÁLOGO", "IR CAB", "PRESETS").forEach { raw ->
            val dest = if (raw == "AMP") "AMPLIFICADORES" else raw
            val short = if (dest == "AMPLIFICADORES") "AMP" else if (dest == "CATÁLOGO") "CAT." else dest
            nav.addView(label(short, 8f, if (dest == name) cyan else muted, true).apply {
                gravity = Gravity.CENTER
                setPadding(dp(2), dp(15), dp(2), dp(15))
                setOnClickListener { openSection(dest) }
            }, LinearLayout.LayoutParams(0, -2, 1f))
        }
        root.addView(nav); setContentView(root)
    }

    private fun showEffectOrderDialog(effect: String) {
        val order = (prefs.getString("effect_order", "COMP,DRIVE,AMP,MOD,DELAY,REVERB") ?: "").split(",").toMutableList()
        val position = order.indexOf(effect)
        if (position < 0) return
        val options = mutableListOf<String>()
        if (position > 0) options.add("Mover uma posição para a esquerda")
        if (position < order.lastIndex) options.add("Mover uma posição para a direita")
        options.add("Voltar à ordem original")
        AlertDialog.Builder(this).setTitle("POSIÇÃO DO EFEITO: " + effect).setItems(options.toTypedArray()) { _, which ->
            when (options[which]) {
                "Mover uma posição para a esquerda" -> { java.util.Collections.swap(order, position, position - 1); prefs.edit().putString("effect_order", order.joinToString(",")).apply(); buildInterface() }
                "Mover uma posição para a direita" -> { java.util.Collections.swap(order, position, position + 1); prefs.edit().putString("effect_order", order.joinToString(",")).apply(); buildInterface() }
                else -> { prefs.edit().remove("effect_order").apply(); buildInterface() }
            }
        }.setNegativeButton("CANCELAR", null).show()
    }

    private fun chooseSceneToSave() {
        val scenes = arrayOf("Cena A", "Cena B", "Cena C")
        AlertDialog.Builder(this).setTitle("GUARDAR CONFIGURAÇÃO ATUAL").setItems(scenes) { _, which -> saveScene(scenes[which].last().toString()) }.setNegativeButton("CANCELAR", null).show()
    }

    private fun driveColorForHome() = Color.rgb(255, 155, 45)

    private fun saveScene(scene: String) {
        val parameters = listOf("type", "gain", "tone", "reverb", "feedback", "volume", "time", "mix", "modulation", "cabinet")
        val values = parameters.map { key -> prefs.getInt("live." + key, when (key) {
            "type" -> 3; "gain" -> 3; "tone" -> 8; "reverb" -> 5; "feedback" -> 35
            "volume" -> 80; "time" -> 16; "mix" -> 0; "modulation" -> 8; "cabinet" -> 1
            else -> 0
        }) } + listOf("irSection", "delaySection", "toneSection").map { key -> if (prefs.getBoolean(key, true)) 1 else 0 }
        prefs.edit().putString("scene_" + scene, values.joinToString(",")).apply()
        Toast.makeText(this, "Cena " + scene + " guardada neste celular.", Toast.LENGTH_SHORT).show()
    }

    private fun loadScene(scene: String) {
        val saved = prefs.getString("scene_" + scene, null)
        if (saved == null) { Toast.makeText(this, "A Cena " + scene + " ainda não foi guardada. Use GUARDAR CENA ATUAL.", Toast.LENGTH_LONG).show(); return }
        val values = saved.split(",").mapNotNull { it.toIntOrNull() }
        if (values.size != 13) { Toast.makeText(this, "Não foi possível ler esta cena.", Toast.LENGTH_SHORT).show(); return }
        val edit = prefs.edit()
        val parameters = listOf("type", "gain", "tone", "reverb", "feedback", "volume", "time", "mix", "modulation", "cabinet")
        parameters.forEachIndexed { index, key -> edit.putInt("live." + key, values[index].coerceIn(0, when (key) {
            "type", "cabinet" -> 8; "gain" -> 7; "tone", "reverb", "modulation" -> 15
            "feedback", "volume" -> 127; "time" -> 31; "mix" -> 118; else -> 127
        })) }
        listOf("irSection", "delaySection", "toneSection").forEachIndexed { index, key -> edit.putBoolean(key, values[10 + index] != 0) }
        edit.apply()
        Toast.makeText(this, "Cena " + scene + " carregada como configuração local.", Toast.LENGTH_SHORT).show()
        buildInterface()
    }
    private fun showModuleDialog(title: String, message: String) {
        AlertDialog.Builder(this).setTitle(title).setMessage(message)
            .setPositiveButton("ENTENDI", null).show()
    }

    private fun showVisualSimulatorPage(page: LinearLayout) {
        page.addView(label("LABORATÓRIO DE TIMBRES • TESTE COM ÁUDIO", 16f, cyan, true))
        page.addView(label("Escolha uma frase musical original, selecione um efeito e aperte OUVIR. O áudio sai pelo alto-falante ou fone do celular.", 11f, muted))
        page.addView(label("1 • ESCOLHA O TRECHO", 13f, Color.WHITE, true).apply { gravity = Gravity.START; setPadding(0, dp(14), 0, dp(5)) })
        val clipPicker = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, DemoGuitarClips.names)
            background = rounded(Color.rgb(22,24,39), cyan, 8)
        }
        page.addView(clipPicker, LinearLayout.LayoutParams(-1, dp(50)))
        page.addView(label("Clean: arpejo • Rock: riff com acordes • Lead: frase melódica", 10f, muted))
        val effects = listOf("Sem efeito") + PedalEffectsCatalog.groups.flatMap { group -> group.effects.map { it.name } }
        page.addView(label("2 • ESCOLHA O PEDAL", 13f, Color.WHITE, true).apply { gravity = Gravity.START; setPadding(0, dp(14), 0, dp(5)) })
        val picker = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, effects)
            setSelection(0)
            background = rounded(Color.rgb(22,24,39), purple, 8)
        }
        page.addView(picker, LinearLayout.LayoutParams(-1, dp(50)))
        val amountLabel = label("INTENSIDADE • 55%", 12f, Color.WHITE, true).apply { gravity = Gravity.START; setPadding(0, dp(12), 0, 0) }
        page.addView(amountLabel)
        val amount = SeekBar(this).apply {
            max = 100; progress = 55
            progressTintList = android.content.res.ColorStateList.valueOf(purple)
            thumbTintList = android.content.res.ColorStateList.valueOf(cyan)
        }
        page.addView(amount)
        val graph = PedalVisualSimulatorView(this)
        graph.setSimulation("Overdrive", 55)
        page.addView(label("VISUALIZAÇÃO DO PROCESSAMENTO", 12f, cyan, true).apply { setPadding(0, dp(14), 0, dp(4)) })
        page.addView(graph, LinearLayout.LayoutParams(-1, dp(190)).apply { topMargin = dp(5); bottomMargin = dp(10) })
        val explanation = label("Demonstração sonora sintetizada: timbre de corda dedilhada, não gravação de guitarra real.", 10f, muted)
        page.addView(explanation)
        fun update() {
            val selected = picker.selectedItem?.toString() ?: "Sem efeito"
            amountLabel.text = "INTENSIDADE • " + amount.progress + "%"
            graph.setSimulation(if (selected == "Sem efeito") "Overdrive" else selected, amount.progress)
            demoAudioPlayer.configure(selected, amount.progress)
            explanation.text = if (selected == "Sem efeito") "Sem efeito: frase original sintetizada, como referência dry."
                else "Áudio processado em tempo real pelo protótipo DSP: " + selected + ". Algoritmos e parâmetros ainda estão em desenvolvimento."
        }
        picker.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: AdapterView<*>?) {}
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) { update() }
        }
        amount.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar?, progress: Int, fromUser: Boolean) { update() }
            override fun onStartTrackingTouch(bar: SeekBar?) {}
            override fun onStopTrackingTouch(bar: SeekBar?) {}
        })
        val controls = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        controls.addView(action("▶ OUVIR / RECOMEÇAR") {
            update(); demoAudioPlayer.play(clipPicker.selectedItemPosition)
            Toast.makeText(this@MainActivity, "Trecho iniciado. Use STOP para encerrar.", Toast.LENGTH_SHORT).show()
        }, LinearLayout.LayoutParams(0, dp(50), 1f).apply { setMargins(0, dp(10), dp(4), 0) })
        controls.addView(action("■ STOP") { demoAudioPlayer.stop() },
            LinearLayout.LayoutParams(0, dp(50), 1f).apply { setMargins(dp(4), dp(10), 0, 0) })
        page.addView(controls)
        page.addView(action("RESTAURAR TESTE") {
            demoAudioPlayer.stop(); clipPicker.setSelection(0); picker.setSelection(0); amount.progress = 55; update()
        }, LinearLayout.LayoutParams(-1, dp(42)).apply { topMargin = dp(7) })
        page.addView(label("NOTA TÉCNICA: frases sintetizadas no próprio aplicativo com modelo de corda dedilhada e processadas pelo motor DSP. A saída é áudio do Android, mas não é captura de guitarra nem integração com a Cube Baby. Use fone ou volume moderado.", 10f, Color.rgb(255,190,55)).apply { setPadding(0, dp(12), 0, dp(8)) })
        update()
    }

    private fun showToolsDialog() {
        val options = arrayOf("Afinador nativo Cube Baby", "Bluetooth de áudio", "Metrônomo", "Tap Tempo", "Analisador de sinal")
        val details = arrayOf(
            "O afinador já existe na própria pedaleira: mantenha os footswitches B + C pressionados por aproximadamente 2 segundos para entrar ou sair do modo TUNER. Use os LEDs/knobs como indicação de afinação.",
            "Para ativar ou desativar o Bluetooth de áudio, mantenha A + B pressionados por aproximadamente 2 segundos. Bluetooth é áudio sem fio; não é o canal de edição dos parâmetros.",
            "O metrônomo integrado ao Freak será uma ferramenta independente, sem alterar o preset da pedaleira.",
            "O Tap Tempo permitirá calcular o andamento e preparar o valor TIME do delay no editor.",
            "O analisador dependerá da captura do sinal de áudio. Não confundir o áudio Bluetooth com comunicação USB-MIDI."
        )
        AlertDialog.Builder(this).setTitle("FERRAMENTAS MUSICAIS")
            .setItems(options) { _, which -> showModuleDialog(options[which].uppercase(), details[which]) }
            .setNegativeButton("FECHAR", null).show()
    }

    private fun showToneLibraryPage(page: LinearLayout) {
        page.addView(label("FREAK TONE INTELLIGENCE", 18f, cyan, true))
        page.addView(label("BUSCA DE MODELOS E REFERÊNCIAS", 12f, Color.WHITE, true).apply { setPadding(0, dp(5), 0, dp(5)) })
        page.addView(label("Pesquise por pedal, tecnologia ou nome de projeto. Os resultados abaixo são fontes reais catalogadas para investigação; o aplicativo ainda não baixa nem executa arquivos de modelo.", 10f, muted))

        val search = EditText(this).apply {
            hint = "Ex.: fuzz, overdrive, NAM, amplificador..."
            setSingleLine(true)
            setTextColor(Color.WHITE)
            setHintTextColor(muted)
            background = rounded(Color.rgb(22,24,39), purple, 9)
            setPadding(dp(12), dp(8), dp(12), dp(8))
        }
        page.addView(search, LinearLayout.LayoutParams(-1, dp(50)).apply { topMargin = dp(12) })

        val filter = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, ToneModelLibrary.effectFilters)
            background = rounded(Color.rgb(22,24,39), cyan, 8)
        }
        page.addView(filter, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(7) })
        val results = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        page.addView(results)

        fun render() {
            results.removeAllViews()
            val query = search.text.toString().trim()
            val selected = filter.selectedItem?.toString() ?: "Todos"
            val matches = ToneModelLibrary.sources.filter { source ->
                val textMatch = query.isBlank() ||
                    source.name.contains(query, true) ||
                    source.kind.contains(query, true) ||
                    source.description.contains(query, true) ||
                    source.format.contains(query, true) ||
                    source.compatibleEffects.any { it.contains(query, true) }
                val effectMatch = selected == "Todos" ||
                    source.compatibleEffects.any { it.contains(selected, true) } ||
                    (selected == "Distorção" && source.compatibleEffects.any { it.contains("Overdrive", true) })
                textMatch && effectMatch
            }
            results.addView(label(matches.size.toString() + " FONTE(S) ENCONTRADA(S)", 12f, cyan, true).apply {
                setPadding(0, dp(13), 0, dp(7))
            })
            if (matches.isEmpty()) {
                results.addView(label("Nenhuma fonte catalogada para esse filtro. Tente outro termo ou abra o catálogo comunitário.", 11f, muted))
            }
            matches.forEach { source ->
                val box = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(12), dp(11), dp(12), dp(11))
                    background = rounded(Color.rgb(18,21,36), purple, 11)
                    layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(9) }
                }
                box.addView(label(source.name, 14f, Color.WHITE, true))
                box.addView(label(source.kind.uppercase(), 9f, cyan, true).apply { setPadding(0, dp(3), 0, dp(5)) })
                box.addView(label(source.description, 10f, muted))
                box.addView(label("FORMATOS: " + source.format, 10f, Color.WHITE, true).apply { setPadding(0, dp(7), 0, dp(2)) })
                box.addView(label("APLICAÇÕES: " + source.compatibleEffects.joinToString(" • "), 10f, muted))
                box.addView(label("STATUS: " + source.status, 9f, Color.rgb(255,190,55), true).apply { setPadding(0, dp(6), 0, dp(4)) })
                box.addView(action("ABRIR FONTE OFICIAL") {
                    try {
                        startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(source.url)))
                    } catch (_: Exception) {
                        Toast.makeText(this@MainActivity, "Não foi possível abrir o navegador.", Toast.LENGTH_SHORT).show()
                    }
                }, LinearLayout.LayoutParams(-1, dp(42)).apply { topMargin = dp(5) })
                results.addView(box)
            }
        }
        search.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { render() }
            override fun afterTextChanged(s: android.text.Editable?) {}
        })
        filter.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: AdapterView<*>?) {}
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) { render() }
        }
        page.addView(action("ABRIR CATÁLOGO TONE3000") {
            startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.tone3000.com/")))
        }, LinearLayout.LayoutParams(-1, dp(46)).apply { topMargin = dp(5) })
        page.addView(label("IMPORTANTE: encontrar um modelo não significa que ele já possa ser carregado. O próximo trabalho técnico é implementar o importador, validar formatos/licenças e integrar um runtime compatível ao Android sem comprometer a latência.", 10f, Color.rgb(255,190,55)).apply {
            setPadding(0, dp(12), 0, dp(8))
        })
        render()
    }

    private fun showToneAiDialog() {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(8), dp(18), 0) }
        fun field(hintText: String): EditText = EditText(this).apply { hint = hintText; setSingleLine(true) }
        val artist = field("Artista ou banda — ex.: Pink Floyd")
        val song = field("Música — ex.: Comfortably Numb")
        val target = field("Timbre desejado — ex.: solo próximo ao original")
        box.addView(artist); box.addView(song); box.addView(target)
        AlertDialog.Builder(this).setTitle("FREAK IA • CONSTRUTOR DE TIMBRES").setView(box)
            .setNegativeButton("Fechar", null)
            .setPositiveButton("Consultar referências") { _, _ ->
                val a = artist.text.toString().trim(); val s = song.text.toString().trim(); val t = target.text.toString().trim()
                if (a.isBlank() || s.isBlank()) Toast.makeText(this, "Informe artista e música.", Toast.LENGTH_SHORT).show()
                else {
                    val query = java.net.URLEncoder.encode(a + " " + s + " guitar tone settings effects amp " + t, "UTF-8")
                    startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.google.com/search?q=" + query)))
                }
            }.show()
        Toast.makeText(this, "Nesta versão, a pesquisa abre referências online; a análise por IA será integrada na próxima etapa.", Toast.LENGTH_LONG).show()
    }

    private fun captureCurrentSnapshot(): String {
        val defaults = mapOf(
            "type" to 3, "gain" to 3, "tone" to 8, "reverb" to 5,
            "feedback" to 35, "volume" to 80, "time" to 16,
            "mix" to 0, "modulation" to 8, "cabinet" to 1
        )
        val params = listOf("type", "gain", "tone", "reverb", "feedback", "volume", "time", "mix", "modulation", "cabinet")
        val values = params.map { key -> prefs.getInt("live." + key, defaults[key] ?: 0) }
        val sections = listOf("irSection", "delaySection", "toneSection").map { if (prefs.getBoolean(it, true)) 1 else 0 }
        return (values + sections).joinToString(",")
    }

    private fun applySnapshot(raw: String): Boolean {
        val values = raw.split(",").mapNotNull { it.toIntOrNull() }
        if (values.size != 13) return false
        val limits = listOf(8, 7, 15, 15, 127, 127, 31, 118, 15, 8)
        val params = listOf("type", "gain", "tone", "reverb", "feedback", "volume", "time", "mix", "modulation", "cabinet")
        val edit = prefs.edit()
        params.forEachIndexed { index, key -> edit.putInt("live." + key, values[index].coerceIn(0, limits[index])) }
        listOf("irSection", "delaySection", "toneSection").forEachIndexed { index, key -> edit.putBoolean(key, values[10 + index] != 0) }
        edit.apply()
        return true
    }

    private fun showPresetLibraryDialog() {
        val custom = prefs.getStringSet("custom_presets", emptySet())?.toList()?.sorted() ?: emptyList()
        val factory = listOf("Clean Glass", "Blues Drive", "Classic Rock")
        val names = factory + custom
        AlertDialog.Builder(this).setTitle("BIBLIOTECA DE TIMBRES • " + names.size)
            .setItems(names.toTypedArray()) { _, which ->
                val name = names[which]
                if (name in factory) {
                    applyPreset(name)
                } else {
                    val saved = prefs.getString("custom." + name, null)
                    if (saved != null && applySnapshot(saved)) {
                        selectedPreset = name
                        prefs.edit().putString("selected_preset", name).apply()
                        Toast.makeText(this, "Timbre completo carregado: " + name, Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(this, "Este timbre antigo precisa ser recriado para incluir todos os blocos.", Toast.LENGTH_LONG).show()
                    }
                }
                openSection("PRESETS")
            }
            .setPositiveButton("CRIAR TIMBRE") { _, _ ->
                val input = EditText(this).apply { hint = "Nome do timbre" }
                AlertDialog.Builder(this).setTitle("SALVAR TIMBRE COMPLETO").setView(input)
                    .setNegativeButton("CANCELAR", null).setPositiveButton("SALVAR") { _, _ ->
                        val name = input.text.toString().trim()
                        if (name.isNotBlank()) {
                            val set = prefs.getStringSet("custom_presets", emptySet())?.toMutableSet() ?: mutableSetOf()
                            set.add(name)
                            prefs.edit().putStringSet("custom_presets", set)
                                .putString("custom." + name, captureCurrentSnapshot())
                                .putString("selected_preset", name).apply()
                            selectedPreset = name
                            Toast.makeText(this, "Timbre completo salvo: " + name, Toast.LENGTH_SHORT).show()
                            openSection("PRESETS")
                        }
                    }.show()
            }.setNegativeButton("FECHAR", null).show()
    }

    private fun showAboutDialog() {
        AlertDialog.Builder(this).setTitle("Freak Pedal Lab 0.32.0")
            .setMessage("Editor local e presets demonstrativos. A identificação MIDI e a leitura A/B/C (memória 5, 48 bytes) são somente leitura. A gravação de presets, parâmetros e IR continua bloqueada até validar a compatibilidade física desta revisão.\n\nA pesquisa online ainda não é uma IA que analisa e converte timbres automaticamente.")
            .setPositiveButton("Entendi", null).show()
    }

    private fun addSectionToggle(container: LinearLayout, key: String, title: String, tint: Int) {
        val toggle = CheckBox(this).apply {
            text = title
            textSize = 11f
            setTextColor(Color.WHITE)
            buttonTintList = android.content.res.ColorStateList.valueOf(tint)
            isChecked = prefs.getBoolean(key, true)
            setOnCheckedChangeListener { _, checked -> prefs.edit().putBoolean(key, checked).apply() }
        }
        container.addView(toggle)
    }


    private fun pedalBoardOrder(): MutableList<String> {
        val saved = prefs.getString("virtual_pedal_board", "") ?: ""
        return saved.split("|").filter { it.isNotBlank() && PedalEffectsCatalog.groups.flatMap { g -> g.effects }.any { e -> e.name == it } }.toMutableList()
    }

    private fun savePedalBoard(order: List<String>) {
        prefs.edit().putString("virtual_pedal_board", order.joinToString("|")).apply()
    }

    private fun addPedalToBoard(effect: PedalEffectsCatalog.Effect) {
        val order = pedalBoardOrder()
        if (effect.name !in order) {
            order.add(effect.name)
            savePedalBoard(order)
            Toast.makeText(this, effect.name + " adicionado à pedaleira", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, effect.name + " já está na pedaleira", Toast.LENGTH_SHORT).show()
        }
        openSection("CATÁLOGO")
    }

    private fun showPedalCatalogPage(page: LinearLayout) {
        val allEffects = PedalEffectsCatalog.groups.flatMap { it.effects }
        page.addView(label("SUA PEDALEIRA VIRTUAL", 18f, Color.WHITE, true))
        page.addView(label("Escolha os pedais abaixo para montar sua cadeia. Segure um pedal na cadeia e arraste para mudar a posição. Toque em AJUSTAR para configurar.", 10f, muted))
        page.addView(label("CADEIA ATUAL • ARRASTE PARA REORDENAR", 13f, cyan, true).apply { setPadding(0, dp(15), 0, dp(6)) })
        val board = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(9), dp(9), dp(9), dp(9))
            background = rounded(Color.rgb(13, 18, 31), cyan, 12)
        }
        val order = pedalBoardOrder()
        if (order.isEmpty()) {
            board.addView(label("Sua cadeia está vazia. Adicione pedais pelo catálogo abaixo.", 11f, muted).apply { setPadding(dp(8), dp(16), dp(8), dp(16)) })
        } else {
            order.toList().forEachIndexed { index, name ->
                val effect = allEffects.firstOrNull { it.name == name } ?: return@forEachIndexed
                val tint = if (effect.support == PedalEffectsCatalog.Support.NATIVE) Color.rgb(55,220,115) else purple
                val tile = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(10), dp(8), dp(10), dp(8))
                    background = rounded(Color.rgb(24, 27, 44), tint, 10)
                    tag = effect.name
                    setOnLongClickListener {
                        val clip = android.content.ClipData.newPlainText("pedal", effect.name)
                        if (Build.VERSION.SDK_INT >= 24) startDragAndDrop(clip, View.DragShadowBuilder(this), effect.name, 0)
                        else @Suppress("DEPRECATION") startDrag(clip, View.DragShadowBuilder(this), effect.name, 0)
                        true
                    }
                    setOnDragListener { target, event ->
                        when (event.action) {
                            android.view.DragEvent.ACTION_DRAG_STARTED -> event.localState is String
                            android.view.DragEvent.ACTION_DRAG_ENTERED -> { target.alpha = 0.55f; true }
                            android.view.DragEvent.ACTION_DRAG_EXITED -> { target.alpha = 1f; true }
                            android.view.DragEvent.ACTION_DROP -> {
                                target.alpha = 1f
                                val moving = event.localState as? String
                                val current = pedalBoardOrder()
                                val from = current.indexOf(moving)
                                val to = current.indexOf(effect.name)
                                if (from >= 0 && to >= 0 && from != to) {
                                    val item = current.removeAt(from)
                                    current.add(to, item)
                                    savePedalBoard(current)
                                    openSection("CATÁLOGO")
                                }
                                true
                            }
                            android.view.DragEvent.ACTION_DRAG_ENDED -> { target.alpha = 1f; true }
                            else -> true
                        }
                    }
                }
                val heading = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                heading.addView(label("%02d  ⋮⋮  %s".format(index + 1, effect.name), 13f, Color.WHITE, true), LinearLayout.LayoutParams(0, dp(34), 1f))
                heading.addView(label(if (prefs.getBoolean("pedal_on_" + effect.name, true)) "● LIGADO" else "○ DESLIGADO", 9f, tint, true))
                tile.addView(heading)
                val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
                actions.addView(action("LIGAR / DESLIGAR") {
                    val key = "pedal_on_" + effect.name
                    prefs.edit().putBoolean(key, !prefs.getBoolean(key, true)).apply()
                    openSection("CATÁLOGO")
                }, LinearLayout.LayoutParams(0, dp(38), 1f).apply { setMargins(dp(2), dp(3), dp(2), 0) })
                actions.addView(action("AJUSTAR") { showVirtualPedalControls(effect) }, LinearLayout.LayoutParams(0, dp(38), 1f).apply { setMargins(dp(2), dp(3), dp(2), 0) })
                actions.addView(action("REMOVER") {
                    val updated = pedalBoardOrder().apply { remove(effect.name) }
                    savePedalBoard(updated)
                    openSection("CATÁLOGO")
                }, LinearLayout.LayoutParams(0, dp(38), 1f).apply { setMargins(dp(2), dp(3), dp(2), 0) })
                tile.addView(actions)
                board.addView(tile, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
            }
        }
        page.addView(board)
        page.addView(action("LIMPAR CADEIA") {
            AlertDialog.Builder(this).setTitle("Limpar pedaleira virtual?")
                .setMessage("Todos os pedais serão removidos da cadeia. Os ajustes individuais continuarão salvos.")
                .setNegativeButton("CANCELAR", null)
                .setPositiveButton("LIMPAR") { _, _ -> savePedalBoard(emptyList()); openSection("CATÁLOGO") }.show()
        }, LinearLayout.LayoutParams(-1, dp(42)).apply { topMargin = dp(6) })

        page.addView(label("CATÁLOGO COMPLETO • 18 PEDAIS", 17f, Color.WHITE, true).apply { setPadding(0, dp(18), 0, dp(5)) })
        page.addView(label("No modo DSP externo, o processamento ocorre no celular. A indicação Cube Baby identifica efeitos também existentes no pedal, não significa que os controles já sejam enviados ao hardware.", 10f, Color.rgb(255,190,55)))
        page.addView(label("Toque em ADICIONAR para inserir qualquer pedal na sua cadeia. Cada item possui controles configuráveis e estado independente.", 10f, muted))
        PedalEffectsCatalog.groups.forEach { group ->
            page.addView(label(group.name.uppercase(), 14f, cyan, true).apply { setPadding(0, dp(14), 0, dp(6)) })
            group.effects.forEach { effect ->
                val inBoard = effect.name in order
                val native = effect.support == PedalEffectsCatalog.Support.NATIVE
                val tint = when (effect.support) {
                    PedalEffectsCatalog.Support.NATIVE -> Color.rgb(55,220,115)
                    PedalEffectsCatalog.Support.UTILITY -> cyan
                    PedalEffectsCatalog.Support.EXPANSION -> Color.rgb(255,174,40)
                }
                val box = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(12), dp(10), dp(12), dp(10))
                    background = rounded(Color.rgb(18,20,34), tint, 12)
                    layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(7) }
                }
                val head = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                head.addView(label(effect.name, 13f, Color.WHITE, true), LinearLayout.LayoutParams(0, -2, 1f))
                head.addView(label(when (effect.support) {
                    PedalEffectsCatalog.Support.NATIVE -> "TAMBÉM NA CUBE BABY"
                    PedalEffectsCatalog.Support.UTILITY -> "UTILIDADE"
                    else -> "EXPANSÃO FREAK"
                }, 8f, tint, true))
                box.addView(head)
                box.addView(label(effect.summary, 10f, muted).apply { gravity = Gravity.START; setPadding(0, dp(5), 0, dp(7)) })
                box.addView(action(if (inBoard) "✓ ADICIONADO À CADEIA" else "+ ADICIONAR À PEDALEIRA") {
                    addPedalToBoard(effect)
                }, LinearLayout.LayoutParams(-1, dp(40)))
                page.addView(box)
            }
        }
        page.addView(label("ESTADO DE IMPLEMENTAÇÃO", 12f, Color.rgb(255,190,55), true).apply { setPadding(0, dp(12), 0, dp(4)) })
        page.addView(label("Esta etapa implementa seleção, organização por arrastar, liga/desliga e armazenamento dos parâmetros no celular. No modo USB externo, 15 efeitos têm processamento DSP inicial no celular. Pitch Shifter ainda está em bypass experimental; Looper e afinador também permanecem em bypass técnico. A comunicação de controle com a Cube Baby ainda está em investigação e nenhum comando de configuração é enviado ao hardware.", 10f, muted))
    }

    private fun showVirtualPedalControls(effect: PedalEffectsCatalog.Effect) {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(8), dp(18), 0) }
        effect.controls.forEachIndexed { index, control ->
            val key = "virtual_param_" + effect.name + "_" + index
            val initial = prefs.getInt(key, 50).coerceIn(0, 100)
            val value = label(control + " • " + initial + "%", 11f, Color.WHITE, true)
            box.addView(value)
            val slider = SeekBar(this).apply {
                max = 100
                progress = initial
                progressTintList = android.content.res.ColorStateList.valueOf(cyan)
                thumbTintList = android.content.res.ColorStateList.valueOf(cyan)
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                        value.text = control + " • " + progress + "%"
                        if (fromUser) prefs.edit().putInt(key, progress).apply()
                    }
                    override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                    override fun onStopTrackingTouch(seekBar: SeekBar?) {}
                })
            }
            box.addView(slider)
        }
        if (effect.controls.isEmpty()) box.addView(label("Este pedal não possui parâmetros ajustáveis nesta versão.", 11f, muted))
        AlertDialog.Builder(this).setTitle("AJUSTES • " + effect.name).setView(ScrollView(this).apply { addView(box) })
            .setPositiveButton("SALVAR", null).show()
    }

    private fun showAmplifierPage(page: LinearLayout) {
        page.addView(label("9 PRÉ-AMPLIFICADORES DE FÁBRICA", 16f, Color.WHITE, true))
        page.addView(label("TYPE seleciona o modelo; GAIN e TONE são compartilhados com a mesa PEDAL.", 10f, muted))
        val selected = prefs.getInt("live.type", 3)
        CubeBabyCatalog.preamps.groupBy { it.family }.forEach { (family, models) ->
            page.addView(label(family.uppercase(), 12f, cyan, true).apply { setPadding(0, dp(12), 0, dp(5)) })
            models.forEach { model ->
                val active = model.value == selected
                page.addView(action((if (active) "●  " else "○  ") + (model.value + 1) + ". " + model.name) {
                    prefs.edit().putInt("live.type", model.value).apply()
                    openSection("AMPLIFICADORES")
                }, LinearLayout.LayoutParams(-1, dp(46)).apply { bottomMargin = dp(3) })
            }
        }
        val controls = card(); page.addView(controls)
        addSectionToggle(controls, "toneSection", "ATIVAR BLOCO AMP / TONE", Color.rgb(255,155,45))
        addControl(controls, "gain", "GAIN", CubeBabyCatalog.GAIN_MAX, 3, Color.rgb(255,155,45))
        addControl(controls, "tone", "TONE", CubeBabyCatalog.TONE_MAX, 8, Color.rgb(255,155,45))
    }

    private fun showEffectsPage(page: LinearLayout) {
        page.addView(label("EFEITOS NATIVOS DA CUBE BABY", 16f, Color.WHITE, true))
        page.addView(label("Chorus/Phaser, Delay e Reverb. O centro do MOD desliga a modulação.", 10f, muted))
        val mod = card(); page.addView(mod)
        addSectionToggle(mod, "delaySection", "ATIVAR BLOCO MOD / DELAY", purple)
        mod.addView(label("MODULAÇÃO • " + CubeBabyCatalog.modulationName(prefs.getInt("live.modulation", 8)), 14f, purple, true))
        addControl(mod, "modulation", "MOD • 0–6 CHORUS / 7–8 OFF / 9–15 PHASER", CubeBabyCatalog.MOD_MAX, CubeBabyCatalog.MOD_OFF, purple)
        val delay = card(); page.addView(delay); delay.addView(label("DELAY", 14f, cyan, true))
        addControl(delay, "time", "TIME", CubeBabyCatalog.TIME_MAX, 16, cyan)
        addControl(delay, "feedback", "FB • REPETIÇÕES", CubeBabyCatalog.FEEDBACK_MAX, 35, cyan)
        addControl(delay, "mix", "MIX • 0 DESLIGA", CubeBabyCatalog.MIX_MAX, 0, cyan)
        val reverb = card(); page.addView(reverb); reverb.addView(label("REVERB", 14f, purple, true))
        addControl(reverb, "reverb", "REVERB • 0 DESLIGA", CubeBabyCatalog.REVERB_MAX, 5, purple)
        page.addView(label("As alterações refletem na mesa PEDAL e no preset local. Escrita no hardware permanece bloqueada até validação USB-MIDI.", 10f, muted))
    }

    private fun showIrPage(page: LinearLayout) {
        page.addView(label("IMPULSE RESPONSE • IR CAB", 16f, Color.WHITE, true))
        page.addView(label("Uma posição desligada e oito gabinetes de fábrica. A seleção atualiza o mesmo parâmetro da mesa PEDAL.", 10f, muted))
        val selected = prefs.getInt("live.cabinet", 1)
        val irSwitch = card(); page.addView(irSwitch)
        addSectionToggle(irSwitch, "irSection", "ATIVAR BLOCO IR / REVERB", cyan)
        CubeBabyCatalog.cabinets.forEach { cab ->
            val active = cab.value == selected
            page.addView(action((if (active) "●  " else "○  ") + cab.value + " • " + cab.name + " | " + cab.description) {
                prefs.edit().putInt("live.cabinet", cab.value).apply()
                openSection("IR CAB")
            }, LinearLayout.LayoutParams(-1, dp(52)).apply { bottomMargin = dp(3) })
        }
        page.addView(label("IR PERSONALIZADO", 14f, cyan, true).apply { setPadding(0, dp(14), 0, dp(5)) })
        page.addView(label("Próxima etapa: importar WAV, visualizar forma de onda, validar formato e preparar backup por slot. A gravação física só será liberada após teste de protocolo e confirmação de sobrescrita.", 10f, muted))
    }

    private fun showPresetsPage(page: LinearLayout) {
        page.addView(label("PRESETS • A / B / C", 16f, Color.WHITE, true))
        page.addView(label("Três cenas locais independentes para preparar e comparar timbres. Ainda não são gravações na memória física da pedaleira.", 10f, muted))
        listOf("A", "B", "C").forEach { slot ->
            val box = card(); box.addView(label("PRESET " + slot, 14f, cyan, true))
            box.addView(action("CARREGAR CONFIGURAÇÃO " + slot) { loadScene(slot) }, LinearLayout.LayoutParams(-1, dp(42)))
            box.addView(action("SALVAR CONFIGURAÇÃO ATUAL EM " + slot) { saveScene(slot) }, LinearLayout.LayoutParams(-1, dp(42)))
            page.addView(box)
        }
        page.addView(action("BIBLIOTECA DE TIMBRES") { showPresetLibraryDialog() }, LinearLayout.LayoutParams(-1, dp(48)))
        listOf("Clean Glass", "Blues Drive", "Classic Rock").forEach { preset ->
            page.addView(action("CARREGAR • " + preset) { applyPreset(preset); openSection("PRESETS") }, LinearLayout.LayoutParams(-1, dp(44)))
        }
    }

    private fun showEffectPanel() {
        effectPanel.removeAllViews()
        effectPanel.addView(label("MESA DE EFEITOS • CUBE BABY", 18f, Color.WHITE, true))
        effectPanel.addView(label("Todos os módulos em uma única tela. Ajuste cada controle e combine os blocos.", 10f, muted))
        effectPanel.addView(label("SIMULAÇÃO LOCAL • NENHUM PARÂMETRO É ENVIADO À PEDALEIRA", 9f, Color.rgb(255,190,55), true))

        val driveColor = Color.rgb(255,155,45)
        val modColor = purple
        val spaceColor = cyan
        val outputColor = Color.rgb(55,220,115)

        fun addGroup(title: String, description: String, key: String?, tint: Int, controls: (LinearLayout) -> Unit) {
            val group = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(11), dp(10), dp(11), dp(9))
                background = rounded(Color.rgb(15,17,30), tint, 12)
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) }
            }
            val heading = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            val titleView = label(title, 14f, tint, true).apply { gravity = Gravity.START or Gravity.CENTER_VERTICAL }
            heading.addView(titleView, LinearLayout.LayoutParams(0, dp(34), 1f))
            if (key != null) {
                val enabled = CheckBox(this).apply {
                    text = "ATIVO"; textSize = 10f; setTextColor(Color.WHITE)
                    buttonTintList = android.content.res.ColorStateList.valueOf(tint)
                    isChecked = prefs.getBoolean(key, true)
                    setOnCheckedChangeListener { _, checked -> prefs.edit().putBoolean(key, checked).apply() }
                }
                heading.addView(enabled)
            }
            group.addView(heading)
            group.addView(label(description, 10f, muted).apply { gravity = Gravity.START })
            controls(group)
            effectPanel.addView(group)
        }

        addGroup("01 • PREAMP / DRIVE", "TYPE seleciona um dos 9 modelos. GAIN e TONE moldam o pré-amplificador.", "toneSection", driveColor) { group ->
            addControl(group, "type", "TYPE", 8, 3, driveColor)
            addControl(group, "gain", "GAIN", 7, 3, driveColor)
            addControl(group, "tone", "TONE", 15, 8, driveColor)
        }
        addGroup("02 • MODULAÇÃO + DELAY", "MOD: chorus nas posições baixas, desligado no centro e phaser nas altas. MIX, FB e TIME controlam o delay.", "delaySection", modColor) { group ->
            addControl(group, "modulation", "MOD", 15, 8, modColor)
            addControl(group, "time", "TIME", 31, 16, modColor)
            addControl(group, "feedback", "FB • REPETIÇÕES", 127, 35, modColor)
            addControl(group, "mix", "MIX • DELAY", 118, 0, modColor)
        }
        addGroup("03 • REVERB + IR CAB", "Ambiência e simulação de gabinete, agrupadas no bloco A da pedaleira.", "irSection", spaceColor) { group ->
            addControl(group, "reverb", "REVERB", 15, 5, spaceColor)
            addControl(group, "cabinet", "IR CAB • 0 DESLIGADO / 1–8 GABINETES", 8, 1, spaceColor)
        }
        addGroup("04 • SAÍDA MASTER", "Volume geral do preset. Ajuste com cuidado para evitar saltos de volume.", null, outputColor) { group ->
            addControl(group, "volume", "VOLUME", 127, 80, outputColor)
        }
        effectPanel.addView(label("REFERÊNCIA DE OPERAÇÃO: A = REVERB / IR • B = MOD / DELAY • C = PREAMP", 9f, muted, true).apply {
            setPadding(0, dp(12), 0, dp(2))
        })
    }

    private fun formatControlValue(parameter: String, title: String, value: Int, maximum: Int): String {
        return when (parameter) {
            "type" -> title + " • " + (value + 1) + " / 9 • " + (CubeBabyCatalog.preamps.getOrNull(value)?.name ?: "Modelo")
            "cabinet" -> title + " • " + (CubeBabyCatalog.cabinets.getOrNull(value)?.name ?: value.toString())
            "modulation" -> title + " • " + CubeBabyCatalog.modulationName(value) + " (" + value + "/" + maximum + ")"
            else -> title + "   " + value + " / " + maximum
        }
    }

    private fun addControl(container: LinearLayout, parameter: String, title: String, maximum: Int, initial: Int, tint: Int) {
        val stored = prefs.getInt("live.$parameter", initial).coerceIn(0, maximum)
        val value = label(formatControlValue(parameter, title, stored, maximum), 11f, Color.WHITE, true).apply {
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
        }
        container.addView(value)
        val seek = SeekBar(this).apply {
            max = maximum
            progress = stored
            progressTintList = android.content.res.ColorStateList.valueOf(tint)
            thumbTintList = android.content.res.ColorStateList.valueOf(tint)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar: SeekBar?, progress: Int, fromUser: Boolean) {
                    value.text = formatControlValue(parameter, title, progress, maximum)
                    if (fromUser) prefs.edit().putInt("live.$parameter", progress).apply()
                }
                override fun onStartTrackingTouch(bar: SeekBar?) {}
                override fun onStopTrackingTouch(bar: SeekBar?) {}
            })
        }
        container.addView(seek)
    }

    private fun applyPreset(name: String) {
        selectedPreset = name
        val values = when (name) {
            "Clean Glass" -> mapOf("type" to 1, "gain" to 1, "tone" to 12, "reverb" to 5, "feedback" to 22, "volume" to 80, "time" to 14, "mix" to 16, "modulation" to 8, "cabinet" to 3)
            "Blues Drive" -> mapOf("type" to 4, "gain" to 4, "tone" to 9, "reverb" to 5, "feedback" to 28, "volume" to 80, "time" to 16, "mix" to 18, "modulation" to 8, "cabinet" to 4)
            "Classic Rock" -> mapOf("type" to 7, "gain" to 6, "tone" to 8, "reverb" to 4, "feedback" to 36, "volume" to 80, "time" to 15, "mix" to 24, "modulation" to 8, "cabinet" to 6)
            else -> mapOf("type" to 3, "gain" to 3, "tone" to 8, "reverb" to 5, "feedback" to 35, "volume" to 80, "time" to 16, "mix" to 0, "modulation" to 8, "cabinet" to 1)
        }
        val edit = prefs.edit().putString("selected_preset", name)
        for ((key, value) in values) edit.putInt("live." + key, value)
        edit.putBoolean("toneSection", true).putBoolean("delaySection", true).putBoolean("irSection", true)
        edit.apply()
        Toast.makeText(this, "$name carregado como timbre local", Toast.LENGTH_SHORT).show()
    }

    private fun scanDevices() {
        val device = usbManager.deviceList.values.firstOrNull()
        if (device == null) {
            usbStatus.text = "USB NÃO CONECTADA"
            output.text = "Nenhum dispositivo USB encontrado. Verifique o cabo OTG."
        } else if (usbManager.hasPermission(device)) {
            usbStatus.text = "● USB CONECTADA • " + hex(device.vendorId) + ":" + hex(device.productId)
            output.text = describeDevice(device)
        } else {
            usbStatus.text = "DISPOSITIVO ENCONTRADO • AUTORIZAÇÃO PENDENTE"
            output.text = describeDevice(device)
        }
    }

    private fun inspectDescriptors() {
        val device = usbManager.deviceList.values.firstOrNull()
        if (device == null) { output.text = "Nenhum dispositivo USB encontrado."; return }
        if (!usbManager.hasPermission(device)) {
            output.text = "Permissão USB necessária. Autorize o dispositivo primeiro."
            requestPermission(device); return
        }
        val connection = usbManager.openDevice(device)
        if (connection == null) { output.text = "Não foi possível abrir o dispositivo para leitura."; return }
        try {
            val raw = connection.rawDescriptors
            output.text = if (raw == null || raw.isEmpty()) "Android não retornou descritores brutos." else formatDescriptors(raw)
        } catch (e: Exception) {
            output.text = "Falha na leitura: " + e.javaClass.simpleName + ": " + (e.message ?: "sem detalhes")
        } finally { connection.close() }
    }

    private fun formatDescriptors(raw: ByteArray): String {
        val result = StringBuilder()
        result.append("FREAK PEDAL LAB — DESCRITORES USB\nModo somente leitura • Bytes: " + raw.size + "\n\n")
        var offset = 0
        var index = 0
        while (offset + 1 < raw.size) {
            val length = raw[offset].toInt() and 255
            val type = raw[offset + 1].toInt() and 255
            if (length < 2 || offset + length > raw.size) {
                result.append("Descritor inválido/truncado no offset " + offset + " (bLength=" + length + ").\n")
                break
            }
            val bytes = (offset until offset + length).joinToString(" ") { "%02X".format(raw[it].toInt() and 255) }
            val label = when (type) {
                1 -> "DEVICE"; 2 -> "CONFIGURATION"; 4 -> "INTERFACE"; 5 -> "ENDPOINT"
                0x24 -> "CLASS-SPECIFIC INTERFACE"; 0x25 -> "CLASS-SPECIFIC ENDPOINT"; else -> "UNKNOWN"
            }
            result.append("#" + index + " offset=" + offset + " length=" + length + " type=0x" + "%02X".format(type) + " " + label + "\n  " + bytes + "\n")
            index++; offset += length
        }
        result.append("\nA ausência neste buffer não prova ausência de descritores MIDI.")
        return result.toString()
    }

    private fun describeDevice(device: UsbDevice): String {
        val b = StringBuilder()
        b.append("Dispositivo detectado\nNome: " + device.deviceName)
        b.append("\nVID: 0x" + hex(device.vendorId) + "\nPID: 0x" + hex(device.productId))
        b.append("\nFabricante: " + (device.manufacturerName ?: "não informado"))
        b.append("\nProduto: " + (device.productName ?: "não informado"))
        b.append("\nInterfaces: " + device.interfaceCount)
        b.append("\nPermissão: " + if (usbManager.hasPermission(device)) "concedida" else "não concedida")
        for (i in 0 until device.interfaceCount) {
            val intf = device.getInterface(i)
            b.append("\n\nInterface " + i + ":\nClasse: " + intf.interfaceClass + "\nSubclasse: " + intf.interfaceSubclass + "\nProtocolo: " + intf.interfaceProtocol)
            for (e in 0 until intf.endpointCount) {
                val ep = intf.getEndpoint(e)
                val direction = if (ep.direction == UsbConstants.USB_DIR_IN) "IN" else "OUT"
                val type = when (ep.type) {
                    UsbConstants.USB_ENDPOINT_XFER_BULK -> "BULK"
                    UsbConstants.USB_ENDPOINT_XFER_INT -> "INTERRUPT"
                    UsbConstants.USB_ENDPOINT_XFER_ISOC -> "ISOCHRONOUS"
                    else -> "CONTROL/UNKNOWN"
                }
                b.append("\n  Endpoint " + e + ": " + direction + " / " + type + " / 0x" + ep.address.toString(16))
            }
        }
        b.append("\n\nInventário passivo. MIDI ainda não validado.")
        return b.toString()
    }

    private fun requestPermission(device: UsbDevice) {
        val intent = Intent(permissionAction).setPackage(packageName)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
        usbManager.requestPermission(device, PendingIntent.getBroadcast(this, 0, intent, flags))
    }

    private fun refreshUsbStatus() {
        val device = usbManager.deviceList.values.firstOrNull()
        if (device != null && usbManager.hasPermission(device))
            usbStatus.text = "● USB CONECTADA • " + hex(device.vendorId) + ":" + hex(device.productId)
    }

    private fun card() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        setPadding(dp(14), dp(14), dp(14), dp(14))
        background = rounded(panel, Color.rgb(70,68,105), 16)
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(15) }
    }
    private fun section(value: String) = label(value, 13f, muted, true).apply {
        gravity = Gravity.CENTER
        textAlignment = TextView.TEXT_ALIGNMENT_CENTER
        setPadding(dp(3), dp(5), dp(3), dp(9))
    }
    private fun label(value: String, size: Float, color: Int, bold: Boolean = false) =
        TextView(this).apply {
            text = value; textSize = size; setTextColor(color)
            gravity = Gravity.CENTER
            textAlignment = TextView.TEXT_ALIGNMENT_CENTER
            setLineSpacing(dp(2).toFloat(), 1.0f)
            if (bold) typeface = Typeface.create("sans-serif", Typeface.BOLD_ITALIC)
        }
    private fun action(name: String, callback: () -> Unit) = Button(this).apply {
        text = name; textSize = 10f; setTextColor(Color.WHITE)
        typeface = Typeface.create("sans-serif", Typeface.BOLD_ITALIC)
        background = rounded(Color.rgb(35,25,53), purple, 10)
        setOnClickListener { callback() }
    }
    private fun rounded(fill: Int, stroke: Int, radius: Int) = GradientDrawable().apply {
        setColor(fill); cornerRadius = dp(radius).toFloat(); setStroke(dp(1), stroke)
    }
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    private fun hex(value: Int) = value.toString(16).uppercase().padStart(4, '0')

    override fun onStart() {
        super.onStart()
        val filter = IntentFilter(permissionAction)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(permissionReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        else {
            @Suppress("DEPRECATION")
            registerReceiver(permissionReceiver, filter)
        }
    }
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 4101 || requestCode == 4102) {
            val granted = grantResults.isNotEmpty() &&
                grantResults[0] == android.content.pm.PackageManager.PERMISSION_GRANTED
            output.text = when {
                !granted -> "Permissão negada. Nenhuma captura foi iniciada."
                requestCode == 4101 -> "Permissão concedida. Toque novamente em TESTAR ENTRADA DE ÁUDIO USB."
                else -> "Permissão concedida. Toque novamente em INICIAR DSP EXTERNO."
            }
        }
    }

    override fun onDestroy() {
        demoAudioPlayer.stop()
        super.onDestroy()
    }
    override fun onStop() {
        try { unregisterReceiver(permissionReceiver) } catch (_: IllegalArgumentException) {}
        super.onStop()
    }
}
