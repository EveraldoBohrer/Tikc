package com.everaldo.tikcontrol

import android.app.Service
import android.content.Intent
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.IBinder
import android.view.KeyEvent
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Diagnóstico local: registra somente eventos que esta sessão realmente recebe. */
class MediaButtonDiagnosticService : Service() {
    private lateinit var session: MediaSession
    companion object {
        @Volatile var lastEvent = "Nenhum comando recebido"
            private set
        @Volatile var eventCount = 0
            private set
        @Volatile var running = false
            private set
        private fun record(label: String) {
            eventCount++
            val time = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
            lastEvent = "$time — $label (total: $eventCount)"
        }
    }
    override fun onCreate() {
        super.onCreate()
        session = MediaSession(this, "TikControlDiagnostico")
        session.setFlags(MediaSession.FLAG_HANDLES_MEDIA_BUTTONS)
        session.setCallback(object : MediaSession.Callback() {
            override fun onSkipToNext() { record("PRÓXIMO") }
            override fun onSkipToPrevious() { record("ANTERIOR") }
            override fun onMediaButtonEvent(mediaButtonIntent: Intent): Boolean {
                val key = if (android.os.Build.VERSION.SDK_INT >= 33)
                    mediaButtonIntent.getParcelableExtra(Intent.EXTRA_KEY_EVENT, KeyEvent::class.java)
                else @Suppress("DEPRECATION") mediaButtonIntent.getParcelableExtra<KeyEvent>(Intent.EXTRA_KEY_EVENT)
                if (key?.action == KeyEvent.ACTION_DOWN) {
                    when (key.keyCode) {
                        KeyEvent.KEYCODE_MEDIA_NEXT -> { record("PRÓXIMO (tecla)"); return true }
                        KeyEvent.KEYCODE_MEDIA_PREVIOUS -> { record("ANTERIOR (tecla)"); return true }
                        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> { record("PLAY/PAUSE (tecla)"); return true }
                    }
                }
                return super.onMediaButtonEvent(mediaButtonIntent)
            }
        })
        session.setPlaybackState(PlaybackState.Builder()
            .setActions(PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS or PlaybackState.ACTION_PLAY_PAUSE)
            .setState(PlaybackState.STATE_PAUSED, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 0f)
            .build())
        session.isActive = true
        running = true
        eventCount = 0
        lastEvent = "Sessão ativa, aguardando comandos"
    }
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_NOT_STICKY
    override fun onBind(intent: Intent?): IBinder? = null
    override fun onDestroy() {
        session.isActive = false
        session.release()
        running = false
        lastEvent = "Diagnóstico parado; eventos recebidos: $eventCount"
        super.onDestroy()
    }
}
