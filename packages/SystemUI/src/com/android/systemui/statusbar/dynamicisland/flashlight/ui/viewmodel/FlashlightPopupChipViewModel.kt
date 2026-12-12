/*
 * SPDX-FileCopyrightText: 2026 The Android Open Source Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.statusbar.dynamicisland.flashlight.ui.viewmodel

import androidx.compose.runtime.getValue
import android.content.Context
import com.android.systemui.common.shared.model.ContentDescription
import com.android.systemui.common.shared.model.Icon
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.lifecycle.HydratedActivatable
import com.android.systemui.res.R
import com.android.systemui.statusbar.policy.FlashlightController
import com.android.systemui.statusbar.dynamicisland.flashlight.shared.model.FlashlightPopupModel
import com.android.systemui.statusbar.dynamicisland.popups.ui.viewmodel.StatusBarPopupChipViewModel
import com.android.systemui.statusbar.dynamicisland.shared.model.ChipContent
import com.android.systemui.statusbar.dynamicisland.shared.model.ChipIcon
import com.android.systemui.statusbar.dynamicisland.shared.model.PopupContentModel
import com.android.systemui.statusbar.dynamicisland.shared.model.QuickActionChipId
import com.android.systemui.statusbar.dynamicisland.popups.shared.DynamicIslandFeatureSettings
import com.android.systemui.statusbar.dynamicisland.shared.model.QuickActionChipModel
import com.android.systemui.statusbar.dynamicisland.ui.compose.ChipColors
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

class FlashlightPopupChipViewModel
@AssistedInject
constructor(
    @Application private val context: Context,
    private val flashlightController: FlashlightController,
) : StatusBarPopupChipViewModel, HydratedActivatable() {

    private var callbackScope: ProducerScope<FlashlightState>? = null

    private val flashlightListener =
        object : FlashlightController.FlashlightListener {
            override fun onFlashlightChanged(enabled: Boolean) {
                callbackScope?.trySend(readFlashlightState(enabled = enabled))
            }

            override fun onFlashlightError() {
                callbackScope?.trySend(readFlashlightState())
            }

            override fun onFlashlightAvailabilityChanged(available: Boolean) {
                callbackScope?.trySend(readFlashlightState())
            }

            override fun onFlashlightStrengthChanged(level: Int) {
                callbackScope?.trySend(readFlashlightState())
            }
        }

    override val chip: QuickActionChipModel by
        callbackFlow {
                callbackScope = this
                flashlightController.addCallback(flashlightListener)
                trySend(readFlashlightState())
                awaitClose {
                    flashlightController.removeCallback(flashlightListener)
                    callbackScope = null
                }
            }
            .map(::toPopupChipModel)
            .combine(
                DynamicIslandFeatureSettings.observeDynamicIslandFeatureEnabled(
                    context,
                    DynamicIslandFeatureSettings.FLASHLIGHT,
                )
            ) { model, enabled ->
                if (enabled) model else QuickActionChipModel.Hidden(QuickActionChipId.Flashlight)
            }
            .hydratedStateOf(
                traceName = "chip",
                initialValue = QuickActionChipModel.Hidden(QuickActionChipId.Flashlight),
            )

    private fun toPopupChipModel(state: FlashlightState): QuickActionChipModel {
        if (!state.hasFlashlight || !state.isAvailable || !state.isEnabled) {
            return QuickActionChipModel.Hidden(QuickActionChipId.Flashlight)
        }

        val model =
            FlashlightPopupModel(
                levelPercent = null,
                turnOff = { flashlightController.setFlashlight(false) },
            )

        val contentDescription =
            ContentDescription.Resource(R.string.quick_settings_flashlight_label)

        return QuickActionChipModel.PopupChip(
            chipId = QuickActionChipId.Flashlight,
            icons =
                listOf(
                    ChipIcon(
                        icon =
                            Icon.Resource(
                                resId = R.drawable.ic_dynamic_island_flashlight,
                                contentDescription = contentDescription,
                            ),
                    )
                ),
            chipContent = ChipContent.Text(context.getString(R.string.dynamic_island_flashlight_short)),
            colors = ChipColors.DynamicIsland,
            contentDescription = contentDescription,
            popupContent = PopupContentModel.Flashlight(model),
        )
    }

    private fun readFlashlightState(enabled: Boolean? = null): FlashlightState {
        return FlashlightState(
            hasFlashlight = flashlightController.hasFlashlight(),
            isAvailable = flashlightController.isAvailable(),
            isEnabled = enabled ?: flashlightController.isEnabled(),
        )
    }

    @AssistedFactory
    interface Factory {
        fun create(): FlashlightPopupChipViewModel
    }
}

private data class FlashlightState(
    val hasFlashlight: Boolean,
    val isAvailable: Boolean,
    val isEnabled: Boolean,
)
