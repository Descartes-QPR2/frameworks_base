/*
 * SPDX-FileCopyrightText: 2025 AxionOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.axion.quicklook;

import com.android.axion.quicklook.QuickLookTarget;

oneway interface IQuickLookCallback {
    void onTargetsUpdated(in List<QuickLookTarget> targets);
}
