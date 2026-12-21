package com.everaldo.tikcontrol

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.view.KeyEvent
import android.media.AudioManager
import android.view.accessibility.AccessibilityEvent

class TikAccessibilityService : AccessibilityService() {
    companion object { @Volatile var instance: TikAccessibilityService? = null; private set; @Volatile var directEvents = 0; @Volatile var lastDirectEvent = "Nenhum evento direto"; @Volatile var gestureStatus = "Aguardando comando"; @Volatile var completedGestures = 0; @Volatile var cancelledGestures = 0 }
    private val demoGate by lazy { DemoGate(this) }
    private val consumed = mutableSetOf<Pair<Int,Int>>()
    private var foregroundPackage: String? = null
    private val prefs get() = ControlPrefs.prefs(this)
    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        ControlPrefs.parked = false
        if (BuildConfig.DEMO) demoGate.observe()
    }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            foregroundPackage = event.packageName?.toString()
        }
    }
    override fun onInterrupt() { ControlPrefs.parked = false }
    override fun onDestroy() {
        ControlPrefs.parked = false
        if (BuildConfig.DEMO) demoGate.close()
        consumed.clear()
        instance = null
        super.onDestroy()
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        // Ignore all unrelated keys, including volume, calls, text and play/pause.
        val next = when (event.keyCode) {
            KeyEvent.KEYCODE_MEDIA_NEXT -> true
            KeyEvent.KEYCODE_MEDIA_PREVIOUS -> false
            else -> return false
        }
        val key = event.deviceId to event.keyCode
        if (event.action == KeyEvent.ACTION_UP) return consumed.remove(key)
        if (event.action != KeyEvent.ACTION_DOWN) return false
        if (event.repeatCount != 0) return key in consumed
        if (!prefs.getBoolean("direct_consent",false) || !prefs.getBoolean("direct_enabled",false)) return false
        directEvents++
        val pkg = rootInActiveWindow?.packageName?.toString()
        lastDirectEvent = "${KeyEvent.keyCodeToString(event.keyCode)} | device=${event.deviceId} | source=${event.source} | app=${pkg ?: "unknown"}"
        val reason = when {
            !ControlPrefs.parked -> "Confirmação de estacionamento necessária"
            getSystemService(AudioManager::class.java).mode != AudioManager.MODE_NORMAL -> "Áudio de comunicação ativo"
            !getSystemService(android.os.PowerManager::class.java).isInteractive -> "Tela desligada"
            !ControlPrefs.allowed(this,pkg) -> "Aplicativo não compatível em primeiro plano"
            !prefs.getBoolean("direct_execute",false) -> "Somente diagnóstico: tecla encaminhada normalmente"
            !demoGate.begin() -> "Demo encerrada"
            else -> null
        }
        if (reason != null) { gestureStatus = reason; return false }
        consumed.add(key)
        swipe(next)
        return true
    }

    fun activeSocialName(): String? = when (rootInActiveWindow?.packageName?.toString()) {
        "com.zhiliaoapp.musically", "com.ss.android.ugc.trill" -> "TikTok"
        "com.instagram.android" -> "Instagram"
        "com.google.android.youtube" -> "YouTube"
        "com.facebook.katana", "com.facebook.lite" -> "Facebook"
        "com.kwai.video", "com.kuaishou.nebula" -> "Kwai"
        else -> rootInActiveWindow?.packageName?.toString()?.takeIf { ControlPrefs.allowed(this,it) }?.let { ControlPrefs.label(this,it) }
    }

    fun swipe(next: Boolean) {
        if (!prefs.getBoolean("direct_consent",false) || !prefs.getBoolean("direct_enabled",false) || !prefs.getBoolean("direct_execute",false) || !ControlPrefs.parked) { gestureStatus = "Parked confirmation required"; return }
        val prefs = ControlPrefs.prefs(this)
        val forward = next xor prefs.getBoolean("reverse",false)
        val distance = prefs.getInt("distance",45).coerceIn(20,70)/200f
        // Gestos apenas nos aplicativos sociais selecionados.
        val foreground = rootInActiveWindow?.packageName?.toString()
        if (!ControlPrefs.allowed(this,foreground)) { gestureStatus = "Rede social compatível não está em primeiro plano: $foreground"; return }
        val dm = resources.displayMetrics
        val x = dm.widthPixels / 2f
        val start = dm.heightPixels * (if (forward) 0.5f+distance else 0.5f-distance)
        val end = dm.heightPixels * (if (forward) 0.5f-distance else 0.5f+distance)
        val path = Path().apply { moveTo(x, start); lineTo(x, end) }
        val accepted = dispatchGesture(GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(path, 0, prefs.getInt("duration",350).coerceIn(150,800).toLong())).build(), object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) { completedGestures++; gestureStatus = (if (next) "Avanço executado" else "Retorno executado") + " | Total: $completedGestures" }
            override fun onCancelled(gestureDescription: GestureDescription?) { cancelledGestures++; gestureStatus = "Gesto cancelado | Total cancelados: $cancelledGestures" }
        }, null)
        if (!accepted) gestureStatus = "Gesto recusado"
    }
}
