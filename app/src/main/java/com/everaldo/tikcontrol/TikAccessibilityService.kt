package com.everaldo.tikcontrol

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.view.accessibility.AccessibilityEvent

class TikAccessibilityService : AccessibilityService() {
    companion object { @Volatile var instance: TikAccessibilityService? = null; private set; @Volatile var gestureStatus = "Aguardando comando"; @Volatile var requestedGestures = 0; @Volatile var refusedGestures = 0; @Volatile var completedGestures = 0; @Volatile var cancelledGestures = 0 }
    override fun onServiceConnected() { super.onServiceConnected(); instance = this }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit
    override fun onDestroy() { AutoDim(this).restore(); instance = null; super.onDestroy() }

    fun activeSocialName(): String? = when (rootInActiveWindow?.packageName?.toString()) {
        "com.zhiliaoapp.musically", "com.ss.android.ugc.trill" -> "TikTok"
        "com.instagram.android" -> "Instagram"
        "com.google.android.youtube" -> "YouTube"
        "com.facebook.katana", "com.facebook.lite" -> "Facebook"
        "com.kwai.video", "com.kuaishou.nebula" -> "Kwai"
        else -> rootInActiveWindow?.packageName?.toString()?.takeIf { ControlPrefs.allowed(this,it) }?.let { ControlPrefs.label(this,it) }
    }

    fun swipe(next: Boolean) {
        requestedGestures++
        if (!ControlPrefs.consent(this) || !ControlPrefs.parked) { refusedGestures++; gestureStatus = "Consentimento e estacionamento necessários"; return }
        val prefs = ControlPrefs.prefs(this)
        val forward = next xor prefs.getBoolean("reverse",false)
        val distance = prefs.getInt("distance",45).coerceIn(20,70)/200f
        // Gestos apenas nos aplicativos sociais selecionados.
        val foreground = rootInActiveWindow?.packageName?.toString()
        if (!ControlPrefs.allowed(this,foreground)) { refusedGestures++; gestureStatus = "Rede social compatível não está em primeiro plano: $foreground"; return }
        val dm = resources.displayMetrics
        val x = dm.widthPixels / 2f
        val start = dm.heightPixels * (if (forward) 0.5f+distance else 0.5f-distance)
        val end = dm.heightPixels * (if (forward) 0.5f-distance else 0.5f+distance)
        val path = Path().apply { moveTo(x, start); lineTo(x, end) }
        val accepted = dispatchGesture(GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(path, 0, prefs.getInt("duration",350).coerceIn(150,800).toLong())).build(), object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) { completedGestures++; gestureStatus = (if (next) "Avanço executado" else "Retorno executado") + " | Total: $completedGestures" }
            override fun onCancelled(gestureDescription: GestureDescription?) { cancelledGestures++; gestureStatus = "Gesto cancelado | Total cancelados: $cancelledGestures" }
        }, null)
        if (!accepted) { refusedGestures++; gestureStatus = "Gesto recusado" }
    }
}
