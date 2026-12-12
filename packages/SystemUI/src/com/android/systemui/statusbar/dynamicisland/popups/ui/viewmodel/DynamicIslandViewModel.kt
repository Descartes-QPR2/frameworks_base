// SPDX-License-Identifier: Apache-2.0
package com.android.systemui.statusbar.dynamicisland.popups.ui.viewmodel

import android.content.Context
import android.provider.Settings
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.keyguard.domain.interactor.KeyguardTransitionInteractor
import com.android.systemui.keyguard.shared.model.KeyguardState
import com.android.systemui.lifecycle.HydratedActivatable
import com.android.systemui.statusbar.dynamicisland.alarm.ui.viewmodel.AlarmPopupChipViewModel
import com.android.systemui.statusbar.dynamicisland.flashlight.ui.viewmodel.FlashlightPopupChipViewModel
import com.android.systemui.statusbar.dynamicisland.livescore.ui.viewmodel.LiveScorePopupChipViewModel
import com.android.systemui.statusbar.dynamicisland.media.domain.interactor.MediaControlChipInteractor
import com.android.systemui.statusbar.dynamicisland.media.ui.viewmodel.MediaControlChipViewModel
import com.android.systemui.statusbar.dynamicisland.popups.shared.DynamicIslandFeatureSettings
import com.android.systemui.statusbar.dynamicisland.screenrecord.ui.viewmodel.ScreenRecordPopupChipViewModel
import com.android.systemui.statusbar.dynamicisland.shared.model.QuickActionChipId
import com.android.systemui.statusbar.dynamicisland.shared.model.QuickActionChipModel.PopupChip
import com.android.systemui.statusbar.dynamicisland.stopwatch.ui.viewmodel.StopwatchPopupChipViewModel
import javax.inject.Inject
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class DynamicIslandViewModel @Inject constructor(
    @Application private val context: Context,
    private val keyguardTransitionInteractor: KeyguardTransitionInteractor,
    private val mediaInteractor: MediaControlChipInteractor,
    screenRecordFactory: ScreenRecordPopupChipViewModel.Factory,
    liveScoreFactory: LiveScorePopupChipViewModel.Factory,
    flashlightFactory: FlashlightPopupChipViewModel.Factory,
    stopwatchFactory: StopwatchPopupChipViewModel.Factory,
    alarmFactory: AlarmPopupChipViewModel.Factory,
    mediaFactory: MediaControlChipViewModel.Factory,
) : HydratedActivatable() {
    private val screenRecord = screenRecordFactory.create()
    private val liveScore = liveScoreFactory.create()
    private val flashlight = flashlightFactory.create()
    private val stopwatch = stopwatchFactory.create()
    private val alarm = alarmFactory.create()
    private val media = mediaFactory.create()

    private var visible by mutableStateOf(false)
    private var openChip by mutableStateOf<QuickActionChipId?>(null)
    private val activeChips by derivedStateOf {
        if (visible) {
            listOf(screenRecord.chip, liveScore.chip, flashlight.chip, stopwatch.chip, alarm.chip, media.chip)
                .filterIsInstance<PopupChip>()
        } else {
            emptyList()
        }
    }

    val chips: List<PopupChip> by derivedStateOf {
        activeChips.map { chip ->
            chip.copy(
                isPopupShown = openChip == chip.chipId,
                togglePopup = { _, _ ->
                    openChip = if (openChip == chip.chipId) null else chip.chipId
                },
                showPopup = { openChip = chip.chipId },
                hidePopup = { if (openChip == chip.chipId) openChip = null },
            )
        }
    }

    override suspend fun onActivated() = coroutineScope {
        launch {
            snapshotFlow { openChip != null && activeChips.none { it.chipId == openChip } }
                .collect { if (it) openChip = null }
        }
        combine(
            DynamicIslandFeatureSettings.observeDynamicIslandFeatureEnabled(
                context,
                Settings.System.STATUS_BAR_SHOW_DYNAMIC_ISLAND,
                false,
            ),
            keyguardTransitionInteractor.isFinishedIn(KeyguardState.GONE),
        ) { enabled, unlocked -> enabled && unlocked }.collectLatest { show ->
            visible = show
            if (show) {
                mediaInteractor.initialize()
                coroutineScope {
                    launch { screenRecord.activate() }
                    launch { liveScore.activate() }
                    launch { flashlight.activate() }
                    launch { stopwatch.activate() }
                    launch { alarm.activate() }
                    launch { media.activate() }
                }
            }
        }
    }
}
