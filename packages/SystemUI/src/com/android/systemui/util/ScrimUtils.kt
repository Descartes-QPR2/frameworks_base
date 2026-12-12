/*
 * SPDX-FileCopyrightText: 2025 The AxionAOSP Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.systemui.util

import android.service.notification.StatusBarNotification

object ScrimUtils {
    interface ScrimEventListener {
        fun onNotificationPosted(sbn: StatusBarNotification)
        fun onNotificationRemoved(sbn: StatusBarNotification)
    }

    private val listeners = WeakListenerManager<ScrimEventListener>()

    @JvmStatic
    fun get(): ScrimUtils = this

    fun addListener(listener: ScrimEventListener) = listeners.addListener(listener)
    fun removeListener(listener: ScrimEventListener) = listeners.removeListener(listener)

    fun onNotificationPosted(sbn: StatusBarNotification) {
        listeners.notifyOnMain { it.onNotificationPosted(sbn) }
    }

    fun onNotificationRemoved(sbn: StatusBarNotification) {
        listeners.notifyOnMain { it.onNotificationRemoved(sbn) }
    }
}
