/*
 * SPDX-FileCopyrightText: 2026 The Android Open Source Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.statusbar.dynamicisland.popups.shared.model

data class PopupActionModel(
    val label: String,
    val onClick: () -> Unit,
    val emphasized: Boolean = false,
)
