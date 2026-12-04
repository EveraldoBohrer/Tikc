package com.everaldo.tikcontrol

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.view.accessibility.AccessibilityEvent

class TikAccessibilityService : AccessibilityService() {
    companion object { @Volatile var instance: TikAccessibilityService? = null; private set; @Volatile var gestureStatus = "Aguardando comando" }
    override fun onServiceConnected() { super.onServiceConnected(); instance = this }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit
    override fun onDestroy() { instance = null; super.onDestroy() }

    fun swipe(next: Boolean) {
        // Somente com TikTok em primeiro plano; não controla apps arbitrários.
        val foreground = rootInActiveWindow?.packageName?.toString()
        if (foreground !in setOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill")) { gestureStatus = "TikTok não está em primeiro plano: $foreground"; return }
        val dm = resources.displayMetrics
        val x = dm.widthPixels / 2f
        val start = dm.heightPixels * (if (next) 0.75f else 0.30f)
        val end = dm.heightPixels * (if (next) 0.30f else 0.75f)
        val path = Path().apply { moveTo(x, start); lineTo(x, end) }
        val accepted = dispatchGesture(GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(path, 0, 350)).build(), object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) { gestureStatus = if (next) "Avanço executado" else "Retorno executado" }
            override fun onCancelled(gestureDescription: GestureDescription?) { gestureStatus = "Gesto cancelado" }
        }, null)
        if (!accepted) gestureStatus = "Gesto recusado"
    }
}
