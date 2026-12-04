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
        layout.addView(TextView(this).apply { textSize = 15f; text = "Escolha o aplicativo"; setTextColor(Color.WHITE); gravity = Gravity.CENTER; setPadding(0,dp(12),0,dp(16)) })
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
                val launch = packages.firstNotNullOfOrNull { packageManager.getLaunchIntentForPackage(it) }
                if (launch == null) {
                    Toast.makeText(this, "Aplicativo não instalado", Toast.LENGTH_LONG).show()
                } else if (TikAccessibilityService.instance == null) {
                    Toast.makeText(this, "Ative o serviço Scroll Auto na acessibilidade e volte", Toast.LENGTH_LONG).show()
                    startActivity(Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS))
                } else {
                    startForegroundService(Intent(this, MediaButtonDiagnosticService::class.java).setAction("com.everaldo.tikcontrol.START_CONTROL").putExtra("selected_package", launch.component?.packageName))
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
        row!!.addView(Space(this), LinearLayout.LayoutParams(0,dp(140),1f))
        layout.addView(Button(this).apply { text = "Parar controle"; setOnClickListener { stopService(Intent(this@MainActivity, MediaButtonDiagnosticService::class.java)) } })
        layout.addView(TextView(this).apply { text = "Use somente com o veículo estacionado."; setTextColor(Color.LTGRAY); gravity = Gravity.CENTER; setPadding(0,dp(12),0,0) })
        setContentView(ScrollView(this).apply { setBackgroundColor(Color.rgb(15,23,28)); addView(layout) })
    }
}
