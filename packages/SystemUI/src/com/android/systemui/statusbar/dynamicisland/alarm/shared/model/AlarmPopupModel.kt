/*
 * SPDX-FileCopyrightText: 2026 The Android Open Source Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.statusbar.dynamicisland.alarm.shared.model

import com.android.systemui.statusbar.dynamicisland.popups.shared.model.PopupActionModel

data class AlarmPopupModel(
    val title: String,
    val triggerTimeMs: Long,
    val chipTimeText: String,
    val fullTimeText: String,
    val dayText: String,
    val onOpen: (() -> Unit)?,
    val actions: List<PopupActionModel> = emptyList(),
)
