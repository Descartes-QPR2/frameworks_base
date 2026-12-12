/*
 * SPDX-FileCopyrightText: 2025-2026 AxionOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.axdynamicbar.domain

import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.statusbar.chips.ui.model.MultipleOngoingActivityChipsModel
import com.android.systemui.statusbar.chips.ui.viewmodel.OngoingActivityChipsRefiner
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map

@SysUISingleton
class AxDynamicBarChipsRefiner @Inject constructor(
    private val settings: AxDynamicBarSettings,
    private val policy: AospChipAbsorptionPolicy,
) : OngoingActivityChipsRefiner {

    private val _chipsFlow = MutableStateFlow(MultipleOngoingActivityChipsModel())
    val chipsFlow: StateFlow<MultipleOngoingActivityChipsModel> = _chipsFlow.asStateFlow()

    override val defaultDisplayOnly = true
    override val changes = settings.isEnabled.map { Unit }

    override fun transform(input: MultipleOngoingActivityChipsModel): MultipleOngoingActivityChipsModel {
        _chipsFlow.value = input
        if (!settings.isEnabled.value) return input

        return input.copy(
            active = input.active.map { chip ->
                if (policy.isAbsorbed(chip)) chip.copy(isHidden = true) else chip
            },
        )
    }
}
