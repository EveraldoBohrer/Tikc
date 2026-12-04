package com.everaldo.tikcontrol

import android.content.Intent
import android.media.MediaDescription
import android.media.browse.MediaBrowser
import android.service.media.MediaBrowserService
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Bundle
import android.view.KeyEvent
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Experimental Android Auto media browser: diagnostics only, no TikTok actions. */
class MediaButtonDiagnosticService : MediaBrowserService() {
    private lateinit var session: MediaSession
    private var playing = false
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
        session = MediaSession(this, "TikControlAutoDiagnostico")
        session.setFlags(MediaSession.FLAG_HANDLES_MEDIA_BUTTONS or MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS)
        session.setCallback(object : MediaSession.Callback() {
            override fun onSkipToNext() { record("PRÓXIMO"); updatePlaybackState() }
            override fun onSkipToPrevious() { record("ANTERIOR"); updatePlaybackState() }
            override fun onPlay() { playing = true; record("PLAY"); updatePlaybackState() }
            override fun onPlayFromMediaId(mediaId: String?, extras: Bundle?) {
                if (mediaId == "diagnostic_item") { playing = true; record("ITEM SELECIONADO"); updatePlaybackState() }
            }
            override fun onStop() { playing = false; record("STOP"); updatePlaybackState() }
            override fun onPlayFromSearch(query: String?, extras: Bundle?) {
                record("PESQUISA POR VOZ (diagnóstico, sem reprodução)")
                updatePlaybackState()
            }
            override fun onPause() { playing = false; record("PAUSE"); updatePlaybackState() }
            override fun onMediaButtonEvent(mediaButtonIntent: Intent): Boolean {
                val key = if (android.os.Build.VERSION.SDK_INT >= 33)
                    mediaButtonIntent.getParcelableExtra(Intent.EXTRA_KEY_EVENT, KeyEvent::class.java)
                else @Suppress("DEPRECATION") mediaButtonIntent.getParcelableExtra<KeyEvent>(Intent.EXTRA_KEY_EVENT)
                if (key?.action == KeyEvent.ACTION_DOWN && key.repeatCount == 0) {
                    when (key.keyCode) {
                        KeyEvent.KEYCODE_MEDIA_NEXT -> { record("PRÓXIMO (tecla)"); return true }
                        KeyEvent.KEYCODE_MEDIA_PREVIOUS -> { record("ANTERIOR (tecla)"); return true }
                        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> { playing = !playing; record("PLAY/PAUSE (tecla)"); updatePlaybackState(); return true }
                    }
                }
                return super.onMediaButtonEvent(mediaButtonIntent)
            }
        })
        session.setMetadata(android.media.MediaMetadata.Builder()
            .putString(android.media.MediaMetadata.METADATA_KEY_MEDIA_ID, "diagnostic_item")
            .putString(android.media.MediaMetadata.METADATA_KEY_TITLE, "Teste dos botões do volante")
            .putString(android.media.MediaMetadata.METADATA_KEY_ARTIST, "TikControl Auto 0.5 — diagnóstico")
            .build())
        updatePlaybackState()
        session.isActive = true
        sessionToken = session.sessionToken
        running = true
        eventCount = 0
        lastEvent = "Navegador de mídia ativo; aguardando comandos"
    }

    private fun updatePlaybackState() {
        session.setPlaybackState(PlaybackState.Builder()
            .setActions(PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS or
                PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or
                PlaybackState.ACTION_PLAY_FROM_MEDIA_ID or PlaybackState.ACTION_PLAY_FROM_SEARCH or PlaybackState.ACTION_STOP)
            .setState(if (playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED, 0L, if (playing) 1f else 0f)
            .build())
    }

    override fun onGetRoot(clientPackageName: String, clientUid: Int, rootHints: Bundle?): BrowserRoot =
        BrowserRoot("tikcontrol_root", null)

    override fun onLoadChildren(parentId: String, result: Result<MutableList<MediaBrowser.MediaItem>>) {
        if (parentId != "tikcontrol_root") {
            result.sendResult(mutableListOf())
            return
        }
        val description = MediaDescription.Builder()
            .setMediaId("diagnostic_item")
            .setTitle("Diagnóstico dos botões")
            .setSubtitle("Teste experimental; não reproduz áudio")
            .build()
        result.sendResult(mutableListOf(MediaBrowser.MediaItem(description, MediaBrowser.MediaItem.FLAG_PLAYABLE)))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_NOT_STICKY

    override fun onDestroy() {
        session.isActive = false
        session.release()
        running = false
        lastEvent = "Diagnóstico parado; eventos recebidos: $eventCount"
        super.onDestroy()
    }
}