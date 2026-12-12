/*
 * SPDX-FileCopyrightText: 2025-2026 AxionOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.axdynamicbar.data.source

import com.android.systemui.axdynamicbar.domain.AospChipAbsorptionPolicy
import com.android.systemui.axdynamicbar.domain.AxDynamicBarChipsRefiner
import com.android.systemui.axdynamicbar.model.IslandEvent
import com.android.systemui.dagger.SysUISingleton
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

data class AospChipSnapshot(

    val events: List<IslandEvent.AospChip> = emptyList(),

    val notificationKeys: Set<String> = emptySet(),

    val packages: Set<String> = emptySet(),

    val hasChronometerChip: Boolean = false,
)

@SysUISingleton
class AospChipIslandManager @Inject constructor(
    private val refiner: AxDynamicBarChipsRefiner,
    private val policy: AospChipAbsorptionPolicy,
) {
    val snapshot: Flow<AospChipSnapshot> =
        refiner.chipsFlow
            .map { model ->
                val all = model.active
                policy.prune(all.mapTo(HashSet()) { it.key })

                val absorbed = all.filter { policy.isAbsorbed(it) }
                val notifChips = absorbed.filter { policy.isNotificationChip(it) }

                AospChipSnapshot(
                    events =
                        absorbed
                            .filterNot { policy.isNotificationChip(it) && it.isHidden }
                            .map { IslandEvent.AospChip(active = it) },
                    notificationKeys = notifChips.mapNotNullTo(HashSet()) { it.notificationKey },
                    packages = notifChips.mapNotNullTo(HashSet()) { it.managingPackageName },
                    hasChronometerChip = notifChips.isNotEmpty(),
                )
            }
            .distinctUntilChanged()

    val aospChipEvents: Flow<List<IslandEvent.AospChip>> =
        snapshot.map { it.events }.distinctUntilChanged()
}
