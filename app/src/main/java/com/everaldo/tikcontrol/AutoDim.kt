package com.everaldo.tikcontrol
import android.content.Context
import android.hardware.*
import android.os.*
import android.provider.Settings
import kotlin.math.*

class AutoDim(private val c: Context): SensorEventListener {
    private val sm = c.getSystemService(SensorManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private val prefs = ControlPrefs.prefs(c)
    private var active = false
    private var lastMotion = 0L
    private var wait = 10000L
    private var gravity: FloatArray? = null
    private var started = 0L
    private val tick = object: Runnable {
        override fun run() {
            if (!active) return
            val power = c.getSystemService(PowerManager::class.java)
            if (!ControlPrefs.parked || !prefs.getBoolean("auto_dim",false) || !power.isInteractive || TikAccessibilityService.instance?.activeSocialName() == null) {
                restore(); lastMotion = SystemClock.elapsedRealtime()
            } else if (SystemClock.elapsedRealtime()-lastMotion >= wait && !prefs.contains("saved_brightness")) dim()
            handler.postDelayed(this,500)
        }
    }
    fun start() {
        if (active || !prefs.getBoolean("auto_dim",false) || !Settings.System.canWrite(c)) return
        restore()
        val acc = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return
        if (!sm.registerListener(this,acc,SensorManager.SENSOR_DELAY_UI)) return
        sm.getDefaultSensor(Sensor.TYPE_GYROSCOPE)?.let { sm.registerListener(this,it,SensorManager.SENSOR_DELAY_UI) }
        active = true; gravity = null; started = SystemClock.elapsedRealtime(); lastMotion = started; wait = 10000L
        handler.post(tick)
    }
    private fun dim() {
        if (!Settings.System.canWrite(c)) return
        val resolver = c.contentResolver
        val old = Settings.System.getInt(resolver,Settings.System.SCREEN_BRIGHTNESS,128)
        val mode = Settings.System.getInt(resolver,Settings.System.SCREEN_BRIGHTNESS_MODE,0)
        if (!prefs.edit().putInt("saved_brightness",old).putInt("saved_mode",mode).commit()) return
        try {
            Settings.System.putInt(resolver,Settings.System.SCREEN_BRIGHTNESS_MODE,0)
            Settings.System.putInt(resolver,Settings.System.SCREEN_BRIGHTNESS,minOf(old,20))
        } catch (_: Exception) { restore() }
    }
    fun restore() {
        if (!prefs.contains("saved_brightness") || !Settings.System.canWrite(c)) return
        try {
            val b = Settings.System.putInt(c.contentResolver,Settings.System.SCREEN_BRIGHTNESS,prefs.getInt("saved_brightness",128))
            val m = Settings.System.putInt(c.contentResolver,Settings.System.SCREEN_BRIGHTNESS_MODE,prefs.getInt("saved_mode",0))
            if (b && m) prefs.edit().remove("saved_brightness").remove("saved_mode").commit()
        } catch (_: Exception) {}
    }
    fun stop() { active = false; handler.removeCallbacks(tick); sm.unregisterListener(this); restore() }
    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    override fun onSensorChanged(e: SensorEvent) {
        if (!active) return
        val v = e.values
        val sensitivity = prefs.getInt("motion_sensitivity",5).coerceIn(1,10)
        val threshold = 2.8f - sensitivity*0.2f
        val moving = if (e.sensor.type == Sensor.TYPE_GYROSCOPE) {
            sqrt(v[0]*v[0]+v[1]*v[1]+v[2]*v[2]) > threshold*0.35f
        } else {
            val g = gravity
            gravity = v.copyOf()
            g != null && (sqrt((v[0]-g[0]).pow(2)+(v[1]-g[1]).pow(2)+(v[2]-g[2]).pow(2)) > threshold || abs(sqrt(v[0]*v[0]+v[1]*v[1]+v[2]*v[2])-9.81f)>threshold)
        }
        if (moving) {
            if (prefs.contains("saved_brightness")) { restore(); wait = 30000L }
            lastMotion = SystemClock.elapsedRealtime()
        }
    }
}
