package com.everaldo.tikcontrol

import android.app.*
import android.content.*
import android.media.*
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sin
import android.os.Bundle
import android.support.v4.media.MediaBrowserCompat
import android.support.v4.media.MediaDescriptionCompat
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.media.MediaBrowserServiceCompat

class MediaButtonDiagnosticService : MediaBrowserServiceCompat() {
    companion object {
        @Volatile var running = false
        @Volatile var recoveries = 0
        @Volatile var lastInterruption = "Nenhuma"
        @Volatile var eventCount = 0
        @Volatile var lastEvent = "Nenhum comando"
        @Volatile var connections = ""
        private val counts = linkedMapOf<String, Int>()
        @Synchronized fun record(label: String, source: String) {
            eventCount++
            counts[label] = (counts[label] ?: 0) + 1
            lastEvent = "$label [$source]"
            android.util.Log.i("TikControl", lastEvent)
        }
        @Synchronized fun summary() = counts.entries.joinToString("\n") { "${it.key}: ${it.value}" }
    }
    private lateinit var session: MediaSessionCompat
    private lateinit var audio: AudioManager
    private lateinit var focus: AudioFocusRequest
    private var armed = false
    private var manuallyPaused = false
    private val demoGate by lazy { DemoGate(this) }
    private val demoTick = object : Runnable {
        override fun run() {
            if (BuildConfig.DEMO && armed && !demoGate.allowed()) { pause(); record("Demonstração encerrada","Scroll Auto") }
            titleHandler.postDelayed(this,500)
        }
    }
    private var resumeOnFocus = false
    private var focusSuspended = false
    private var controlOnly = false
    private fun compatibleForeground(): Boolean {
        val pkg = TikAccessibilityService.instance?.rootInActiveWindow?.packageName?.toString() ?: return false
        return socials.any { pkg in it.packages } && audio.mode == AudioManager.MODE_NORMAL
    }
    private fun yieldAudioKeepControl() {
        player?.release(); player = null
        audio.abandonAudioFocusRequest(focus)
        resumeOnFocus = false
        focusSuspended = false
        controlOnly = true
        autoDim.stop()
        session.isActive = true
        publish(false)
        // Keep the controller registered without claiming audio is playing.
        stopForeground(STOP_FOREGROUND_REMOVE)
        record("Controle disponível sem foco de áudio","Scroll Auto")
    }
    private var player: MediaPlayer? = null
    private val autoDim by lazy { AutoDim(this) }
    private val titleHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private var shortcutsVisible = false
    private val hideShortcuts = Runnable {
        shortcutsVisible = false
        refreshQueue()
    }
    private fun refreshQueue() {
        val items = mutableListOf(MediaSessionCompat.QueueItem(
            MediaDescriptionCompat.Builder().setMediaId("control").setTitle(currentTitle()).setIconBitmap(brandArt).build(), 0L))
        if (shortcutsVisible) socials.indices.filter { installed(socials[it]) != null }.forEach {
            items.add(MediaSessionCompat.QueueItem(description(it), (it + 1).toLong()))
        }
        session.setQueue(items)
    }
    private fun revealShortcuts() {
        if (!shortcutsVisible) {
            shortcutsVisible = true
            refreshQueue()
        }
        titleHandler.removeCallbacks(hideShortcuts)
        titleHandler.postDelayed(hideShortcuts, 10000L)
    }
    private var lastTitle = ""
    private val brandArt by lazy { android.graphics.BitmapFactory.decodeResource(resources, R.drawable.scroll_auto_icon) }
    private fun currentTitle(): String {
        val active = TikAccessibilityService.instance?.activeSocialName()
        val name = if (selected == null || selected!!.name.startsWith(active ?: "\u0000")) active else null
        if (BuildConfig.DEMO && !demoGate.allowed()) return ControlPrefs.tr("Demo encerrada","Demo finalizada","Demo ended")
        return name ?: ControlPrefs.tr("Aguardando","Esperando","Waiting")
    }
    private var lastDetectedPackage: String? = null
    private var lastRecoveryAttempt = 0L
    private val supervisor = object : Runnable {
        override fun run() {
            try {
                val prefs = ControlPrefs.prefs(this@MediaButtonDiagnosticService)
                if (ControlPrefs.parked && !manuallyPaused && demoGate.allowed()) {
                    val pkg = TikAccessibilityService.instance?.rootInActiveWindow?.packageName?.toString()
                    if (prefs.getBoolean("auto_detect",true) && pkg != lastDetectedPackage) {
                        lastDetectedPackage = pkg
                        val target = socials.firstOrNull { pkg in it.packages }
                        if (target != null && pkg != null) {
                            selected = target
                            prefs.edit().putString("last_package",pkg).apply()
                            if (!armed && !focusSuspended && !controlOnly) {
                                // A foreground app change must not steal audio focus.
                                if (demoGate.begin()) {
                                    armed = true
                                    controlOnly = true
                                    session.isActive = true
                                    publish(false)
                                }
                            }
                        }
                    }
                    if (prefs.getBoolean("reconnect",true) && armed && !focusSuspended && !controlOnly &&
                        player?.isPlaying != true && android.os.SystemClock.elapsedRealtime()-lastRecoveryAttempt >= 30000L) {
                        lastRecoveryAttempt = android.os.SystemClock.elapsedRealtime()
                        noteInterruption("Reprodução interrompida")
                        play()
                        if (armed && player?.isPlaying == true) recoveries++
                    }
                }
            } catch (e: Exception) { noteInterruption("Supervisor: ${e.message}") }
            finally { titleHandler.postDelayed(this,5000L) }
        }
    }
    private fun noteInterruption(reason: String) {
        lastInterruption = java.text.DateFormat.getDateTimeInstance().format(java.util.Date()) + " — " + reason
    }
    private val titleRefresh = object : Runnable {
        override fun run() {
            val title = currentTitle()
            if (title != lastTitle) {
                updateMetadata()
                refreshQueue()
                notifyChildrenChanged("root")
            }
            titleHandler.postDelayed(this, 750)
        }
    }
    private data class Social(val name: String, val packages: List<String>)
    private val defaults = listOf(
        Social("TikTok", listOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill")),
        Social("Instagram Reels", listOf("com.instagram.android")),
        Social("YouTube Shorts", listOf("com.google.android.youtube")),
        Social("Facebook Reels", listOf("com.facebook.katana", "com.facebook.lite")),
        Social("Kwai", listOf("com.kwai.video", "com.kuaishou.nebula"))
    )
    private val socials: List<Social> get() = defaults + ControlPrefs.custom(this).filter { p -> defaults.none { p in it.packages } }.map { Social(ControlPrefs.label(this,it),listOf(it)) }
    private var selected: Social? = null
    private fun installed(s: Social) = s.packages.firstOrNull { packageManager.getLaunchIntentForPackage(it) != null }
    private fun select(i: Int) {
        if (!ControlPrefs.parked) return
        val s = socials.getOrNull(i) ?: return
        val pkg = installed(s) ?: return
        val launch = packageManager.getLaunchIntentForPackage(pkg) ?: return
        manuallyPaused = false
        selected = s
        ControlPrefs.prefs(this).edit().putString("last_package",pkg).apply()
        index = i
        try {
            val accessibility = TikAccessibilityService.instance
            if (accessibility != null) accessibility.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            else startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) { lastEvent = "Abra ${s.name} no celular" }
        play()
    }
    private var index = 0
    private var controlMode = true
    private fun navigate(next: Boolean) {
        // Both hardware and screen commands run on the same main-thread path.
        titleHandler.post {
            val service = TikAccessibilityService.instance
            val reason = when {
                !ControlPrefs.parked -> "Modo estacionado não autorizado"
                !demoGate.allowed() -> "Demo encerrada"
                !armed -> "Sessão pausada"
                focusSuspended -> "Foco de áudio suspenso"
                controlOnly && !compatibleForeground() -> "Controle sem foco indisponível neste aplicativo"
                service == null -> "Acessibilidade indisponível"
                selected != null && service.activeSocialName()?.let { selected!!.name.startsWith(it) } != true -> "Aplicativo selecionado fora do primeiro plano"
                else -> null
            }
            if (reason != null) {
                TikAccessibilityService.gestureStatus = "Comando descartado: $reason"
                android.util.Log.i("TikControl", TikAccessibilityService.gestureStatus)
            } else {
                revealShortcuts()
                service?.swipe(next)
            }
        }
    }
    private val actions = PlaybackStateCompat.ACTION_PLAY or PlaybackStateCompat.ACTION_PAUSE or
        PlaybackStateCompat.ACTION_PLAY_PAUSE or PlaybackStateCompat.ACTION_STOP or
        PlaybackStateCompat.ACTION_SKIP_TO_NEXT or PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or
        PlaybackStateCompat.ACTION_SKIP_TO_QUEUE_ITEM or PlaybackStateCompat.ACTION_PLAY_FROM_MEDIA_ID or PlaybackStateCompat.ACTION_PLAY_FROM_SEARCH
    private fun description(i: Int): MediaDescriptionCompat {
        val s = socials[i]
        val art = installed(s)?.let { pkg -> runCatching {
            val d = packageManager.getApplicationIcon(pkg)
            val b = android.graphics.Bitmap.createBitmap(96,96,android.graphics.Bitmap.Config.ARGB_8888)
            d.setBounds(0,0,96,96)
            d.draw(android.graphics.Canvas(b))
            b
        }.getOrNull() } ?: brandArt
        return MediaDescriptionCompat.Builder().setMediaId("social$i").setTitle(s.name)
            .setIconBitmap(art).build()
    }
    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEMO) { demoGate.observe(); titleHandler.post(demoTick) }
        audio = getSystemService(AudioManager::class.java)
        focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setOnAudioFocusChangeListener { change ->
                when (change) {
                    AudioManager.AUDIOFOCUS_LOSS_TRANSIENT, AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                        if (armed) {
                            resumeOnFocus = ControlPrefs.prefs(this).getBoolean("reconnect",true)
                            focusSuspended = true
                            player?.pause()
                            autoDim.stop()
                            publish(false)
                            noteInterruption("Foco temporariamente perdido"); record("Foco temporariamente perdido","Android")
                        }
                    }
                    AudioManager.AUDIOFOCUS_GAIN -> {
                        if (resumeOnFocus && focusSuspended && !manuallyPaused && ControlPrefs.parked && demoGate.allowed()) {
                            resumeOnFocus = false
                            focusSuspended = false
                            try { player?.start(); autoDim.start(); publish(player?.isPlaying == true) }
                            catch (e: Exception) { pause(); lastEvent = "Erro ao retomar: ${e.message}" }
                        }
                    }
                    AudioManager.AUDIOFOCUS_LOSS -> {
                        noteInterruption("Foco de áudio perdido")
                        if (armed && !manuallyPaused && ControlPrefs.parked && demoGate.allowed() && compatibleForeground()) {
                            yieldAudioKeepControl()
                        } else { pause(); record("Foco de áudio perdido","Android") }
                    }
                }
            }.build()
        session = MediaSessionCompat(this, "TikControl")
        session.setSessionActivity(PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
        session.setCallback(object : MediaSessionCompat.Callback() {
            private fun log(label: String) = record(label, session.currentControllerInfo.packageName)
            override fun onMediaButtonEvent(mediaButtonEvent: Intent): Boolean {
                val key = if (android.os.Build.VERSION.SDK_INT >= 33)
                    mediaButtonEvent.getParcelableExtra(Intent.EXTRA_KEY_EVENT, android.view.KeyEvent::class.java)
                else {
                    @Suppress("DEPRECATION")
                    mediaButtonEvent.getParcelableExtra<android.view.KeyEvent>(Intent.EXTRA_KEY_EVENT)
                }
                if (key != null && (key.keyCode == android.view.KeyEvent.KEYCODE_MEDIA_NEXT ||
                            key.keyCode == android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS)) {
                    if (key.action == android.view.KeyEvent.ACTION_DOWN && key.repeatCount == 0) {
                        val next = key.keyCode == android.view.KeyEvent.KEYCODE_MEDIA_NEXT
                        log(if (next) "PRÓXIMO (tecla)" else "ANTERIOR (tecla)")
                        navigate(next)
                    }
                    return true
                }
                return super.onMediaButtonEvent(mediaButtonEvent)
            }
            override fun onPlay() { manuallyPaused = false; log("PLAY"); play() }
            override fun onPause() { noteInterruption("Pausa solicitada pelo controlador"); manuallyPaused = true; log("PAUSE"); pause() }
            override fun onStop() { noteInterruption("Encerramento solicitado pelo controlador"); manuallyPaused = true; ControlPrefs.parked = false; log("STOP"); pause(); stopSelf() }
            override fun onSkipToNext() { log("PRÓXIMO"); navigate(true) }
            override fun onSkipToPrevious() { log("ANTERIOR"); navigate(false) }
            override fun onSkipToQueueItem(id: Long) { if (shortcutsVisible && id in 1L..socials.size.toLong()) select((id - 1).toInt()) }
            override fun onPlayFromMediaId(mediaId: String?, extras: Bundle?) {
                log("SELEÇÃO"); if (mediaId == "control") { manuallyPaused = false; play(); return }; mediaId?.takeIf { it.startsWith("social") }?.removePrefix("social")?.toIntOrNull()?.let { select(it) }
            }
            override fun onPlayFromSearch(query: String?, extras: Bundle?) { log("BUSCA") }
        })
        refreshQueue()
        session.setQueueTitle("Scroll Auto")
        sessionToken = session.sessionToken
        publish(false)
        session.isActive = true
        selected = socials.firstOrNull { ControlPrefs.prefs(this).getString("last_package",null) in it.packages }
        running = true
        titleHandler.post(titleRefresh)
        titleHandler.post(supervisor)
    }
    override fun onGetRoot(clientPackageName: String, clientUid: Int, rootHints: Bundle?): BrowserRoot {
        connections = (connections + "\n" + clientPackageName).takeLast(3000)
        android.util.Log.i("TikControl", "Browser: $clientPackageName")
        // Browsing alone does not authorize playback. Explicit selection or Play starts control.
        return BrowserRoot("root", null)
    }
    override fun onLoadChildren(parentId: String, result: Result<MutableList<MediaBrowserCompat.MediaItem>>) {
        result.sendResult(if (parentId == "root") socials.indices.filter { installed(socials[it]) != null }.map { MediaBrowserCompat.MediaItem(description(it), MediaBrowserCompat.MediaItem.FLAG_PLAYABLE) }.toMutableList() else mutableListOf())
    }
    private fun updateMetadata() {
        lastTitle = currentTitle()
        session.setMetadata(MediaMetadataCompat.Builder().putString(MediaMetadataCompat.METADATA_KEY_MEDIA_ID,"control")
            .putBitmap(MediaMetadataCompat.METADATA_KEY_ART,brandArt)
            .putBitmap(MediaMetadataCompat.METADATA_KEY_ALBUM_ART,brandArt)
            .putString(MediaMetadataCompat.METADATA_KEY_TITLE,lastTitle)
            .putString(MediaMetadataCompat.METADATA_KEY_DISPLAY_TITLE,lastTitle)
            .putLong(MediaMetadataCompat.METADATA_KEY_DURATION,8000).build())
    }
    private fun publish(playing: Boolean) {
        updateMetadata()
        session.setPlaybackState(PlaybackStateCompat.Builder().setActions(actions).setActiveQueueItemId(0L)
            .setState(if (playing) PlaybackStateCompat.STATE_PLAYING else PlaybackStateCompat.STATE_PAUSED,0,if (playing) 1f else 0f).build())
    }
    private fun notification(): Notification {
        getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel("diagnostic","Scroll Auto",NotificationManager.IMPORTANCE_LOW))
        return Notification.Builder(this,"diagnostic").setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("Scroll Auto").setContentText("Conversor de gestos ativo")
            .setContentIntent(session.controller.sessionActivity).build()
    }
    private fun play() {
        if (!ControlPrefs.parked || manuallyPaused) { pause(); return }
        if (!demoGate.begin()) { pause(); lastEvent = "Demo: aguarde nova conexão Android Auto"; return }
        if (armed && player?.isPlaying == true) return
        controlOnly = false
        resumeOnFocus = false
        focusSuspended = false
        try {
            startForeground(7, notification())
            if (audio.requestAudioFocus(focus) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) { pause(); lastEvent = "Foco de áudio negado"; return }
            player?.release()
            player = null
            val file = File(filesDir,"scroll_loop_v25.wav")
            if (!file.exists()) {
                val rate = 16000; val samples = rate*8
                val b = ByteBuffer.allocate(44+samples*2).order(ByteOrder.LITTLE_ENDIAN)
                b.put("RIFF".toByteArray()).putInt(36+samples*2).put("WAVEfmt ".toByteArray())
                b.putInt(16).putShort(1.toShort()).putShort(1.toShort()).putInt(rate).putInt(rate*2)
                b.putShort(2.toShort()).putShort(16.toShort()).put("data".toByteArray()).putInt(samples*2)
                for (i in 0 until samples) b.putShort((if(i%(rate*2)<rate/5) sin(2*Math.PI*440*i/rate)*900 else 0.0).toInt().toShort())
                file.writeBytes(b.array())
            }
            player = MediaPlayer().apply {
                setVolume(0f, 0f)
                setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build())
                setDataSource(file.absolutePath); isLooping = true; prepare(); start()
            }
            armed = true
            autoDim.start()
            session.isActive = true
            publish(true)
        } catch (e: Exception) { pause(); lastEvent = "Erro: ${e.message}" }
    }
    private fun pause() {
        armed = false
        controlOnly = false
        resumeOnFocus = false
        focusSuspended = false
        autoDim.stop()
        player?.release(); player = null
        audio.abandonAudioFocusRequest(focus)
        publish(false)
        stopForeground(STOP_FOREGROUND_REMOVE)
    }
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "com.everaldo.tikcontrol.START_TEST" || intent?.action == "com.everaldo.tikcontrol.START_CONTROL") { startForeground(7, notification()); manuallyPaused = false; controlMode = true; selected = socials.firstOrNull { it.packages.contains(intent.getStringExtra("selected_package")) }; ControlPrefs.prefs(this).edit().putString("last_package",intent.getStringExtra("selected_package")).apply(); play() }
        if (intent?.action == "com.everaldo.tikcontrol.STOP_TEST") { pause(); stopSelf() }
        return START_NOT_STICKY
    }
    override fun onDestroy() { titleHandler.removeCallbacks(supervisor); titleHandler.removeCallbacks(demoTick); if (BuildConfig.DEMO) demoGate.close(); titleHandler.removeCallbacks(hideShortcuts); titleHandler.removeCallbacks(titleRefresh); pause(); session.release(); running = false; super.onDestroy() }
}
