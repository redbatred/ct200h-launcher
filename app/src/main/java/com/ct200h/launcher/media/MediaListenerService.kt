package com.ct200h.launcher.media

import android.service.notification.NotificationListenerService

/**
 * Does nothing itself. Android only lets an app see other apps' media sessions
 * if it has an enabled notification listener, so this exists to hold that access.
 */
class MediaListenerService : NotificationListenerService()
