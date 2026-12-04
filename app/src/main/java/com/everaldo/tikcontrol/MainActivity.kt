package com.everaldo.tikcontrol

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 40, 32, 32)
        }
        val info = TextView(this).apply {
            text = "TikControl Auto 0.5 — diagnóstico\n\nCom a Toro ESTACIONADA, inicie o diagnóstico e pressione os botões do volante. Depois atualize o resultado. Se o Spotify avançar e o contador continuar em zero, o comando não chegou à sessão deste aplicativo. Isso não prova bloqueio definitivo do Android Auto.\n\nA versão 0.5 tenta aparecer como aplicativo de mídia no Android Auto. Se aparecer, selecione TikControl na central, abra Diagnóstico dos botões e pressione Play. Se não aparecer, verifique as fontes desconhecidas nas configurações de desenvolvedor do Android Auto e reconecte. Não reproduz áudio nem controla o TikTok. O Spotify poderá deixar de receber os comandos durante o teste."
            textSize = 17f
        }
        val result = TextView(this).apply { textSize = 18f }
        fun refresh() {
            val access = TikAccessibilityService.instance != null
            val foreground = TikAccessibilityService.instance?.rootInActiveWindow?.packageName?.toString()
            result.text = "Sessão de diagnóstico: ${if (MediaButtonDiagnosticService.running) "ativa" else "parada"}\nEventos recebidos: ${MediaButtonDiagnosticService.eventCount}\nÚltimo evento: ${MediaButtonDiagnosticService.lastEvent}\nAcessibilidade: ${if (access) "habilitada" else "não conectada"}\nJanela ativa observada: ${foreground ?: "indisponível"}\n\nA janela ativa não revela necessariamente qual aplicativo está reproduzindo áudio."
        }
        val start = Button(this).apply {
            text = "Iniciar diagnóstico"
            setOnClickListener { startService(Intent(this@MainActivity, MediaButtonDiagnosticService::class.java)); refresh() }
        }
        val update = Button(this).apply { text = "Atualizar resultado"; setOnClickListener { refresh() } }
        val stop = Button(this).apply {
            text = "Parar diagnóstico"
            setOnClickListener { stopService(Intent(this@MainActivity, MediaButtonDiagnosticService::class.java)); refresh() }
        }
        val settings = Button(this).apply {
            text = "Configurar acessibilidade (opcional)"
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        }
        layout.addView(info); layout.addView(start); layout.addView(update)
        layout.addView(stop); layout.addView(result); layout.addView(settings)
        setContentView(ScrollView(this).apply { addView(layout) })
        refresh()
    }
}
