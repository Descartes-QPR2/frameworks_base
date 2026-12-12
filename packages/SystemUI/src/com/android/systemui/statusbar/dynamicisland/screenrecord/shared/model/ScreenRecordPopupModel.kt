/*
 * SPDX-FileCopyrightText: 2026 The Android Open Source Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.statusbar.dynamicisland.screenrecord.shared.model

sealed interface ScreenRecordPopupModel {
    data class Starting(val secondsUntilStarted: Long) : ScreenRecordPopupModel

    data class Recording(
        val startElapsedRealtimeMs: Long,
        val stopRecording: () -> Unit,
    ) : ScreenRecordPopupModel
}
