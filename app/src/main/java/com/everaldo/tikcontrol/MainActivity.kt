package com.everaldo.tikcontrol
import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.*

class MainActivity : Activity() {
    private fun dp(n: Int) = (n * resources.displayMetrics.density + 0.5f).toInt()
    private fun panel(color: Int) = GradientDrawable().apply { setColor(color); cornerRadius = dp(18).toFloat() }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AutoDim(this).restore()
        showHome()
    }
    private fun withConsent(after: () -> Unit) {
        val prefs = ControlPrefs.prefs(this)
        if (ControlPrefs.consent(this)) { after(); return }
        android.app.AlertDialog.Builder(this).setTitle(ControlPrefs.tr("Uso da acessibilidade","Uso de accesibilidad","Accessibility use"))
            .setMessage(ControlPrefs.tr(
                "O Scroll Auto usa a acessibilidade para identificar o aplicativo em primeiro plano e executar gestos de deslizar quando você aciona próximo/anterior. O diagnóstico é local; esses dados não são enviados. Use apenas com o veículo estacionado. Você pode parar o controle ou desativar a acessibilidade a qualquer momento.",
                "Scroll Auto usa accesibilidad para identificar la app en primer plano y deslizar al pulsar siguiente/anterior. El diagnóstico es local y no se envía. Use solo con el vehículo estacionado. Puede detener el control o desactivar accesibilidad.",
                "Scroll Auto uses accessibility to identify the foreground app and swipe when you press next/previous. Diagnostics are local and not transmitted. Use only while parked. You can stop control or disable accessibility at any time."))
            .setPositiveButton(ControlPrefs.tr("Concordo","Acepto","I agree")) { _, _ -> prefs.edit().putBoolean("consent_034",true).apply(); after() }
            .setNegativeButton(android.R.string.cancel,null).show()
    }
    private fun withAudioConsent(after: () -> Unit) {
        if (!ControlPrefs.referenceAudio(this) || ControlPrefs.audioConsent(this)) { after(); return }
        android.app.AlertDialog.Builder(this)
            .setTitle(ControlPrefs.tr("Compatibilidade com o volante","Compatibilidad con el volante","Steering wheel compatibility"))
            .setMessage(ControlPrefs.tr(
                "Para receber os comandos do volante, o modo de compatibilidade reproduz um áudio em loop com volume zero e solicita foco de áudio. Isso pode alterar a sessão de mídia ativa. O controle é iniciado por você, somente com o veículo estacionado, e pode ser encerrado em Configurações. O modo sem áudio pode não funcionar no seu veículo.",
                "Para recibir los comandos del volante, el modo de compatibilidad reproduce audio en bucle a volumen cero y solicita foco de audio. Puede cambiar la sesión multimedia activa. Inicie el control solo con el vehículo estacionado y deténgalo en Configuración. El modo sin audio puede no funcionar.",
                "To receive steering wheel commands, compatibility mode loops audio at zero volume and requests audio focus. This may change the active media session. Start control only while parked and stop it in Settings. The no-audio mode may not work on your vehicle."))
            .setPositiveButton(ControlPrefs.tr("Ativar modo compatível","Activar modo compatible","Enable compatibility mode")) { _, _ ->
                ControlPrefs.prefs(this).edit().putBoolean("silent_audio_consent_035",true).apply()
                after()
            }
            .setNegativeButton(android.R.string.cancel) { _, _ -> ControlPrefs.parked = false }
            .setOnCancelListener { ControlPrefs.parked = false }
            .show()
    }
    private fun stopControl() {
        ControlPrefs.parked = false
        if (MediaButtonDiagnosticService.running) {
            startService(Intent(this, MediaButtonDiagnosticService::class.java).setAction("com.everaldo.tikcontrol.STOP_TEST"))
        }
    }
    private var settingsOpen = false
    private fun base() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16),dp(16),dp(16),dp(24)); setBackgroundColor(Color.rgb(15,23,28)) }
    private fun display(layout: LinearLayout) {
        if (android.os.Build.VERSION.SDK_INT >= 30) window.setDecorFitsSystemWindows(false)
        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.rgb(15,23,28))
            addView(layout)
            setOnApplyWindowInsetsListener { view, insets ->
                if (android.os.Build.VERSION.SDK_INT >= 30) {
                    val safe = insets.getInsets(android.view.WindowInsets.Type.systemBars() or android.view.WindowInsets.Type.displayCutout())
                    view.setPadding(safe.left, safe.top, safe.right, safe.bottom)
                }
                insets
            }
        }
        setContentView(scroll)
        scroll.requestApplyInsets()
    }
    private fun showSettings() {
        settingsOpen = true
        val layout = base()
        layout.addView(Button(this).apply { text = ControlPrefs.tr("‹ Voltar","‹ Volver","‹ Back"); setOnClickListener { showHome() } })
        layout.addView(TextView(this).apply { text = ControlPrefs.tr("Configurações","Configuración","Settings"); textSize = 24f; setTextColor(Color.WHITE) })
        val prefs = ControlPrefs.prefs(this)
        fun tr(pt: String, es: String, en: String) = ControlPrefs.tr(pt,es,en)
        layout.addView(Switch(this).apply {
            text = tr("Confirmo: veículo estacionado", "Confirmo: vehículo estacionado", "Confirm: vehicle parked")
            setTextColor(Color.WHITE); isChecked = ControlPrefs.parked
            setOnCheckedChangeListener { _, checked -> ControlPrefs.parked = checked }
        })
        layout.addView(Switch(this).apply {
            text = tr("Reconexão da sessão", "Reconexión de sesión", "Session reconnection")
            setTextColor(Color.WHITE); isChecked = prefs.getBoolean("reconnect",true)
            setOnCheckedChangeListener { _, checked -> prefs.edit().putBoolean("reconnect",checked).apply() }
        })
        layout.addView(Switch(this).apply {
            text = tr("Compatibilidade com o volante (áudio silencioso)", "Compatibilidad con el volante (audio silencioso)", "Steering wheel compatibility (silent audio)")
            setTextColor(Color.WHITE); isChecked = ControlPrefs.referenceAudio(this@MainActivity)
            setOnCheckedChangeListener { _, checked ->
                stopControl()
                prefs.edit().putBoolean("reference_audio_034",checked).putBoolean("silent_audio_consent_035",false).apply()
                Toast.makeText(this@MainActivity, tr("Abra novamente um aplicativo para testar o novo modo.", "Abra otra vez una app para probar el modo.", "Open an app again to test the new mode."), Toast.LENGTH_LONG).show()
                showSettings()
            }
        })
        layout.addView(Switch(this).apply {
            text = tr("Detectar aplicativo aberto manualmente (teste)", "Detectar app abierta manualmente (prueba)", "Detect manually opened app (test)")
            setTextColor(Color.WHITE); isChecked = prefs.getBoolean("auto_target_034",false)
            setOnCheckedChangeListener { _, checked -> prefs.edit().putBoolean("auto_target_034",checked).apply() }
        })
        layout.addView(Button(this).apply {
            text = tr("Ativar acessibilidade","Activar accesibilidad","Enable accessibility")
            setOnClickListener { withConsent { startActivity(Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)) } }
        })
        layout.addView(Switch(this).apply {
            text = tr("Inverter gestos", "Invertir gestos", "Reverse gestures")
            setTextColor(Color.WHITE); isChecked = prefs.getBoolean("reverse",false)
            setOnCheckedChangeListener { _, checked -> prefs.edit().putBoolean("reverse",checked).apply() }
        })
        fun slider(label: String, key: String, min: Int, max: Int, initial: Int) {
            val value = TextView(this).apply { setTextColor(Color.WHITE) }
            layout.addView(value)
            layout.addView(SeekBar(this).apply {
                this.max = max-min; progress = prefs.getInt(key,initial)-min
                value.text = "$label: ${progress+min}"
                setOnSeekBarChangeListener(object: SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(bar: SeekBar?, p: Int, user: Boolean) { value.text = "$label: ${p+min}"; if(user) prefs.edit().putInt(key,p+min).apply() }
                    override fun onStartTrackingTouch(bar: SeekBar?) = Unit
                    override fun onStopTrackingTouch(bar: SeekBar?) = Unit
                })
            })
        }
        slider(tr("Distância (%)","Distancia (%)","Distance (%)"),"distance",20,70,45)
        slider(tr("Duração (ms)","Duración (ms)","Duration (ms)"),"duration",150,800,350)
        layout.addView(Button(this).apply {
            text = tr("Autodiagnóstico","Autodiagnóstico","Diagnostics")
            setOnClickListener {
                android.app.AlertDialog.Builder(this@MainActivity).setTitle(text)
                    .setMessage("Modo: ${if (ControlPrefs.referenceAudio(this@MainActivity)) "Referência 0.29" else "Sem áudio"}\nConsentimento: ${ControlPrefs.consent(this@MainActivity)}\nAcessibilidade: ${TikAccessibilityService.instance != null}\nEstacionado: ${ControlPrefs.parked}\nSessão: ${MediaButtonDiagnosticService.running}\n${MediaButtonDiagnosticService.sessionState}\n${MediaButtonDiagnosticService.lastFocus}\nEventos: ${MediaButtonDiagnosticService.eventCount}\n${MediaButtonDiagnosticService.summary()}\nÚltimo evento: ${MediaButtonDiagnosticService.lastEvent}\nNavegação: ${MediaButtonDiagnosticService.navigationReceived} / Bloqueados: ${MediaButtonDiagnosticService.navigationBlocked} / Encaminhados: ${MediaButtonDiagnosticService.navigationPassed}\n${MediaButtonDiagnosticService.lastNavigation}\nAlvo ao clicar: ${MediaButtonDiagnosticService.lastTarget}\nGestos solicitados: ${TikAccessibilityService.requestedGestures} / Concluídos: ${TikAccessibilityService.completedGestures} / Recusados: ${TikAccessibilityService.refusedGestures} / Cancelados: ${TikAccessibilityService.cancelledGestures}\n${TikAccessibilityService.gestureStatus}\nConexões: ${MediaButtonDiagnosticService.connections}")
                    .setPositiveButton("OK",null).show()
            }
        })
        layout.addView(Button(this).apply {
            text = tr("Adicionar / remover aplicativos","Añadir / quitar aplicaciones","Add / remove apps")
            setOnClickListener {
                val apps = packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0)
                    .map { it.activityInfo.packageName }.distinct().filter { it != packageName }.sortedBy { ControlPrefs.label(this@MainActivity,it) }
                val chosen = ControlPrefs.custom(this@MainActivity).toMutableSet()
                android.app.AlertDialog.Builder(this@MainActivity).setTitle(text)
                    .setMultiChoiceItems(apps.map { ControlPrefs.label(this@MainActivity,it) }.toTypedArray(),apps.map { it in chosen }.toBooleanArray()) { _, i, checked -> if(checked) chosen.add(apps[i]) else chosen.remove(apps[i]) }
                    .setPositiveButton("OK") { _, _ -> prefs.edit().putStringSet("custom",chosen).apply(); showSettings() }.setNegativeButton(android.R.string.cancel,null).show()
            }
        })
        layout.addView(Button(this).apply {
            text = tr("Escurecimento extra", "Atenuación extra", "Extra dim")
            setOnClickListener {
                android.app.AlertDialog.Builder(this@MainActivity).setTitle(text)
                    .setMessage(tr("Com o veículo estacionado, ative Escurecimento extra e ajuste a intensidade. Se a opção não aparecer, procure em Acessibilidade ou nos ajustes rápidos. A tela permanece ligada. Desative o recurso nos ajustes do Android quando terminar.", "Con el vehículo estacionado, active Atenuación extra y ajuste la intensidad. Si no aparece, busque en Accesibilidad o ajustes rápidos. Desactívela al terminar.", "While parked, enable Extra dim and adjust its intensity. If unavailable, look in Accessibility or Quick Settings. Turn it off when finished."))
                    .setPositiveButton("OK") { _, _ ->
                        val direct = Intent("android.settings.REDUCE_BRIGHT_COLORS_SETTINGS")
                        try { startActivity(direct) } catch (_: android.content.ActivityNotFoundException) {
                            startActivity(Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        } catch (_: SecurityException) {
                            startActivity(Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        }
                    }.setNegativeButton(android.R.string.cancel,null).show()
            }
        })
        layout.addView(Switch(this).apply {
            text = tr("Brilho automático com recuperação por movimento","Brillo automático con recuperación por movimiento","Automatic brightness with motion recovery")
            setTextColor(Color.WHITE); isChecked = prefs.getBoolean("auto_dim",false)
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean("auto_dim",checked).apply()
                if (checked && !android.provider.Settings.System.canWrite(this@MainActivity)) {
                    startActivity(Intent(android.provider.Settings.ACTION_MANAGE_WRITE_SETTINGS,android.net.Uri.parse("package:"+packageName)))
                }
                if (!checked) AutoDim(this@MainActivity).restore()
            }
        })
        slider(tr("Sensibilidade de movimento","Sensibilidad de movimiento","Motion sensitivity"),"motion_sensitivity",1,10,5)
        layout.addView(Button(this).apply { text = ControlPrefs.tr("Parar controle","Detener control","Stop control"); setOnClickListener { stopControl(); showHome() } })
        layout.addView(TextView(this).apply { text = ControlPrefs.tr("Use somente com o veículo estacionado.","Use solo con el vehículo estacionado.","Use only while parked."); setTextColor(Color.LTGRAY); gravity = Gravity.CENTER; setPadding(0,dp(12),0,0) })
        display(layout)
    }
    override fun onBackPressed() { if (settingsOpen) showHome() else super.onBackPressed() }
    private fun showHome() {
        settingsOpen = false
        val layout = base()
        fun tr(pt: String, es: String, en: String) = ControlPrefs.tr(pt,es,en)
        val brand = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            setPadding(0,dp(8),0,dp(12))
        }
        brand.addView(ImageView(this).apply {
            setImageResource(R.drawable.scroll_auto_icon)
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = "Scroll Auto"
        }, LinearLayout.LayoutParams(dp(52),dp(52)).apply { marginEnd = dp(12) })
        brand.addView(TextView(this).apply {
            text = if (BuildConfig.DEMO) "Scroll Auto Demo" else "Scroll Auto"
            textSize = 26f
            setTextColor(Color.rgb(113,235,65))
            setTypeface(null, android.graphics.Typeface.BOLD)
            gravity = Gravity.CENTER
        })
        layout.addView(brand)
        if (BuildConfig.DEMO) layout.addView(TextView(this).apply { text = tr("Demonstração: 5 minutos por conexão","Demo: 5 minutos por conexión","Demo: 5 minutes per connection"); setTextColor(Color.LTGRAY); gravity = Gravity.CENTER })
        val header = LinearLayout(this).apply { gravity = Gravity.END; setPadding(0,dp(4),0,dp(12)) }
        header.addView(ImageButton(this).apply {
            setImageResource(android.R.drawable.ic_menu_preferences)
            scaleType = ImageView.ScaleType.FIT_CENTER
            setPadding(dp(10),dp(10),dp(10),dp(10))
            setColorFilter(Color.WHITE)
            setBackgroundColor(Color.TRANSPARENT)
            contentDescription = tr("Configurações","Configuración","Settings")
            setOnClickListener { showSettings() }
        }, LinearLayout.LayoutParams(dp(64),dp(64)))
        layout.addView(header)
        var row: LinearLayout? = null
        var count = 0
        fun shortcut(label: String, vararg packages: String) {
            if (packages.none { packageManager.getLaunchIntentForPackage(it) != null }) return
            if (count % 2 == 0) {
                row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
                layout.addView(row)
            }
            count++
            val installed = packages.firstOrNull { packageManager.getLaunchIntentForPackage(it) != null }
            val tile = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                background = panel(Color.rgb(32,43,49)); setPadding(dp(8),dp(16),dp(8),dp(16))
                isClickable = true; isFocusable = true; contentDescription = label
            }
            val icon = ImageView(this).apply {
                val drawable = installed?.let { runCatching { packageManager.getApplicationIcon(it) }.getOrNull() }
                if (drawable != null) setImageDrawable(drawable) else setImageResource(android.R.drawable.ic_menu_gallery)
                if (installed == null) alpha = 0.45f
                scaleType = ImageView.ScaleType.FIT_CENTER
            }
            tile.addView(icon, LinearLayout.LayoutParams(dp(64),dp(64)))
            tile.addView(TextView(this).apply { text = label; textSize = 14f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; setPadding(0,dp(8),0,0) })
            if (installed == null) tile.addView(TextView(this).apply { text = "Não instalado"; textSize = 11f; setTextColor(Color.LTGRAY); gravity = Gravity.CENTER })
            tile.setOnClickListener {
                
                val launch = packages.firstNotNullOfOrNull { packageManager.getLaunchIntentForPackage(it) }
                if (launch == null) {
                    Toast.makeText(this, "Aplicativo não instalado", Toast.LENGTH_LONG).show()
                } else if (TikAccessibilityService.instance == null) {
                    Toast.makeText(this, "Ative o serviço Scroll Auto na acessibilidade e volte", Toast.LENGTH_LONG).show()
                    withConsent { startActivity(Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                } else {
                    fun openSelected() {
                        withConsent {
                            withAudioConsent {
                                val control = Intent(this, MediaButtonDiagnosticService::class.java).setAction("com.everaldo.tikcontrol.START_CONTROL").putExtra("selected_package", launch.component?.packageName)
                                if (ControlPrefs.referenceAudio(this)) startForegroundService(control) else startService(control)
                                startActivity(launch)
                            }
                        }
                    }
                    if (ControlPrefs.parked) openSelected() else android.app.AlertDialog.Builder(this)
                        .setMessage(tr("Confirma que o veículo está estacionado?","¿Confirma que el vehículo está estacionado?","Confirm the vehicle is parked?"))
                        .setPositiveButton(android.R.string.ok) { _, _ -> ControlPrefs.parked = true; openSelected() }
                        .setNegativeButton(android.R.string.cancel,null).show()
                }
            }
            row!!.addView(tile, LinearLayout.LayoutParams(0,dp(140),1f).apply { setMargins(dp(5),dp(5),dp(5),dp(5)) })
        }
        shortcut("TikTok", "com.zhiliaoapp.musically", "com.ss.android.ugc.trill")
        shortcut("Instagram Reels", "com.instagram.android")
        shortcut("YouTube Shorts", "com.google.android.youtube")
        shortcut("Facebook Reels", "com.facebook.katana", "com.facebook.lite")
        shortcut("Kwai", "com.kwai.video", "com.kuaishou.nebula")
        ControlPrefs.custom(this).filter { it !in setOf("com.zhiliaoapp.musically","com.ss.android.ugc.trill","com.instagram.android","com.google.android.youtube","com.facebook.katana","com.facebook.lite","com.kwai.video","com.kuaishou.nebula") }.forEach { shortcut(ControlPrefs.label(this,it),it) }
        if (count % 2 != 0) row!!.addView(Space(this), LinearLayout.LayoutParams(0,dp(140),1f))
        display(layout)
    }
}
