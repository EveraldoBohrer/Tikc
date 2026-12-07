package com.everaldo.tikcontrol

import android.content.Context
import android.os.SystemClock
import androidx.car.app.connection.CarConnection
import androidx.lifecycle.Observer

internal class DemoGate(private val context: Context) {
    private val prefs = context.getSharedPreferences("demo_limit", Context.MODE_PRIVATE)
    private val connection by lazy { CarConnection(context).type }
    private val observer = Observer<Int> { state ->
        if (state == CarConnection.CONNECTION_TYPE_NOT_CONNECTED) {
            prefs.edit().putBoolean("disconnected",true).commit()
        } else if (state == CarConnection.CONNECTION_TYPE_PROJECTION) {
            if (prefs.getBoolean("disconnected",false)) {
                prefs.edit().remove("deadline").remove("elapsedDeadline").putBoolean("disconnected",false).commit()
            }
        }
    }
    fun observe() { if (BuildConfig.DEMO) connection.observeForever(observer) }
    fun close() { if (BuildConfig.DEMO) connection.removeObserver(observer) }
    fun allowed(): Boolean {
        if (!BuildConfig.DEMO) return true
        val end = prefs.getLong("deadline",0L)
        if (end == 0L) return true
        val elapsedEnd = prefs.getLong("elapsedDeadline",0L)
        return System.currentTimeMillis() < end && SystemClock.elapsedRealtime() < elapsedEnd
    }
    fun begin(): Boolean {
        if (!BuildConfig.DEMO) return true
        if (!allowed()) return false
        if (!prefs.contains("deadline")) {
            return prefs.edit().putLong("deadline",System.currentTimeMillis()+300000L)
                .putLong("elapsedDeadline",SystemClock.elapsedRealtime()+300000L).commit()
        }
        return true
    }
}
