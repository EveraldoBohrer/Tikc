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
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(32, 40, 32, 32) }
        val info = TextView(this).apply {
            text = "TikControl Auto 0.2 — diagnóstico dos botões do volante\n\nCom o carro ESTACIONADO, ligue o diagnóstico, pressione próximo/anterior no volante e toque em Atualizar resultado. O Android pode enviar os comandos a outro aplicativo.\n\nNão use durante a condução."
            textSize = 18f
        }
        val result = TextView(this).apply { textSize = 18f; text = MediaButtonDiagnosticService.lastEvent }
        val start = Button(this).apply {
            text = "Iniciar diagnóstico"
            setOnClickListener { startService(Intent(this@MainActivity, MediaButtonDiagnosticService::class.java)); result.text = MediaButtonDiagnosticService.lastEvent }
        }
        val refresh = Button(this).apply {
            text = "Atualizar resultado"
            setOnClickListener { result.text = MediaButtonDiagnosticService.lastEvent }
        }
        val stop = Button(this).apply {
            text = "Parar diagnóstico"
            setOnClickListener { stopService(Intent(this@MainActivity, MediaButtonDiagnosticService::class.java)); result.text = "Diagnóstico parado" }
        }
        val settings = Button(this).apply {
            text = "Configurar acessibilidade (teste futuro)"
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        }
        layout.addView(info); layout.addView(start); layout.addView(refresh); layout.addView(stop); layout.addView(result); layout.addView(settings)
        setContentView(layout)
    }
}
