/*
 * SPDX-FileCopyrightText: 2025 The AxionAOSP Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.systemui.util

import android.os.Handler
import android.os.Looper
import java.lang.ref.WeakReference
import java.util.concurrent.CopyOnWriteArrayList

class WeakListenerManager<T : Any> {
    private val listeners = CopyOnWriteArrayList<WeakReference<T>>()
    private val mainHandler = Handler(Looper.getMainLooper())

    fun addListener(listener: T) {
        listeners.removeIf { it.get() == null }
        if (listeners.none { it.get() === listener }) {
            listeners.add(WeakReference(listener))
        }
    }

    fun removeListener(listener: T) {
        listeners.removeIf {
            val current = it.get()
            current == null || current === listener
        }
    }

    fun isEmpty(): Boolean = listeners.none { it.get() != null }

    fun notifyOnMain(action: (T) -> Unit) {
        mainHandler.post {
            listeners.removeIf { it.get() == null }
            listeners.forEach { reference -> reference.get()?.let(action) }
        }
    }
}
