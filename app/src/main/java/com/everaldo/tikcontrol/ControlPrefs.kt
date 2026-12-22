package com.everaldo.tikcontrol
import android.content.Context
import android.content.Intent
import java.util.Locale

object ControlPrefs {
    @Volatile var parked = false
    fun prefs(c: Context) = c.getSharedPreferences("control", Context.MODE_PRIVATE)
    fun tr(pt: String, es: String, en: String): String = when(Locale.getDefault().language) { "pt" -> pt; "es" -> es; else -> en }
    fun consent(c: Context) = prefs(c).getBoolean("consent_034", false)
    fun referenceAudio(c: Context) = prefs(c).getBoolean("reference_audio_034", true)
    fun audioConsent(c: Context) = prefs(c).getBoolean("silent_audio_consent_035", false)
    fun custom(c: Context) = prefs(c).getStringSet("custom", emptySet())!!.toSortedSet()
    fun label(c: Context, p: String) = runCatching { c.packageManager.getApplicationLabel(c.packageManager.getApplicationInfo(p,0)).toString() }.getOrDefault(p)
    fun allowed(c: Context, p: String?) = p != null && p != c.packageName && (p in custom(c) || p in setOf("com.zhiliaoapp.musically","com.ss.android.ugc.trill","com.instagram.android","com.google.android.youtube","com.facebook.katana","com.facebook.lite","com.kwai.video","com.kuaishou.nebula"))
}
