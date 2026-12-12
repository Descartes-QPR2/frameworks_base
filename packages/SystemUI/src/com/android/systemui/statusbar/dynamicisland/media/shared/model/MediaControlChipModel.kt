/*
 * SPDX-FileCopyrightText: 2024 The Android Open Source Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.statusbar.dynamicisland.media.shared.model

import com.android.systemui.common.shared.model.Icon
import com.android.systemui.media.controls.shared.model.MediaAction

data class MediaControlChipModel(
    val appIcon: Icon?,
    val artworkIcon: Icon?,
    val appName: String?,
    val artistName: CharSequence?,
    val songName: CharSequence?,
    val playOrPause: MediaAction?,
    val nextAction: MediaAction?,
    val previousAction: MediaAction?,
    val openApp: (() -> Unit)?,
    val seekTo: ((Long) -> Unit)?,
    val durationMs: Long,
    val positionMs: Long,
    val canBeScrubbed: Boolean,
    val isPlaying: Boolean,
    val packageName: String? = null,
    val lyrics: String? = null,
    val syncedLyrics: String? = null,
    val customActions: List<MediaAction?> = emptyList(),
    val deviceName: String? = null,
)
