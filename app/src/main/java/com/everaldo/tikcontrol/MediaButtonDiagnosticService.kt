package com.everaldo.tikcontrol

import android.app.Service
import android.content.Intent
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.IBinder
import android.view.KeyEvent

/**
 * Diagnóstico opt-in: registra uma sessão de mídia para observar NEXT/PREVIOUS.
 * O Android pode encaminhar os botões para outro app (Spotify, TikTok, etc.).
 * Não envia gestos automaticamente e não grava dados pessoais.
 */
class MediaButtonDiagnosticService : Service() {
    private lateinit var session: MediaSession

    companion object {
        @Volatile var lastEvent: String = "Nenhum comando recebido"
            private set
    }

    override fun onCreate() {
        super.onCreate()
        session = MediaSession(this, "TikControlDiagnostico")
        session.setFlags(MediaSession.FLAG_HANDLES_MEDIA_BUTTONS)
        session.setCallback(object : MediaSession.Callback() {
            override fun onSkipToNext() { lastEvent = "PRÓXIMO recebido" }
            override fun onSkipToPrevious() { lastEvent = "ANTERIOR recebido" }
            override fun onMediaButtonEvent(mediaButtonIntent: Intent): Boolean {
                val key = if (android.os.Build.VERSION.SDK_INT >= 33)
                    mediaButtonIntent.getParcelableExtra(Intent.EXTRA_KEY_EVENT, KeyEvent::class.java)
                else @Suppress("DEPRECATION") mediaButtonIntent.getParcelableExtra<KeyEvent>(Intent.EXTRA_KEY_EVENT)
                if (key?.action == KeyEvent.ACTION_DOWN) {
                    when (key.keyCode) {
                        KeyEvent.KEYCODE_MEDIA_NEXT -> { lastEvent = "PRÓXIMO recebido"; return true }
                        KeyEvent.KEYCODE_MEDIA_PREVIOUS -> { lastEvent = "ANTERIOR recebido"; return true }
                    }
                }
                return super.onMediaButtonEvent(mediaButtonIntent)
            }
        })
        session.setPlaybackState(PlaybackState.Builder()
            .setActions(PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS)
            .setState(PlaybackState.STATE_PAUSED, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 0f)
            .build())
        session.isActive = true
        lastEvent = "Diagnóstico ativo; aguardando comando"
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_NOT_STICKY
    override fun onBind(intent: Intent?): IBinder? = null
    override fun onDestroy() { session.isActive = false; session.release(); lastEvent = "Diagnóstico parado"; super.onDestroy() }
}
