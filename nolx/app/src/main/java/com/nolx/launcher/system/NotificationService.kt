package com.nolx.launcher.system

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class MediaInfo(
    val packageName: String,
    val title: String,
    val artist: String,
    val art: Bitmap?,
    val isPlaying: Boolean,
    val durationMs: Long,
    val positionMs: Long,
    val positionUpdateTime: Long,
    val speed: Float,
)

/** Shared state from the notification listener: what's playing and which apps have notifications. */
object NotificationState {
    val media = MutableStateFlow<MediaInfo?>(null)
    val badges = MutableStateFlow<Map<String, Int>>(emptyMap())
    val connected = MutableStateFlow(false)

    /** A new notification arrived (for edge lighting). */
    val posted = kotlinx.coroutines.flow.MutableSharedFlow<String>(extraBufferCapacity = 4)

    @Volatile
    var controller: MediaController? = null

    fun playPause() = tryRun {
        val c = controller ?: return@tryRun
        if (c.playbackState?.state == PlaybackState.STATE_PLAYING) c.transportControls.pause() else c.transportControls.play()
    }

    fun next() = tryRun { controller?.transportControls?.skipToNext() }
    fun previous() = tryRun { controller?.transportControls?.skipToPrevious() }
    fun seekTo(ms: Long) = tryRun { controller?.transportControls?.seekTo(ms) }

    fun openPlayer(context: Context) = tryRun {
        val c = controller ?: return@tryRun
        val pi = c.sessionActivity
        if (pi != null) {
            pi.send()
        } else {
            context.packageManager.getLaunchIntentForPackage(c.packageName)?.let {
                it.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(it)
            }
        }
    }

    private inline fun tryRun(block: () -> Unit) {
        try { block() } catch (_: Exception) { }
    }
}

class NotificationService : NotificationListenerService() {
    private var sessionManager: MediaSessionManager? = null
    private val handler = Handler(Looper.getMainLooper())
    private var current: MediaController? = null

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { list ->
        pickController(list ?: emptyList())
    }

    private val controllerCallback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) = publish()
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            // If a different app starts playing, switch to it.
            refreshSessions()
            publish()
        }
        override fun onSessionDestroyed() {
            refreshSessions()
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        NotificationState.connected.value = true
        try {
            sessionManager = getSystemService(MediaSessionManager::class.java)
            sessionManager?.addOnActiveSessionsChangedListener(sessionsListener, ComponentName(this, NotificationService::class.java), handler)
        } catch (_: Exception) {
        }
        refreshSessions()
        refreshBadges()
    }

    override fun onListenerDisconnected() {
        NotificationState.connected.value = false
        try { sessionManager?.removeOnActiveSessionsChangedListener(sessionsListener) } catch (_: Exception) { }
        try { current?.unregisterCallback(controllerCallback) } catch (_: Exception) { }
        current = null
        NotificationState.controller = null
        NotificationState.media.value = null
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        refreshBadges()
        try {
            val n = sbn ?: return
            val fresh = !n.isOngoing && n.packageName != packageName &&
                n.notification.flags and android.app.Notification.FLAG_GROUP_SUMMARY == 0 &&
                n.notification.flags and android.app.Notification.FLAG_ONLY_ALERT_ONCE == 0 &&
                System.currentTimeMillis() - n.postTime < 5000
            if (fresh) NotificationState.posted.tryEmit(n.packageName)
        } catch (_: Exception) {
        }
    }
    override fun onNotificationRemoved(sbn: StatusBarNotification?) = refreshBadges()

    private fun refreshBadges() {
        try {
            val map = HashMap<String, Int>()
            for (n in activeNotifications ?: emptyArray()) {
                if (n.isOngoing) continue
                if (n.notification.flags and android.app.Notification.FLAG_GROUP_SUMMARY != 0) continue
                map[n.packageName] = (map[n.packageName] ?: 0) + 1
            }
            NotificationState.badges.value = map
        } catch (_: Exception) {
        }
    }

    private fun refreshSessions() {
        try {
            val list = sessionManager?.getActiveSessions(ComponentName(this, NotificationService::class.java)) ?: emptyList()
            pickController(list)
        } catch (_: Exception) {
        }
    }

    private fun pickController(list: List<MediaController>) {
        val best = list.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: list.firstOrNull { it.packageName == current?.packageName }
            ?: list.firstOrNull()
        if (best?.sessionToken != current?.sessionToken) {
            try { current?.unregisterCallback(controllerCallback) } catch (_: Exception) { }
            current = best
            try { best?.registerCallback(controllerCallback, handler) } catch (_: Exception) { }
        }
        NotificationState.controller = best
        publish()
    }

    private fun publish() {
        val c = current
        if (c == null) {
            NotificationState.media.value = null
            return
        }
        try {
            val md = c.metadata
            val st = c.playbackState
            val title = md?.getString(MediaMetadata.METADATA_KEY_TITLE)
                ?: md?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE) ?: ""
            if (title.isEmpty() && st == null) {
                NotificationState.media.value = null
                return
            }
            val artist = md?.getString(MediaMetadata.METADATA_KEY_ARTIST)
                ?: md?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
                ?: md?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE) ?: ""
            val art = md?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: md?.getBitmap(MediaMetadata.METADATA_KEY_ART)
                ?: md?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
            NotificationState.media.value = MediaInfo(
                packageName = c.packageName,
                title = title,
                artist = artist,
                art = art?.let { scaleArt(it) },
                isPlaying = st?.state == PlaybackState.STATE_PLAYING || st?.state == PlaybackState.STATE_BUFFERING,
                durationMs = md?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L,
                positionMs = st?.position ?: 0L,
                positionUpdateTime = st?.lastPositionUpdateTime ?: 0L,
                speed = st?.playbackSpeed ?: 1f,
            )
        } catch (_: Exception) {
        }
    }

    private var lastArtSrc: Bitmap? = null
    private var lastArt: Bitmap? = null

    private fun scaleArt(b: Bitmap): Bitmap? {
        if (b === lastArtSrc) return lastArt
        val scaled = scaleArtInner(b)
        lastArtSrc = b
        lastArt = scaled
        return scaled
    }

    private fun scaleArtInner(b: Bitmap): Bitmap? = try {
        if (b.isRecycled) null
        else if (b.width <= 512 && b.height <= 512) b.copy(Bitmap.Config.ARGB_8888, false)
        else Bitmap.createScaledBitmap(b, 512, 512 * b.height / b.width.coerceAtLeast(1), true)
    } catch (_: Throwable) {
        null
    }

    companion object {
        fun isEnabled(context: Context): Boolean = try {
            val flat = android.provider.Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners") ?: ""
            flat.contains(ComponentName(context, NotificationService::class.java).flattenToString()) ||
                flat.contains(context.packageName + "/")
        } catch (_: Exception) {
            false
        }
    }
}
