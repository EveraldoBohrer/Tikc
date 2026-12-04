package com.everaldo.tikcontrol
import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.*

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(32,72,32,32) }
        layout.addView(TextView(this).apply { textSize = 22f; text = "TikControl Auto 0.9" })
        layout.addView(TextView(this).apply { text = "Próximo: deslizar para cima. Anterior: deslizar para baixo. Use somente com o veículo estacionado." })
        fun shortcut(label: String, vararg packages: String) {
            layout.addView(Button(this).apply {
                text = label
                setOnClickListener {
                    val launch = packages.firstNotNullOfOrNull { packageManager.getLaunchIntentForPackage(it) }
                    if (launch == null) {
                        Toast.makeText(this@MainActivity, "Aplicativo não instalado", Toast.LENGTH_LONG).show()
                    } else if (TikAccessibilityService.instance == null) {
                        Toast.makeText(this@MainActivity, "Ative o serviço TikControl na acessibilidade e volte", Toast.LENGTH_LONG).show()
                        startActivity(Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    } else {
                        startForegroundService(Intent(this@MainActivity, MediaButtonDiagnosticService::class.java).setAction("com.everaldo.tikcontrol.START_CONTROL"))
                        startActivity(launch)
                    }
                }
            })
        }
        shortcut("TikTok", "com.zhiliaoapp.musically", "com.ss.android.ugc.trill")
        shortcut("Instagram Reels", "com.instagram.android")
        shortcut("YouTube Shorts", "com.google.android.youtube")
        shortcut("Facebook Reels", "com.facebook.katana", "com.facebook.lite")
        shortcut("Kwai", "com.kwai.video", "com.kuaishou.nebula")
        layout.addView(Button(this).apply { text = "Parar controle"; setOnClickListener { stopService(Intent(this@MainActivity, MediaButtonDiagnosticService::class.java)) } })
        setContentView(ScrollView(this).apply { addView(layout) })
    }
}
