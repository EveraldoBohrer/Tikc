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
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20),dp(28),dp(20),dp(24)); setBackgroundColor(Color.rgb(15,23,28)) }
        layout.addView(ImageView(this).apply { setImageResource(R.drawable.scroll_auto_icon); scaleType = ImageView.ScaleType.FIT_CENTER }, LinearLayout.LayoutParams(dp(88),dp(88)).apply { gravity = Gravity.CENTER })
        layout.addView(TextView(this).apply { textSize = 30f; text = "Scroll Auto"; setTextColor(Color.rgb(113,235,65)); gravity = Gravity.CENTER })
        layout.addView(TextView(this).apply { textSize = 15f; text = ControlPrefs.tr("Escolha o aplicativo","Elija la aplicación","Choose an app"); setTextColor(Color.WHITE); gravity = Gravity.CENTER; setPadding(0,dp(12),0,dp(16)) })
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
                    .setMessage("Accessibility: ${TikAccessibilityService.instance != null}\nSession: ${MediaButtonDiagnosticService.running}\nParked confirmation: ${ControlPrefs.parked}\nEvents: ${MediaButtonDiagnosticService.eventCount}\n${MediaButtonDiagnosticService.lastEvent}\n${TikAccessibilityService.gestureStatus}\n${MediaButtonDiagnosticService.connections}")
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
                    .setPositiveButton("OK") { _, _ -> prefs.edit().putStringSet("custom",chosen).apply(); recreate() }.setNegativeButton(android.R.string.cancel,null).show()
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
        AutoDim(this).restore()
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
        var row: LinearLayout? = null
        var count = 0
        fun shortcut(label: String, vararg packages: String) {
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
                if (!ControlPrefs.parked) { Toast.makeText(this, tr("Confirme que está estacionado","Confirme que está estacionado","Confirm parked first"),Toast.LENGTH_LONG).show(); return@setOnClickListener }
                val launch = packages.firstNotNullOfOrNull { packageManager.getLaunchIntentForPackage(it) }
                if (launch == null) {
                    Toast.makeText(this, "Aplicativo não instalado", Toast.LENGTH_LONG).show()
                } else if (TikAccessibilityService.instance == null) {
                    Toast.makeText(this, "Ative o serviço Scroll Auto na acessibilidade e volte", Toast.LENGTH_LONG).show()
                    startActivity(Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS))
                } else {
                    startService(Intent(this, MediaButtonDiagnosticService::class.java).setAction("com.everaldo.tikcontrol.START_CONTROL").putExtra("selected_package", launch.component?.packageName))
                    startActivity(launch)
                }
            }
            row!!.addView(tile, LinearLayout.LayoutParams(0,dp(140),1f).apply { setMargins(dp(5),dp(5),dp(5),dp(5)) })
        }
        shortcut("TikTok", "com.zhiliaoapp.musically", "com.ss.android.ugc.trill")
        shortcut("Instagram Reels", "com.instagram.android")
        shortcut("YouTube Shorts", "com.google.android.youtube")
        shortcut("Facebook Reels", "com.facebook.katana", "com.facebook.lite")
        shortcut("Kwai", "com.kwai.video", "com.kuaishou.nebula")
        ControlPrefs.custom(this).forEach { shortcut(ControlPrefs.label(this,it),it) }
        if (count % 2 != 0) row!!.addView(Space(this), LinearLayout.LayoutParams(0,dp(140),1f))
        layout.addView(Button(this).apply { text = ControlPrefs.tr("Parar controle","Detener control","Stop control"); setOnClickListener { ControlPrefs.parked = false; stopService(Intent(this@MainActivity, MediaButtonDiagnosticService::class.java)); recreate() } })
        layout.addView(TextView(this).apply { text = ControlPrefs.tr("Use somente com o veículo estacionado.","Use solo con el vehículo estacionado.","Use only while parked."); setTextColor(Color.LTGRAY); gravity = Gravity.CENTER; setPadding(0,dp(12),0,0) })
        setContentView(ScrollView(this).apply { setBackgroundColor(Color.rgb(15,23,28)); addView(layout) })
    }
}
