package com.everaldo.tikcontrol

import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.media3.common.*
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.*
import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import androidx.media3.session.MediaLibraryService.LibraryParams
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sin

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class MediaButtonDiagnosticService : MediaLibraryService() {
    companion object {
        @Volatile var running = false
        @Volatile var eventCount = 0
        @Volatile var lastEvent = "Nenhum comando"
        @Volatile var connections = "Nenhuma conexão"
        private val counts = linkedMapOf<String, Int>()
        @Synchronized fun record(label: String) {
            eventCount++
            counts[label] = (counts[label] ?: 0) + 1
            lastEvent = label
            Log.i("TikControl", label)
        }
        @Synchronized fun summary() = counts.entries.joinToString("\n") { "${it.key}: ${it.value}" }
    }
    private lateinit var player: ExoPlayer
    private lateinit var library: MediaLibrarySession
    private lateinit var tracks: List<MediaItem>
    private val root = MediaItem.Builder().setMediaId("root").setMediaMetadata(
        MediaMetadata.Builder().setTitle("TikControl Auto").setIsBrowsable(true).setIsPlayable(false).build()).build()

    override fun onCreate() {
        super.onCreate()
        val audio = File(filesDir, "diagnostic.wav")
        if (!audio.exists()) {
            val rate = 16000
            val samples = rate * 8
            val b = ByteBuffer.allocate(44 + samples * 2).order(ByteOrder.LITTLE_ENDIAN)
            b.put("RIFF".toByteArray()).putInt(36 + samples * 2).put("WAVEfmt ".toByteArray())
            b.putInt(16).putShort(1.toShort()).putShort(1.toShort()).putInt(rate).putInt(rate * 2)
            b.putShort(2.toShort()).putShort(16.toShort()).put("data".toByteArray()).putInt(samples * 2)
            for (i in 0 until samples) {
                val tone = if (i % (rate * 2) < rate / 5) (sin(2 * Math.PI * 440 * i / rate) * 900).toInt() else 0
                b.putShort(tone.toShort())
            }
            audio.writeBytes(b.array())
        }
        tracks = (1..3).map { n ->
            MediaItem.Builder().setMediaId("test$n").setUri(Uri.fromFile(audio)).setMediaMetadata(
                MediaMetadata.Builder().setTitle("Faixa de teste $n").setArtist("TikControl Auto 0.6")
                    .setIsBrowsable(false).setIsPlayable(true).build()).build()
        }
        player = ExoPlayer.Builder(this).build()
        player.setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), true)
        player.setMediaItems(tracks)
        player.repeatMode = Player.REPEAT_MODE_ALL
        player.prepare()
        val activity = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        library = MediaLibrarySession.Builder(this, player, object : MediaLibrarySession.Callback {
            override fun onConnect(session: MediaSession, controller: MediaSession.ControllerInfo): MediaSession.ConnectionResult {
                connections = (connections + "\n" + controller.packageName).takeLast(2000)
                Log.i("TikControl", "Connect: " + controller.packageName)
                return super.onConnect(session, controller)
            }
            override fun onGetLibraryRoot(session: MediaLibrarySession, browser: MediaSession.ControllerInfo, params: LibraryParams?): ListenableFuture<LibraryResult<MediaItem>> =
                Futures.immediateFuture(LibraryResult.ofItem(root, params))
            override fun onGetChildren(session: MediaLibrarySession, browser: MediaSession.ControllerInfo, parentId: String, page: Int, pageSize: Int, params: LibraryParams?): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
                val items = if (parentId == "root") tracks.drop((page.toLong() * pageSize).coerceIn(0, tracks.size.toLong()).toInt()).take(pageSize) else emptyList()
                return Futures.immediateFuture(LibraryResult.ofItemList(items, params))
            }
            override fun onGetItem(session: MediaLibrarySession, browser: MediaSession.ControllerInfo, mediaId: String): ListenableFuture<LibraryResult<MediaItem>> {
                val item = (tracks + root).firstOrNull { it.mediaId == mediaId }
                return Futures.immediateFuture(if (item != null) LibraryResult.ofItem(item, null) else LibraryResult.ofError(SessionError.ERROR_BAD_VALUE))
            }
            override fun onAddMediaItems(mediaSession: MediaSession, controller: MediaSession.ControllerInfo, mediaItems: List<MediaItem>): ListenableFuture<List<MediaItem>> =
                Futures.immediateFuture(mediaItems.mapNotNull { requested -> tracks.firstOrNull { it.mediaId == requested.mediaId } })
            override fun onPlayerCommandRequest(session: MediaSession, controller: MediaSession.ControllerInfo, playerCommand: Int): Int {
                val label = when (playerCommand) {
                    Player.COMMAND_SEEK_TO_NEXT, Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM -> "PRÓXIMO"
                    Player.COMMAND_SEEK_TO_PREVIOUS, Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM -> "ANTERIOR"
                    Player.COMMAND_PLAY_PAUSE -> "PLAY/PAUSE"
                    Player.COMMAND_STOP -> "STOP"
                    Player.COMMAND_SEEK_TO_MEDIA_ITEM -> "SELEÇÃO"
                    else -> null
                }
                if (label != null) record(label + " [" + controller.packageName + "]")
                return SessionResult.RESULT_SUCCESS
            }
        }).setSessionActivity(activity).build()
        running = true
    }
    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession = library
    override fun onDestroy() {
        library.release()
        player.release()
        running = false
        super.onDestroy()
    }
}
