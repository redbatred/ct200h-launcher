package com.ct200h.launcher.media

import android.app.PendingIntent
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** One notification, as shown in this home screen's own panel. */
class Note(val key: String, val pkg: String, val title: String, val text: String, val open: PendingIntent?)

/**
 * Android only lets an app see other apps' media sessions if it has an enabled notification
 * listener, so this holds that access. It also keeps the list of current notifications, which
 * this home screen shows in its own panel in place of Android's pull-down.
 */
class MediaListenerService : NotificationListenerService() {
    override fun onListenerConnected() = publish()
    override fun onNotificationPosted(sbn: StatusBarNotification?) = publish()
    override fun onNotificationRemoved(sbn: StatusBarNotification?) = publish()
    override fun onListenerDisconnected() { notes.value = emptyList() }

    private fun publish() {
        notes.value = runCatching {
            activeNotifications.orEmpty()
                .filter { it.packageName != packageName && !it.isOngoing }
                .sortedByDescending { it.postTime }
                .mapNotNull { sbn ->
                    val extras = sbn.notification.extras
                    val title = extras.getCharSequence(android.app.Notification.EXTRA_TITLE)?.toString().orEmpty()
                    val text = extras.getCharSequence(android.app.Notification.EXTRA_TEXT)?.toString().orEmpty()
                    if (title.isBlank() && text.isBlank()) null else Note(sbn.key, sbn.packageName, title, text, sbn.notification.contentIntent)
                }
        }.getOrDefault(emptyList())
    }

    companion object {
        private val notes = MutableStateFlow<List<Note>>(emptyList())
        /** The notifications showing right now, newest first. */
        val current: StateFlow<List<Note>> = notes
    }
}
