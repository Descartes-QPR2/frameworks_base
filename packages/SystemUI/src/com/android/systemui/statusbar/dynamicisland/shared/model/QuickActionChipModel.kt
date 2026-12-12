/*
 * SPDX-FileCopyrightText: 2025 The Android Open Source Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.statusbar.dynamicisland.shared.model

import android.content.Context
import android.graphics.RectF
import com.android.systemui.common.shared.model.ContentDescription
import com.android.systemui.common.shared.model.Icon
import com.android.systemui.statusbar.chips.ui.model.Chronometer
import com.android.systemui.statusbar.dynamicisland.alarm.shared.model.AlarmPopupModel
import com.android.systemui.statusbar.dynamicisland.flashlight.shared.model.FlashlightPopupModel
import com.android.systemui.statusbar.dynamicisland.livescore.shared.model.LiveScoreChipModel
import com.android.systemui.statusbar.dynamicisland.media.shared.model.MediaControlChipModel
import com.android.systemui.statusbar.dynamicisland.screenrecord.shared.model.ScreenRecordPopupModel
import com.android.systemui.statusbar.dynamicisland.stopwatch.shared.model.StopwatchPopupModel
import com.android.systemui.statusbar.dynamicisland.ui.compose.ChipColors
import com.android.systemui.util.time.SystemClock

sealed class QuickActionChipId(val value: String) {
    data object MediaControl : QuickActionChipId("MediaControl")

    data object ScreenRecord : QuickActionChipId("ScreenRecord")

    data object LiveScore : QuickActionChipId("LiveScore")

    data object Flashlight : QuickActionChipId("Flashlight")

    data object Stopwatch : QuickActionChipId("Stopwatch")

    data object Alarm : QuickActionChipId("Alarm")

    data object AvControlsIndicator : QuickActionChipId("AvControlsIndicator")

    data object ShareScreenPrivacyIndicator : QuickActionChipId("ShareScreenPrivacyIndicator")

    data object AssistantIcon : QuickActionChipId("AssistantIcon")

    data object ImeIndicator : QuickActionChipId("ImeIndicator")

    data object ScreenRecording : QuickActionChipId("ScreenRecording")
}

data class ChipIcon(
    val icon: Icon,
    val onClick: (() -> Unit)? = null,
    val isHighlighted: Boolean = false,
)

sealed class ChipContent {
    data class Text(val text: String) : ChipContent()

    data class IconOnly(val icon: Icon) : ChipContent()

    data class Timer(val chronometer: Chronometer, val timeSource: SystemClock) : ChipContent()
}

sealed interface PopupContentModel {
    data object None : PopupContentModel

    data class Media(
        val model: MediaControlChipModel,
        val useWaveform: Boolean = false,
    ) : PopupContentModel

    data class ScreenRecord(val model: ScreenRecordPopupModel) : PopupContentModel

    data class LiveScore(val model: LiveScoreChipModel) : PopupContentModel

    data class Flashlight(val model: FlashlightPopupModel) : PopupContentModel

    data class Stopwatch(val model: StopwatchPopupModel) : PopupContentModel

    data class Alarm(val model: AlarmPopupModel) : PopupContentModel
}

sealed class QuickActionChipModel {
    abstract val logName: String
    abstract val chipId: QuickActionChipId

    data class Hidden(override val chipId: QuickActionChipId, val shouldAnimate: Boolean = true) :
        QuickActionChipModel() {
        override val logName = "Hidden(id=$chipId, anim=$shouldAnimate)"
    }

    data class LaunchChip(
        override val chipId: QuickActionChipId,
        val chipContent: ChipContent,
        val onClick: (Context?) -> Unit = {},
        val isSelected: Boolean = false,
        val contentDescription: ContentDescription? = null,
    ) : QuickActionChipModel() {
        override val logName = "Launch(id=$chipId, selected=$isSelected)"
    }

    data class PopupChip(
        override val chipId: QuickActionChipId,

        val icons: List<ChipIcon>,
        val chipContent: ChipContent? = null,

        val colors: ChipColors = ChipColors.SystemTheme,
        val isPopupShown: Boolean = false,
        val togglePopup: (Context, RectF) -> Unit = { _, _ -> },
        val showPopup: () -> Unit = {},
        val hidePopup: () -> Unit = {},
        val contentDescription: ContentDescription? = null,
        val popupContent: PopupContentModel = PopupContentModel.None,
    ) : QuickActionChipModel() {
        override val logName = "Shown(id=$chipId, toggled=$isPopupShown)"
    }
}

val QuickActionChipModel.PopupChip.chipText: String?
    get() = (chipContent as? ChipContent.Text)?.text
