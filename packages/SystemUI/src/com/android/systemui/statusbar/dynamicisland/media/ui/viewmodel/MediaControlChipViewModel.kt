/*
 * SPDX-FileCopyrightText: 2024 The Android Open Source Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.statusbar.dynamicisland.media.ui.viewmodel

import androidx.compose.runtime.getValue
import com.android.systemui.common.shared.model.ContentDescription
import com.android.systemui.common.shared.model.Icon
import com.android.systemui.lifecycle.HydratedActivatable
import com.android.systemui.statusbar.dynamicisland.media.domain.interactor.MediaControlChipInteractor
import com.android.systemui.statusbar.dynamicisland.media.shared.model.MediaControlChipModel
import com.android.systemui.statusbar.dynamicisland.popups.ui.viewmodel.StatusBarPopupChipViewModel
import com.android.systemui.statusbar.dynamicisland.shared.model.ChipContent
import com.android.systemui.statusbar.dynamicisland.shared.model.ChipIcon
import com.android.systemui.statusbar.dynamicisland.shared.model.PopupContentModel
import com.android.systemui.statusbar.dynamicisland.shared.model.QuickActionChipId
import com.android.systemui.statusbar.dynamicisland.shared.model.QuickActionChipModel
import com.android.systemui.statusbar.dynamicisland.ui.compose.ChipColors
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import java.util.Locale
import kotlinx.coroutines.flow.combine

class MediaControlChipViewModel
@AssistedInject
constructor(
    mediaControlChipInteractor: MediaControlChipInteractor,
) : StatusBarPopupChipViewModel, HydratedActivatable() {

    override val chip: QuickActionChipModel by
        combine(
            mediaControlChipInteractor.mediaControlChipModel,
            mediaControlChipInteractor.mediaUseWaveform,
        ) { model, useWaveform ->
            toPopupChipModel(model, useWaveform)
        }
            .hydratedStateOf(
                traceName = "chip",
                initialValue = QuickActionChipModel.Hidden(QuickActionChipId.MediaControl),
            )

        private fun toPopupChipModel(
            model: MediaControlChipModel?,
            useWaveform: Boolean = false,
        ): QuickActionChipModel {
        if (model == null || model.songName.isNullOrEmpty()) {
            return QuickActionChipModel.Hidden(QuickActionChipId.MediaControl)
        }

        val contentDescription = model.appName?.let { ContentDescription.Loaded(description = it) }
        val defaultIcon =
            model.appIcon
                ?: model.artworkIcon
                ?: Icon.Resource(
                    resId = com.android.internal.R.drawable.ic_audio_media,
                    contentDescription = contentDescription,
                )

        val songTitle = normalizeSongTitle(model.songName.toString(), model.artistName?.toString())

        return QuickActionChipModel.PopupChip(
            chipId = QuickActionChipId.MediaControl,
            icons = listOf(ChipIcon(icon = defaultIcon, onClick = model.openApp)),
            chipContent = ChipContent.Text(songTitle),
            colors = ChipColors.DynamicIsland,
            contentDescription = contentDescription,
            popupContent = PopupContentModel.Media(model, useWaveform),
        )
    }

    @AssistedFactory
    interface Factory {
        fun create(): MediaControlChipViewModel
    }

    private fun normalizeSongTitle(title: String, artist: String?): String {
        if (title.isBlank()) return title
        val separatorRegex = Regex("\\s*[-–—|•]\\s*")
        val parts = title.split(separatorRegex).map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.size >= 2) {
            val lowerArtist = artist?.lowercase(Locale.getDefault())?.trim()
            if (lowerArtist != null && lowerArtist.isNotEmpty()) {
                if (parts[0].lowercase(Locale.getDefault()) == lowerArtist) {
                    return parts.subList(1, parts.size).joinToString(" - ")
                }
                if (parts.last().lowercase(Locale.getDefault()) == lowerArtist) {
                    return parts.subList(0, parts.size - 1).joinToString(" - ")
                }
            }
            val parenArtistRegex = Regex("\\((?:feat|ft|with|by)[^)]*\\)", RegexOption.IGNORE_CASE)
            return title.replace(parenArtistRegex, "").trim()
        }
        return title
    }
}
