/*
 * SPDX-FileCopyrightText: 2026 The Android Open Source Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.statusbar.dynamicisland.ui.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay

@Composable
fun rememberElapsedDurationText(baseElapsedRealtimeMs: Long): String {
    var now by remember(baseElapsedRealtimeMs) {
        mutableLongStateOf(android.os.SystemClock.elapsedRealtime())
    }

    LaunchedEffect(baseElapsedRealtimeMs) {
        while (true) {
            now = android.os.SystemClock.elapsedRealtime()
            delay(1000L)
        }
    }

    val elapsedSeconds = ((now - baseElapsedRealtimeMs).coerceAtLeast(0L) / 1000L)
    return formatElapsedDuration(elapsedSeconds)
}

private fun formatElapsedDuration(totalSeconds: Long): String {
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%02d:%02d".format(minutes, seconds)
    }
}
