/*
 * SPDX-FileCopyrightText: 2026 The Android Open Source Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.statusbar.dynamicisland.ui.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.android.systemui.statusbar.dynamicisland.popups.shared.model.PopupActionModel

@Composable
fun PopupActionChips(
    actions: List<PopupActionModel>,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    if (actions.isEmpty()) {
        return
    }

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        actions.forEach { action ->
            val backgroundColor =
                if (action.emphasized) accent else Color.White.copy(alpha = 0.11f)
            val contentColor =
                if (action.emphasized) MaterialTheme.colorScheme.onPrimary else Color.White

            Text(
                text = action.label,
                style = MaterialTheme.typography.labelLarge,
                color = contentColor,
                modifier =
                    Modifier.background(
                            color = backgroundColor,
                            shape = RoundedCornerShape(22.dp),
                        )
                        .clickable(onClick = action.onClick)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }
    }
}
