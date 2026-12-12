/*
 * SPDX-FileCopyrightText: 2025 AxionOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.axion.quicklook;

import com.android.axion.quicklook.IQuickLookCallback;
import com.android.axion.quicklook.QuickLookTarget;

interface IAxQuickLookService {
    void registerCallback(IQuickLookCallback callback);
    void unregisterCallback(IQuickLookCallback callback);
    List<QuickLookTarget> getCurrentTargets();
    void requestUpdate();
    boolean isProviderEnabled(int providerType);
}
