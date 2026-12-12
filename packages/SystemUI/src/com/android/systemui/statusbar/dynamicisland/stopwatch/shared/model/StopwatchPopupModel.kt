/*
 * SPDX-FileCopyrightText: 2026 The Android Open Source Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.statusbar.dynamicisland.stopwatch.shared.model

import com.android.systemui.common.shared.model.Icon
import com.android.systemui.statusbar.dynamicisland.popups.shared.model.PopupActionModel

data class StopwatchPopupModel(
    val icon: Icon?,
    val title: String,
    val subtitle: String?,
    val baseElapsedRealtimeMs: Long,
    val isRunning: Boolean,
    val elapsedTimeText: String?,
    val onOpen: (() -> Unit)?,
    val actions: List<PopupActionModel> = emptyList(),
)
