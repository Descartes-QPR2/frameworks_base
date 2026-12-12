/*
 * SPDX-FileCopyrightText: 2025 The Android Open Source Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.statusbar.dynamicisland.ui.compose

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import com.android.systemui.res.R

@Immutable
sealed interface ChipColors {

    @Composable fun chipBackground(isSelected: Boolean, colorScheme: ColorScheme): Color

    @Composable fun chipContent(isSelected: Boolean, colorScheme: ColorScheme): Color

    @Composable fun chipOutline(isSelected: Boolean, colorScheme: ColorScheme): Color

    @Composable
    fun icon(isSelected: Boolean, isHighlighted: Boolean, colorScheme: ColorScheme): Color

    @Composable fun iconBackground(isSelected: Boolean, colorScheme: ColorScheme): Color

    data object SystemTheme : ChipColors {
        @Composable
        override fun chipBackground(isSelected: Boolean, colorScheme: ColorScheme): Color =
            if (isSelected) colorScheme.primary else colorScheme.surfaceDim

        @Composable
        override fun chipContent(isSelected: Boolean, colorScheme: ColorScheme): Color =
            if (isSelected) colorScheme.onPrimary else colorScheme.onSurface

        @Composable
        override fun chipOutline(isSelected: Boolean, colorScheme: ColorScheme): Color =
            colorScheme.outlineVariant

        @Composable
        override fun icon(
            isSelected: Boolean,
            isHighlighted: Boolean,
            colorScheme: ColorScheme,
        ): Color =
            if (isHighlighted) {
                chipBackground(isSelected = isSelected, colorScheme = colorScheme)
            } else {
                chipContent(isSelected = isSelected, colorScheme = colorScheme)
            }

        @Composable
        override fun iconBackground(isSelected: Boolean, colorScheme: ColorScheme): Color =
            if (isSelected) colorScheme.onPrimary else colorScheme.onSurface
    }

    data object AvControlsTheme : ChipColors {
        @Composable private fun privacyGreen() = colorResource(R.color.av_controls_chip_background)

        @Composable private fun privacyBlack() = colorResource(R.color.av_controls_chip_icon_fill)

        @Composable
        override fun chipBackground(isSelected: Boolean, colorScheme: ColorScheme): Color =
            privacyGreen()

        @Composable
        override fun chipOutline(isSelected: Boolean, colorScheme: ColorScheme): Color =
            privacyGreen()

        @Composable
        override fun chipContent(isSelected: Boolean, colorScheme: ColorScheme): Color =
            privacyBlack()

        @Composable
        override fun iconBackground(isSelected: Boolean, colorScheme: ColorScheme): Color =
            privacyBlack()

        @Composable
        override fun icon(
            isSelected: Boolean,
            isHighlighted: Boolean,
            colorScheme: ColorScheme,
        ): Color = privacyBlack()
    }

    data object DynamicIsland : ChipColors {
        private val baseBackground = Color(0xE6000000)
        private val expandedBackground = Color(0xF2000000)

        @Composable
        override fun chipBackground(isSelected: Boolean, colorScheme: ColorScheme): Color =
            if (isSelected) expandedBackground else baseBackground

        @Composable
        override fun chipContent(isSelected: Boolean, colorScheme: ColorScheme): Color =
            Color.White

        @Composable
        override fun chipOutline(isSelected: Boolean, colorScheme: ColorScheme): Color =
            Color.White.copy(alpha = if (isSelected) 0.18f else 0.10f)

        @Composable
        override fun icon(
            isSelected: Boolean,
            isHighlighted: Boolean,
            colorScheme: ColorScheme,
        ): Color = chipContent(isSelected = isSelected, colorScheme = colorScheme)

        @Composable
        override fun iconBackground(isSelected: Boolean, colorScheme: ColorScheme): Color =
            Color.White.copy(alpha = 0.14f)
    }

    data object DynamicIslandAlert : ChipColors {
        private val accent = Color(0xFFFF5A5F)

        @Composable
        override fun chipBackground(isSelected: Boolean, colorScheme: ColorScheme): Color =
            DynamicIsland.chipBackground(isSelected = isSelected, colorScheme = colorScheme)

        @Composable
        override fun chipContent(isSelected: Boolean, colorScheme: ColorScheme): Color = accent

        @Composable
        override fun chipOutline(isSelected: Boolean, colorScheme: ColorScheme): Color =
            accent.copy(alpha = if (isSelected) 0.28f else 0.18f)

        @Composable
        override fun icon(
            isSelected: Boolean,
            isHighlighted: Boolean,
            colorScheme: ColorScheme,
        ): Color = accent

        @Composable
        override fun iconBackground(isSelected: Boolean, colorScheme: ColorScheme): Color =
            accent.copy(alpha = 0.14f)
    }
}
