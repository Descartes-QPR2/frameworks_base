/*
 * SPDX-FileCopyrightText: 2026 The Android Open Source Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.statusbar.dynamicisland.livescore.shared.model

import com.android.systemui.common.shared.model.Icon

data class LiveScoreChipModel(
    val key: String,
    val icon: Icon?,
    val appName: String,
    val title: String?,
    val score: String,
    val subtitle: String?,
    val onOpen: (() -> Unit)?,
)
