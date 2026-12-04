package com.everaldo.tikcontrol

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.view.accessibility.AccessibilityEvent

class TikAccessibilityService : AccessibilityService() {
    companion object { var instance: TikAccessibilityService? = null; private set }
    override fun onServiceConnected() { super.onServiceConnected(); instance = this }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit
    override fun onDestroy() { instance = null; super.onDestroy() }

    fun swipe(next: Boolean) {
        // Somente com TikTok em primeiro plano; não controla apps arbitrários.
        val foreground = rootInActiveWindow?.packageName?.toString()
        if (foreground != "com.zhiliaoapp.musically") return
        val dm = resources.displayMetrics
        val x = dm.widthPixels / 2f
        val start = dm.heightPixels * (if (next) 0.75f else 0.30f)
        val end = dm.heightPixels * (if (next) 0.30f else 0.75f)
        val path = Path().apply { moveTo(x, start); lineTo(x, end) }
        dispatchGesture(GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(path, 0, 350)).build(), null, null)
    }
}
