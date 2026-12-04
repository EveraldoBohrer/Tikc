package com.everaldo.tikcontrol
import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.*
import android.os.Handler
import android.os.Looper

class MainActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var result: TextView
    private val refresh = object : Runnable {
        override fun run() {
            result.text = "Serviço: " + MediaButtonDiagnosticService.running +
                "\nEventos: " + MediaButtonDiagnosticService.eventCount +
                "\nÚltimo: " + MediaButtonDiagnosticService.lastEvent +
                "\n\n" + MediaButtonDiagnosticService.summary() +
                "\n\nClientes conectados:\n" + MediaButtonDiagnosticService.connections
            handler.postDelayed(this, 500)
        }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(32,40,32,32) }
        layout.addView(TextView(this).apply { textSize = 18f; text = "TikControl Auto 0.7\n\nCom o carro estacionado, selecione TikControl Auto na central e reproduza uma faixa de teste. Pressione próximo/anterior no volante. O áudio contém bipes suaves. Não controla o TikTok." })
        layout.addView(Button(this).apply { text = "Iniciar teste de áudio"; setOnClickListener { startForegroundService(Intent(this@MainActivity, MediaButtonDiagnosticService::class.java).setAction("com.everaldo.tikcontrol.START_TEST")) } })
        layout.addView(Button(this).apply { text = "Parar teste"; setOnClickListener { stopService(Intent(this@MainActivity, MediaButtonDiagnosticService::class.java)) } })
        result = TextView(this).apply { textSize = 16f }
        layout.addView(result)
        setContentView(ScrollView(this).apply { addView(layout) })
    }
    override fun onStart() { super.onStart(); handler.post(refresh) }
    override fun onStop() { handler.removeCallbacks(refresh); super.onStop() }
}
