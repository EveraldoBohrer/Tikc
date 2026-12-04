package com.everaldo.tikcontrol

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(40, 60, 40, 40) }
        val info = TextView(this).apply { text = "TikControl Auto 0.1 — diagnóstico\n\n1. Ative o serviço de acessibilidade.\n2. Abra o TikTok no celular.\n3. Volte aqui para testar gestos.\n\nNão use enquanto dirige. O controle pelo volante ainda não foi validado."; textSize = 18f }
        val settings = Button(this).apply { text = "Abrir acessibilidade"; setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) } }
        val next = Button(this).apply { text = "Testar próximo vídeo"; setOnClickListener { TikAccessibilityService.instance?.swipe(true) } }
        val previous = Button(this).apply { text = "Testar vídeo anterior"; setOnClickListener { TikAccessibilityService.instance?.swipe(false) } }
        layout.addView(info); layout.addView(settings); layout.addView(next); layout.addView(previous)
        setContentView(layout)
    }
}
