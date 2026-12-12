/*
 * SPDX-FileCopyrightText: 2026 The Android Open Source Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.statusbar.dynamicisland.livescore.ui.viewmodel

import androidx.compose.runtime.getValue
import android.app.Notification
import android.content.Context
import com.android.systemui.ActivityIntentHelper
import com.android.systemui.common.shared.model.ContentDescription
import com.android.systemui.common.shared.model.Icon
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.lifecycle.HydratedActivatable
import com.android.systemui.plugins.ActivityStarter
import com.android.systemui.statusbar.NotificationLockscreenUserManager
import com.android.systemui.statusbar.notification.domain.interactor.ActiveNotificationsInteractor
import com.android.systemui.notifications.content.shared.model.PromotedNotificationContentModel
import com.android.systemui.notifications.data.model.ActiveNotificationModel
import com.android.systemui.statusbar.policy.KeyguardStateController
import com.android.systemui.statusbar.dynamicisland.livescore.shared.model.LiveScoreChipModel
import com.android.systemui.statusbar.dynamicisland.popups.shared.DynamicIslandFeatureSettings
import com.android.systemui.statusbar.dynamicisland.popups.shared.toActivityLaunchAction
import com.android.systemui.statusbar.dynamicisland.popups.ui.viewmodel.StatusBarPopupChipViewModel
import com.android.systemui.statusbar.dynamicisland.shared.model.ChipContent
import com.android.systemui.statusbar.dynamicisland.shared.model.ChipIcon
import com.android.systemui.statusbar.dynamicisland.shared.model.PopupContentModel
import com.android.systemui.statusbar.dynamicisland.shared.model.QuickActionChipId
import com.android.systemui.statusbar.dynamicisland.shared.model.QuickActionChipModel
import com.android.systemui.statusbar.dynamicisland.ui.compose.ChipColors
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.combine

class LiveScorePopupChipViewModel
@AssistedInject
constructor(
    @Application private val context: Context,
    activeNotificationsInteractor: ActiveNotificationsInteractor,
    private val activityStarter: ActivityStarter,
    private val activityIntentHelper: ActivityIntentHelper,
    private val lockscreenUserManager: NotificationLockscreenUserManager,
    private val keyguardStateController: KeyguardStateController,
) : StatusBarPopupChipViewModel, HydratedActivatable() {

    override val chip: QuickActionChipModel by
        combine(
            activeNotificationsInteractor.promotedOngoingNotifications,
            activeNotificationsInteractor.allRepresentativeNotifications,
            DynamicIslandFeatureSettings.observeDynamicIslandFeatureEnabled(
                context,
                DynamicIslandFeatureSettings.LIVE_SCORES,
            ),
        ) { promotedNotifications, allNotifications, liveScoresEnabled ->
            if (!liveScoresEnabled) {
                return@combine QuickActionChipModel.Hidden(QuickActionChipId.LiveScore)
            }
            val orderedNotifications =
                promotedNotifications.mapNotNull { notif -> allNotifications[notif.key] }
            val candidate =
                orderedNotifications.firstOrNull { it.isLiveScoreCandidate(context) }
                    ?: allNotifications.values.firstOrNull { it.isLiveScoreCandidate(context) }
            toPopupChipModel(
                candidate?.toLiveScoreModel(
                    context = context,
                    activityStarter = activityStarter,
                    activityIntentHelper = activityIntentHelper,
                    lockscreenUserManager = lockscreenUserManager,
                    keyguardStateController = keyguardStateController,
                )
            )
        }
        .hydratedStateOf(
            traceName = "chip",
            initialValue = QuickActionChipModel.Hidden(QuickActionChipId.LiveScore),
        )

    private fun toPopupChipModel(model: LiveScoreChipModel?): QuickActionChipModel {
        if (model == null) {
            return QuickActionChipModel.Hidden(QuickActionChipId.LiveScore)
        }

        val contentDescription =
            ContentDescription.Loaded(
                listOfNotNull(model.title, model.score, model.subtitle).joinToString(" ")
            )

        return QuickActionChipModel.PopupChip(
            chipId = QuickActionChipId.LiveScore,
            icons =
                listOfNotNull(
                    model.icon?.let {
                        ChipIcon(
                            icon = it,
                            onClick = model.onOpen,
                        )
                    }
                ),
            chipContent = ChipContent.Text(buildCollapsedText(model)),
            colors = ChipColors.DynamicIsland,
            contentDescription = contentDescription,
            popupContent = PopupContentModel.LiveScore(model),
        )
    }

    private fun buildCollapsedText(model: LiveScoreChipModel): String {
        val title = model.title?.takeUnless { it.isBlank() } ?: model.appName
        val score = model.score.takeUnless { it.isBlank() }
        return listOfNotNull(score, title.takeUnless { it.isBlank() }).joinToString(" • ")
    }

    @AssistedFactory
    interface Factory {
        fun create(): LiveScorePopupChipViewModel
    }
}

/** Short text from the notification's compact content (replacement for shortCriticalText). */
private fun PromotedNotificationContentModel.shortCriticalText(context: Context): String? =
    (compactContent as? Notification.ResolvedBasicCompactContent)
        ?.text
        ?.takeUnless { it is Notification.Metric.TimeDifference }
        ?.toValueString(context)
        ?.textVariants
        ?.firstOrNull()

private fun ActiveNotificationModel.isLiveScoreCandidate(context: Context): Boolean {
    val content = promotedContent?.privateVersion ?: return false
    if (callType != com.android.systemui.notifications.data.model.CallType.None) {
        return false
    }
    if (content.shortCriticalText(context).isNullOrBlank()) {
        return false
    }
    return !content.title.isNullOrBlank() || !content.text.isNullOrBlank()
}

private fun ActiveNotificationModel.toLiveScoreModel(
    context: Context,
    activityStarter: ActivityStarter,
    activityIntentHelper: ActivityIntentHelper,
    lockscreenUserManager: NotificationLockscreenUserManager,
    keyguardStateController: KeyguardStateController,
): LiveScoreChipModel {
    val content = checkNotNull(promotedContent).privateVersion
    val contentDescription = ContentDescription.Loaded(appName)
    return LiveScoreChipModel(
        key = key,
        icon = statusBarIcon?.loadDrawable(context)?.let { Icon.Loaded(it, contentDescription) },
        appName = appName,
        title = content.title?.toString(),
        score = content.shortCriticalText(context).orEmpty(),
        subtitle = content.text?.toString(),
        onOpen =
            contentIntent.toActivityLaunchAction(
                activityStarter = activityStarter,
                activityIntentHelper = activityIntentHelper,
                lockscreenUserManager = lockscreenUserManager,
                keyguardStateController = keyguardStateController,
            ),
    )
}
