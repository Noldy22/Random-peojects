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

/** One notification as NOLX's notification panels show it. */
data class NotifItem(
    val key: String,
    val packageName: String,
    val title: String,
    val text: String,
    val postTime: Long,
    val clearable: Boolean,
    val autoCancel: Boolean,
    val intent: android.app.PendingIntent?,
    val picture: Bitmap?,
)

/** Shared state from the notification listener: what's playing and which apps have notifications. */
object NotificationState {
    val media = MutableStateFlow<MediaInfo?>(null)

    /** Notifications to list, newest first (Full edition, once notification access is on). */
    val items = MutableStateFlow<List<NotifItem>>(emptyList())

    fun open(item: NotifItem): Boolean {
        val sent = PanelControls.send(item.intent)
        if (sent && item.autoCancel) dismiss(item)
        return sent
    }

    fun dismiss(item: NotifItem) = tryRun {
        if (item.clearable) NotificationService.instance?.cancelNotification(item.key)
    }

    fun clearAll() = tryRun { NotificationService.instance?.cancelAllNotifications() }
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
            PanelControls.send(pi)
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
        instance = this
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
        if (instance === this) instance = null
        NotificationState.connected.value = false
        NotificationState.items.value = emptyList()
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
        val all = try { activeNotifications ?: emptyArray() } catch (_: Exception) { emptyArray() }
        try {
            val map = HashMap<String, Int>()
            for (n in all) {
                if (n.isOngoing) continue
                if (n.notification.flags and android.app.Notification.FLAG_GROUP_SUMMARY != 0) continue
                map[n.packageName] = (map[n.packageName] ?: 0) + 1
            }
            NotificationState.badges.value = map
        } catch (_: Exception) {
        }
        refreshItems(all)
    }

    private val pictures = HashMap<String, Bitmap?>()

    private fun refreshItems(all: Array<StatusBarNotification>) {
        try {
            val summaryOnly = all.filter { it.notification.flags and android.app.Notification.FLAG_GROUP_SUMMARY != 0 }
            val children = all.filter { it.notification.flags and android.app.Notification.FLAG_GROUP_SUMMARY == 0 }.map { it.groupKey }.toSet()
            val list = all.filter { n ->
                val extras = n.notification.extras
                val isMedia = extras?.getString(android.app.Notification.EXTRA_TEMPLATE)?.contains("MediaStyle") == true
                val emptySummary = n in summaryOnly && n.groupKey in children
                n.packageName != packageName && !isMedia && !emptySummary
            }.mapNotNull { n -> toItem(n) }.sortedByDescending { it.postTime }
            pictures.keys.retainAll(list.map { it.key + it.postTime }.toSet())
            NotificationState.items.value = list
        } catch (_: Exception) {
        }
    }

    private fun toItem(n: StatusBarNotification): NotifItem? = try {
        val no = n.notification
        val ex = no.extras
        val title = ex?.getCharSequence(android.app.Notification.EXTRA_TITLE)?.toString()
            ?: ex?.getCharSequence(android.app.Notification.EXTRA_CONVERSATION_TITLE)?.toString() ?: ""
        val text = (ex?.getCharSequence(android.app.Notification.EXTRA_TEXT)
            ?: ex?.getCharSequence(android.app.Notification.EXTRA_BIG_TEXT)
            ?: ex?.getCharSequence(android.app.Notification.EXTRA_SUB_TEXT))?.toString() ?: ""
        if (title.isBlank() && text.isBlank()) null
        else {
            val picKey = n.key + n.postTime
            val pic = pictures.getOrPut(picKey) { loadPicture(no) }
            NotifItem(
                key = n.key,
                packageName = n.packageName,
                title = title,
                text = text,
                postTime = n.postTime,
                clearable = n.isClearable,
                autoCancel = no.flags and android.app.Notification.FLAG_AUTO_CANCEL != 0,
                intent = no.contentIntent,
                picture = pic,
            )
        }
    } catch (_: Exception) {
        null
    }

    /** The sender's photo or picture, small. */
    private fun loadPicture(no: android.app.Notification): Bitmap? = try {
        val d = no.getLargeIcon()?.loadDrawable(this)
        if (d == null) null else {
            val size = 128
            val b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val c = android.graphics.Canvas(b)
            d.setBounds(0, 0, size, size)
            d.draw(c)
            b
        }
    } catch (_: Throwable) {
        null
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
        @Volatile
        var instance: NotificationService? = null
            private set

        fun isEnabled(context: Context): Boolean = try {
            val flat = android.provider.Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners") ?: ""
            flat.contains(ComponentName(context, NotificationService::class.java).flattenToString()) ||
                flat.contains(context.packageName + "/")
        } catch (_: Exception) {
            false
        }
    }
}
