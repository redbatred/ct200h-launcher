package com.ct200h.launcher

import android.app.admin.DeviceAdminReceiver

/**
 * Lets this home screen be made the unit's owner (one command over USB on install day).
 * As owner it can switch off Android's own pull-down bar, so only this interface shows.
 */
class AdminReceiver : DeviceAdminReceiver()
