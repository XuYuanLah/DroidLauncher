package com.xuyuanlah.droidlauncher.data

import android.app.ActivityOptions
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import com.xuyuanlah.droidlauncher.notifications.NotificationPreviewService
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/** What is playing, for the music player on the home screen. */
data class MusicInfo(
    val title: String,
    val artist: String,
    val playing: Boolean,
    val packageName: String,
    val album: String = "",
    /** Track length in ms; 0 when the player does not say. */
    val durationMs: Long = 0,
    /** Position in ms at [positionAtMs] (SystemClock.elapsedRealtime); see LyricsLogic.position. */
    val positionMs: Long = 0,
    val positionAtMs: Long = 0,
    val speed: Float = 1f,
    val canSeek: Boolean = false,
    /** Cover art from the player, when it sends one. */
    val art: Bitmap? = null,
)

/**
 * The media session to show and control: the one playing, else the most recent one. Reading other
 * apps' sessions needs the Notification access the preview already uses, so no new permission.
 */
class MusicRepository(private val context: Context) {

    private val sessions = context.getSystemService(MediaSessionManager::class.java)
    private val listener = ComponentName(context, NotificationPreviewService::class.java)
    private val main = Handler(Looper.getMainLooper())

    @Volatile
    private var current: MediaController? = null

    /** Emits the music line now and on every session, track or play state change; null when nothing plays. */
    fun music(): Flow<MusicInfo?> = callbackFlow {
        val watched = mutableListOf<Pair<MediaController, MediaController.Callback>>()

        fun publish() {
            val active = watched.map { it.first }
            val pick = active.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
                ?: active.firstOrNull { it.metadata != null }
            current = pick
            trySend(pick?.let(::describe))
        }

        fun watch(controllers: List<MediaController>?) {
            watched.forEach { (c, cb) -> c.unregisterCallback(cb) }
            watched.clear()
            controllers.orEmpty().forEach { controller ->
                val callback = object : MediaController.Callback() {
                    override fun onPlaybackStateChanged(state: PlaybackState?) = publish()
                    override fun onMetadataChanged(metadata: MediaMetadata?) = publish()
                    override fun onSessionDestroyed() = publish()
                }
                controller.registerCallback(callback, main)
                watched += controller to callback
            }
            publish()
        }

        val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { watch(it) }
        // Throws SecurityException until Notification access is granted; the caller re-subscribes then.
        val registered = runCatching {
            sessions.addOnActiveSessionsChangedListener(sessionsListener, listener, main)
            main.post { watch(runCatching { sessions.getActiveSessions(listener) }.getOrNull()) }
        }.isSuccess
        if (!registered) trySend(null)

        awaitClose {
            if (registered) sessions.removeOnActiveSessionsChangedListener(sessionsListener)
            main.post {
                watched.forEach { (c, cb) -> c.unregisterCallback(cb) }
                watched.clear()
            }
            current = null
        }
    }.distinctUntilChanged()

    private fun describe(controller: MediaController): MusicInfo? {
        val meta = controller.metadata ?: return null
        val title = meta.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: meta.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: return null
        val artist = meta.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: meta.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: ""
        val state = controller.playbackState
        return MusicInfo(
            title = title,
            artist = artist,
            playing = state?.state == PlaybackState.STATE_PLAYING,
            packageName = controller.packageName,
            album = meta.getString(MediaMetadata.METADATA_KEY_ALBUM).orEmpty(),
            durationMs = meta.getLong(MediaMetadata.METADATA_KEY_DURATION).coerceAtLeast(0),
            positionMs = state?.position?.coerceAtLeast(0) ?: 0,
            positionAtMs = state?.lastPositionUpdateTime ?: 0,
            speed = state?.playbackSpeed?.takeIf { it > 0f } ?: 1f,
            canSeek = (state?.actions ?: 0L) and PlaybackState.ACTION_SEEK_TO != 0L,
            art = meta.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                ?: meta.getBitmap(MediaMetadata.METADATA_KEY_ART)
                ?: meta.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON),
        )
    }

    fun playPause() {
        val controller = current ?: return
        if (controller.playbackState?.state == PlaybackState.STATE_PLAYING) {
            controller.transportControls.pause()
        } else {
            controller.transportControls.play()
        }
    }

    fun seekTo(positionMs: Long) {
        current?.transportControls?.seekTo(positionMs.coerceAtLeast(0))
    }

    fun next() {
        current?.transportControls?.skipToNext()
    }

    fun previous() {
        current?.transportControls?.skipToPrevious()
    }

    /** Opens the player: its own "now playing" screen when it offers one, else the app. */
    fun openPlayer() {
        val controller = current ?: return
        val activity = controller.sessionActivity
        val sent = activity != null && runCatching {
            val options = ActivityOptions.makeBasic()
                .setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
                .toBundle()
            activity.send(context, 0, null, null, null, null, options)
        }.isSuccess
        if (!sent) {
            context.packageManager.getLaunchIntentForPackage(controller.packageName)
                ?.let { runCatching { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
        }
    }
}
