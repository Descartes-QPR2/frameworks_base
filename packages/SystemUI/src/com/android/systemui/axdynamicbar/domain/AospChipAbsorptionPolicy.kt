/*
 * SPDX-FileCopyrightText: 2026 crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.axdynamicbar.domain

import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.statusbar.chips.call.ui.viewmodel.CallChipViewModel
import com.android.systemui.statusbar.chips.casttootherdevice.ui.viewmodel.CastToOtherDeviceChipViewModel
import com.android.systemui.statusbar.chips.screenrecord.ui.viewmodel.ScreenRecordChipViewModel
import com.android.systemui.statusbar.chips.sharetoapp.ui.viewmodel.ShareToAppChipViewModel
import com.android.systemui.statusbar.chips.ui.model.OngoingActivityChipModel
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

@SysUISingleton
class AospChipAbsorptionPolicy @Inject constructor() {

    private val chronometerChipKeys: MutableSet<String> = ConcurrentHashMap.newKeySet()

    fun isAbsorbed(chip: OngoingActivityChipModel.Active): Boolean =
        isSystemChip(chip) || isChronometerNotificationChip(chip)

    fun isNotificationChip(chip: OngoingActivityChipModel.Active): Boolean =
        chip.notificationKey != null &&
            chip.key == chip.notificationKey &&
            !chip.isScreenShareNotification

    fun prune(presentKeys: Set<String>) {
        chronometerChipKeys.retainAll(presentKeys)
    }

    private fun isSystemChip(chip: OngoingActivityChipModel.Active): Boolean {
        val key = chip.key
        return key.startsWith(CallChipViewModel.KEY_PREFIX) ||
            key == ShareToAppChipViewModel.KEY ||
            key == ScreenRecordChipViewModel.KEY ||
            key == CastToOtherDeviceChipViewModel.KEY
    }

    private fun isChronometerNotificationChip(chip: OngoingActivityChipModel.Active): Boolean {
        if (!isNotificationChip(chip)) return false
        if (chip.content is OngoingActivityChipModel.Content.Timer) {
            chronometerChipKeys.add(chip.key)
        }
        return chip.key in chronometerChipKeys
    }
}
