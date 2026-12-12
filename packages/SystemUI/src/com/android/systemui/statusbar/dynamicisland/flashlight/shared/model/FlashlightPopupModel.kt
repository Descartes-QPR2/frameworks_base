/*
 * SPDX-FileCopyrightText: 2026 The Android Open Source Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.statusbar.dynamicisland.flashlight.shared.model

data class FlashlightPopupModel(
    val levelPercent: Int?,
    val turnOff: () -> Unit,
)
