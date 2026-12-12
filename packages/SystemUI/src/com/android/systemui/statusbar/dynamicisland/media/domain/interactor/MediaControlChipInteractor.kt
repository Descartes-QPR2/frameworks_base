/*
 * SPDX-FileCopyrightText: 2024 The Android Open Source Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.statusbar.dynamicisland.media.domain.interactor

import android.app.PendingIntent
import android.content.Context
import android.database.ContentObserver
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.UserHandle
import android.provider.Settings
import androidx.compose.runtime.snapshotFlow
import com.android.systemui.ActivityIntentHelper
import com.android.systemui.common.shared.model.ContentDescription
import com.android.systemui.common.shared.model.Icon as UiIcon
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.media.remedia.data.model.MediaDataUtils
import com.android.systemui.media.controls.domain.pipeline.MediaDataManager
import com.android.systemui.media.controls.domain.pipeline.getNotificationActions
import com.android.systemui.media.controls.shared.model.MediaAction
import com.android.systemui.media.controls.shared.model.MediaButton
import com.android.systemui.media.controls.shared.model.MediaData
import com.android.systemui.media.remedia.data.model.MediaDataModel
import com.android.systemui.media.remedia.data.repository.MediaRepositoryImpl
import com.android.systemui.media.remedia.shared.flag.MediaControlsInComposeFlag
import com.android.systemui.media.remedia.shared.model.MediaSessionState
import com.android.systemui.plugins.ActivityStarter
import com.android.systemui.res.R
import com.android.systemui.statusbar.NotificationLockscreenUserManager
import com.android.systemui.statusbar.policy.KeyguardStateController
import com.android.systemui.statusbar.dynamicisland.media.shared.model.MediaControlChipModel
import com.android.systemui.statusbar.dynamicisland.popups.shared.DynamicIslandFeatureSettings
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private const val PLAYBACK_POSITION_POLL_INTERVAL_MS = 1000L

@SysUISingleton
class MediaControlChipInteractor
@Inject
constructor(
    @Application private val context: Context,
    @Background private val backgroundScope: CoroutineScope,
    private val mediaRepository: MediaRepositoryImpl,
    private val mediaDataManager: MediaDataManager,
    private val activityStarter: ActivityStarter,
    private val activityIntentHelper: ActivityIntentHelper,
    private val lockscreenUserManager: NotificationLockscreenUserManager,
    private val keyguardStateController: KeyguardStateController,
) {
    private val isEnabled = MutableStateFlow(false)
    private val isDynamicIslandEnabled = MutableStateFlow(false)
    private var isInitialized = false
    private val currentLyrics = MutableStateFlow<String?>(null)
    private val currentSyncedLyrics = MutableStateFlow<String?>(null)
    private val dynamicIslandObserver =
        object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                updateDynamicIslandState()
            }
        }

    private val mediaControlChipModelForScene: Flow<MediaControlState> = snapshotFlow {
        mediaRepository.currentMedia.firstOrNull { it.isActive }?.toMediaControlState(
            context = context,
            activityStarter = activityStarter,
            activityIntentHelper = activityIntentHelper,
            lockscreenUserManager = lockscreenUserManager,
            keyguardStateController = keyguardStateController,
        )
            ?: MediaControlState.Hidden
    }

    private val mediaControlChipModelLegacy = MutableStateFlow(MediaControlState.Hidden)

    fun updateMediaControlChipModelLegacy(mediaData: MediaData?) {
        if (!MediaControlsInComposeFlag.isEnabled) {
            mediaControlChipModelLegacy.value =
                mediaData?.toMediaControlState(
                    context = context,
                    activityStarter = activityStarter,
                    activityIntentHelper = activityIntentHelper,
                    lockscreenUserManager = lockscreenUserManager,
                    keyguardStateController = keyguardStateController,
                ) ?: MediaControlState.Hidden
        }
    }

    private val mediaControlState: Flow<MediaControlState> =
        if (MediaControlsInComposeFlag.isEnabled) {
            mediaControlChipModelForScene
        } else {
            mediaControlChipModelLegacy
        }

    private val livePlaybackInfo: Flow<PlaybackInfo?> =
        mediaControlState
            .flatMapLatest { state -> state.token.playbackInfoFlow(context) }
            .distinctUntilChanged()

    private val baseMediaControlChipModel: Flow<MediaControlChipModel?> =
        combine(
            mediaControlState,
            livePlaybackInfo,
            isEnabled,
            isDynamicIslandEnabled,
            DynamicIslandFeatureSettings.observeDynamicIslandFeatureEnabled(
                context,
                DynamicIslandFeatureSettings.MEDIA_CONTROLS,
            ),
        ) {
            mediaControlState,
            playbackInfo,
            isEnabled,
            isDynamicIslandEnabled,
            mediaControlsEnabled ->
                if (isEnabled && isDynamicIslandEnabled && mediaControlsEnabled) {
                    mediaControlState.model?.withPlaybackInfo(playbackInfo)
                } else {
                    null
                }
        }

    val mediaUseWaveform: StateFlow<Boolean> =
        DynamicIslandFeatureSettings.observeDynamicIslandFeatureEnabled(
            context,
            "media_waveform_seekbar",
            false,
        ).stateIn(backgroundScope, SharingStarted.WhileSubscribed(), false)

    val mediaControlChipModel: StateFlow<MediaControlChipModel?> =
        combine(
            baseMediaControlChipModel,
            currentLyrics,
            currentSyncedLyrics,
        ) { baseModel, lyrics, syncedLyrics ->
            baseModel?.copy(lyrics = lyrics, syncedLyrics = syncedLyrics)
        }
        .stateIn(backgroundScope, SharingStarted.WhileSubscribed(), null)

    fun initialize() {
        if (isInitialized) {
            return
        }
        isInitialized = true
        if (!MediaControlsInComposeFlag.isEnabled) {
            mediaDataManager.addListener(object : MediaDataManager.Listener {
                private val entries = LinkedHashMap<String, MediaData>()

                override fun onMediaDataLoaded(
                    key: String,
                    oldKey: String?,
                    data: MediaData,
                    immediately: Boolean,
                ) {
                    oldKey?.let { entries.remove(it) }
                    entries.remove(key)
                    if (data.active) entries[key] = data
                    publish()
                }

                override fun onMediaDataRemoved(key: String, userInitiated: Boolean) {
                    entries.remove(key)
                    publish()
                }

                private fun publish() {
                    val active = entries.values.lastOrNull { it.isPlaying == true }
                        ?: entries.values.lastOrNull()
                    updateMediaControlChipModelLegacy(active)
                }
            })
        }
        context.contentResolver.registerContentObserver(
            Settings.System.getUriFor(
                Settings.System.STATUS_BAR_SHOW_DYNAMIC_ISLAND
            ),
            false,
            dynamicIslandObserver,
            UserHandle.USER_ALL,
        )
        updateDynamicIslandState()
        isEnabled.value = true
        setupLyricsWorker()
    }

    private fun updateDynamicIslandState() {
        isDynamicIslandEnabled.value =
            Settings.System.getIntForUser(
                context.contentResolver,
                Settings.System.STATUS_BAR_SHOW_DYNAMIC_ISLAND,
                0,
                UserHandle.USER_CURRENT,
            ) != 0
    }

    private fun setupLyricsWorker() {
        backgroundScope.launch {
            combine(
                baseMediaControlChipModel,
                DynamicIslandFeatureSettings.observeDynamicIslandFeatureEnabled(
                    context,
                    DynamicIslandFeatureSettings.SHOW_LYRICS,
                    false,
                ),
            ) { model, lyricsEnabled ->
                val artist = model?.artistName?.toString()?.takeIf { it.isNotBlank() }
                val song = model?.songName?.toString()?.takeIf { it.isNotBlank() }
                if (lyricsEnabled && artist != null && song != null) artist to song else null
            }.distinctUntilChanged().collectLatest { track ->
                currentLyrics.value = null
                currentSyncedLyrics.value = null
                if (track != null) {
                    fetchLyrics(cleanArtistName(track.first), cleanSongTitle(track.second))
                }
            }
        }
    }

    private fun cleanSongTitle(title: String): String {
        if (title.isBlank()) return title
        val separatorRegex = Regex("\\s+[-–—|•]\\s+")
        var cleaned = title.split(separatorRegex)[0]
        val parentheticalRegex =
            Regex("(?i)\\s*[\\(\\[]([^\\)\\]]*(?:feat|remaster|live|video|version|edit|acoustic|single|studio|mono|stereo|re-recorded)[^\\)\\]]*)[\\]\\)]")
        cleaned = cleaned.replace(parentheticalRegex, "")
        val featRegex = Regex("(?i)\\s+\\b(feat\\.?|featuring|ft\\.?|with)\\b.*")
        cleaned = cleaned.replace(featRegex, "")
        return cleaned.trim()
    }

    private fun cleanArtistName(artist: String): String {
        if (artist.isBlank()) return artist
        val splitRegex = Regex("(?i)\\s*[,/;]\\s*|\\s+\\b(feat\\.?|featuring|ft\\.?|and|&)\\b\\s+")
        return artist.split(splitRegex)[0].trim()
    }

    private suspend fun fetchLyrics(artist: String, song: String) =
        withContext(Dispatchers.IO) {
            var connection: java.net.HttpURLConnection? = null
            try {
                val query = java.net.URLEncoder.encode("$artist $song", "UTF-8")
                val url = java.net.URL("https://lrclib.net/api/search?q=$query")
                connection = url.openConnection() as java.net.HttpURLConnection
                connection.requestMethod = "GET"
                connection.connectTimeout = 5000
                connection.readTimeout = 5000
                connection.setRequestProperty(
                    "User-Agent",
                    "SystemUI-DynamicIslandLyrics/1.0 (https://lineageos.org)",
                )

                if (connection.responseCode == 200) {
                    val response = connection.inputStream.bufferedReader().use { it.readText() }
                    val jsonArray = org.json.JSONArray(response)
                    for (i in 0 until jsonArray.length()) {
                        val item = jsonArray.getJSONObject(i)
                        val plainLyrics = item.optString("plainLyrics", "").trim()
                        val syncedLyrics = item.optString("syncedLyrics", "").trim()

                        if (plainLyrics.isNotBlank() || syncedLyrics.isNotBlank()) {
                            ensureActive()
                            currentLyrics.value = plainLyrics.takeIf { it.isNotBlank() }
                            currentSyncedLyrics.value = syncedLyrics.takeIf { it.isNotBlank() }
                            break
                        }
                    }
                }
            } catch (e: java.io.IOException) {
                android.util.Log.w("MediaControlChipInteractor", "Unable to fetch lyrics", e)
            } catch (e: org.json.JSONException) {
                android.util.Log.w("MediaControlChipInteractor", "Invalid lyrics response", e)
            } finally {
                connection?.disconnect()
            }
        }
}

private fun MediaDataModel.toMediaControlState(
    context: Context,
    activityStarter: ActivityStarter,
    activityIntentHelper: ActivityIntentHelper,
    lockscreenUserManager: NotificationLockscreenUserManager,
    keyguardStateController: KeyguardStateController,
): MediaControlState {
    val notifActions = getNotificationActions(notificationActions, activityStarter)
    val nextAction =
        playbackStateActions?.getActionById(R.id.actionNext)
            ?: playbackStateActions?.actionsOrCustom?.firstOrNull { it.isNextAction() }
            ?: notifActions.firstOrNull { it.isNextAction() }
            ?: notifActions.getOrNull(2)
    val previousAction =
        playbackStateActions?.getActionById(R.id.actionPrev)
            ?: playbackStateActions?.actionsOrCustom?.firstOrNull { it.isPrevAction() }
            ?: notifActions.firstOrNull { it.isPrevAction() }
            ?: notifActions.getOrNull(0)
    val playOrPauseAction =
        playbackStateActions?.getActionById(R.id.actionPlayPause)
            ?: playbackStateActions?.actionsOrCustom?.firstOrNull { it.isPlayOrPauseAction() }
            ?: notifActions.firstOrNull { it.isPlayOrPauseAction() }
            ?: notifActions.getOrNull(1)

    val customActionsForPlayer = listOf(playbackStateActions?.custom0, playbackStateActions?.custom1)
    return MediaControlState(
        model =
            MediaControlChipModel(
                packageName = packageName,
                appIcon = appIconModel.appIcon,
                artworkIcon = background ?: appIconModel.appIcon,
                appName = appName,
                deviceName = outputDevice?.name?.toString(),
                artistName = subtitle,
                songName = title,
                playOrPause = playOrPauseAction,
                customActions = customActionsForPlayer,
                nextAction = nextAction,
                previousAction = previousAction,
                openApp =
                    clickIntent.toAction(
                        activityStarter = activityStarter,
                        activityIntentHelper = activityIntentHelper,
                        lockscreenUserManager = lockscreenUserManager,
                        keyguardStateController = keyguardStateController,
                    ),
                seekTo = token.toSeekAction(context),
                durationMs = durationMs,
                positionMs = positionMs,
                canBeScrubbed = canBeScrubbed,
                isPlaying = state is MediaSessionState.Playing || state is MediaSessionState.Buffering,
            ),
        token = token,
    )
}

private fun MediaData.toMediaControlState(
    context: Context,
    activityStarter: ActivityStarter,
    activityIntentHelper: ActivityIntentHelper,
    lockscreenUserManager: NotificationLockscreenUserManager,
    keyguardStateController: KeyguardStateController,
): MediaControlState {
    val openApp =
        clickIntent.toAction(
            activityStarter = activityStarter,
            activityIntentHelper = activityIntentHelper,
            lockscreenUserManager = lockscreenUserManager,
            keyguardStateController = keyguardStateController,
        )
    val appIcon =
        appIcon?.loadUiIcon(
            context = context,
            contentDescription = ContentDescription.Loaded(app),
        )
    val artworkIcon =
        artwork?.loadUiIcon(
            context = context,
            contentDescription =
                ContentDescription.Loaded(listOfNotNull(artist, song).joinToString(" - ")),
        ) ?: appIcon
    val notifActions = getNotificationActions(actions, activityStarter)
    val nextAction =
        semanticActions?.getActionById(R.id.actionNext)
            ?: semanticActions?.actionsOrCustom?.firstOrNull { it.isNextAction() }
            ?: notifActions.firstOrNull { it.isNextAction() }
            ?: notifActions.getOrNull(2)
    val previousAction =
        semanticActions?.getActionById(R.id.actionPrev)
            ?: semanticActions?.actionsOrCustom?.firstOrNull { it.isPrevAction() }
            ?: notifActions.firstOrNull { it.isPrevAction() }
            ?: notifActions.getOrNull(0)
    val playOrPauseAction =
        semanticActions?.getActionById(R.id.actionPlayPause)
            ?: semanticActions?.actionsOrCustom?.firstOrNull { it.isPlayOrPauseAction() }
            ?: notifActions.firstOrNull { it.isPlayOrPauseAction() }
            ?: notifActions.getOrNull(1)

    val customActionsForPlayer = listOf(semanticActions?.custom0, semanticActions?.custom1)
    return MediaControlState(
        model =
            MediaControlChipModel(
                packageName = packageName,
                appIcon = appIcon,
                artworkIcon = artworkIcon,
                appName = app,
                deviceName = device?.name?.toString(),
                artistName = artist,
                songName = song,
                playOrPause = playOrPauseAction,
                customActions = customActionsForPlayer,
                nextAction = nextAction,
                previousAction = previousAction,
                openApp = openApp,
                seekTo = token.toSeekAction(context),
                durationMs = 0L,
                positionMs = 0L,
                canBeScrubbed = false,
                isPlaying = playOrPauseAction.isPauseAction(),
            ),
        token = token,
    )
}

private fun MediaButton.getActionById(id: Int): MediaAction? =
    when (id) {
        R.id.actionPlayPause -> playOrPause
        R.id.actionNext -> nextOrCustom
        R.id.actionPrev -> prevOrCustom
        R.id.action0 -> custom0
        R.id.action1 -> custom1
        else -> null
    }

private val MediaButton.actionsOrCustom: List<MediaAction>
    get() = listOfNotNull(playOrPause, nextOrCustom, prevOrCustom, custom0, custom1)

private fun MediaAction?.isPlayOrPauseAction(): Boolean {
    val description = this?.contentDescription ?: return false
    return isPlayAction() || isPauseAction()
}

private fun MediaAction?.isPlayAction(): Boolean {
    val description = this?.contentDescription ?: return false
    return description.toString().lowercase().contains("play")
}

private fun MediaAction?.isPauseAction(): Boolean {
    val description = this?.contentDescription ?: return false
    return description.toString().lowercase().contains("pause")
}

private fun MediaAction?.isNextAction(): Boolean {
    val description = this?.contentDescription ?: return false
    return description.toString().lowercase().contains("next")
}

private fun MediaAction?.isPrevAction(): Boolean {
    val description = this?.contentDescription ?: return false
    val text = description.toString().lowercase()
    return text.contains("previous") || text.contains("prev")
}

private fun android.graphics.drawable.Icon?.loadUiIcon(
    context: Context,
    contentDescription: ContentDescription?,
): UiIcon? {
    return this?.loadDrawable(context)?.let { UiIcon.Loaded(it, contentDescription) }
}

private fun PendingIntent?.toAction(
    activityStarter: ActivityStarter,
    activityIntentHelper: ActivityIntentHelper,
    lockscreenUserManager: NotificationLockscreenUserManager,
    keyguardStateController: KeyguardStateController,
): (() -> Unit)? {
    return this?.let { pendingIntent ->
        {
            val showOverLockscreen =
                keyguardStateController.isShowing &&
                    activityIntentHelper.wouldPendingShowOverLockscreen(
                        pendingIntent,
                        lockscreenUserManager.currentUserId,
                    )

            if (showOverLockscreen) {
                activityStarter.startPendingIntentMaybeDismissingKeyguard(
                    pendingIntent,
                    null,
                    null,
                )
            } else {
                activityStarter.postStartActivityDismissingKeyguard(pendingIntent)
            }
        }
    }
}

private fun MediaSession.Token?.toSeekAction(context: Context): ((Long) -> Unit)? {
    return this?.let { token ->
        { targetPositionMs ->
            runCatching {
                MediaController(context, token)
                    .transportControls
                    .seekTo(targetPositionMs.coerceAtLeast(0L))
            }
        }
    }
}

private fun MediaSession.Token?.playbackInfoFlow(context: Context): Flow<PlaybackInfo?> {
    if (this == null) {
        return flowOf(null)
    }
    return callbackFlow {
        val controller =
            runCatching { MediaController(context, this@playbackInfoFlow) }.getOrNull()
                ?: run {
                    trySend(null)
                    close()
                    return@callbackFlow
                }
        var poller: Job? = null

        fun updatePolling(playbackInfo: PlaybackInfo) {
            if (playbackInfo.isPlaying) {
                if (poller?.isActive == true) {
                    return
                }
                poller =
                    launch {
                        while (isActive) {
                            delay(PLAYBACK_POSITION_POLL_INTERVAL_MS)
                            trySend(controller.resolvePlaybackInfo(context))
                        }
                    }
            } else {
                poller?.cancel()
                poller = null
            }
        }

        fun dispatchPlaybackInfo() {
            val playbackInfo = controller.resolvePlaybackInfo(context)
            trySend(playbackInfo)
            updatePolling(playbackInfo)
        }

        val callback =
            object : MediaController.Callback() {
                override fun onPlaybackStateChanged(state: PlaybackState?) {
                    dispatchPlaybackInfo()
                }

                override fun onMetadataChanged(metadata: MediaMetadata?) {
                    dispatchPlaybackInfo()
                }

                override fun onSessionDestroyed() {
                    trySend(null)
                    close()
                }
            }

        controller.registerCallback(callback, Handler(Looper.getMainLooper()))
        dispatchPlaybackInfo()

        awaitClose {
            poller?.cancel()
            runCatching { controller.unregisterCallback(callback) }
        }
    }
}

private fun MediaController.resolvePlaybackInfo(context: Context): PlaybackInfo {
    val metadata = metadata
    val playbackState = playbackState
    val durationMs =
        metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION)?.coerceAtLeast(0L) ?: 0L
    val isPlaying = playbackState?.isActivePlaybackState() == true
    val transportControls = transportControls

    val playOrPauseAction =
        playbackState?.toPlayPauseAction(context = context, controller = this)
            ?: if (isPlaying) {
                MediaAction(
                    icon = context.getDrawable(R.drawable.ic_media_pause_button),
                    action = Runnable { transportControls.pause() },
                    contentDescription = context.getString(R.string.controls_media_button_pause),
                    background = context.getDrawable(R.drawable.ic_media_pause_button_container),
                )
            } else {
                MediaAction(
                    icon = context.getDrawable(R.drawable.ic_media_play_button),
                    action = Runnable { transportControls.play() },
                    contentDescription = context.getString(R.string.controls_media_button_play),
                    background = context.getDrawable(R.drawable.ic_media_play_button_container),
                )
            }

    val nextAction =
        MediaAction(
            icon = context.getDrawable(R.drawable.ic_skip_next_filled),
            action = Runnable { transportControls.skipToNext() },
            contentDescription = context.getString(R.string.controls_media_button_next),
            background = null,
        )

    val previousAction =
        MediaAction(
            icon = context.getDrawable(R.drawable.ic_skip_previous_filled),
            action = Runnable { transportControls.skipToPrevious() },
            contentDescription = context.getString(R.string.controls_media_button_prev),
            background = null,
        )

    return PlaybackInfo(
        durationMs = durationMs,
        positionMs = playbackState?.computeActualPosition(durationMs) ?: 0L,
        canSeek =
            (playbackState?.actions?.and(PlaybackState.ACTION_SEEK_TO) != 0L || durationMs > 0L) && durationMs > 0L,
        isPlaying = isPlaying,
        playOrPause = playOrPauseAction,
        nextAction = nextAction,
        previousAction = previousAction,
    )
}

private fun PlaybackState.computeActualPosition(durationMs: Long): Long {
    var currentPosition = position.coerceAtLeast(0L)
    if (MediaDataUtils.isPlayingState(state) && lastPositionUpdateTime > 0L) {
        currentPosition =
            ((playbackSpeed * (SystemClock.elapsedRealtime() - lastPositionUpdateTime)).toLong() +
                    position)
                .coerceAtLeast(0L)
    }
    return if (durationMs > 0L) currentPosition.coerceAtMost(durationMs) else currentPosition
}

private fun PlaybackState.toPlayPauseAction(
    context: Context,
    controller: MediaController,
): MediaAction? {
    val transportControls = controller.transportControls
    return when {
        MediaDataUtils.isPlayingState(state) && supportsPlaybackAction(PlaybackState.ACTION_PAUSE) ->
            MediaAction(
                icon = context.getDrawable(R.drawable.ic_media_pause_button),
                action = Runnable { transportControls.pause() },
                contentDescription = context.getString(R.string.controls_media_button_pause),
                background = context.getDrawable(R.drawable.ic_media_pause_button_container),
            )
        supportsPlaybackAction(PlaybackState.ACTION_PLAY) ->
            MediaAction(
                icon = context.getDrawable(R.drawable.ic_media_play_button),
                action = Runnable { transportControls.play() },
                contentDescription = context.getString(R.string.controls_media_button_play),
                background = context.getDrawable(R.drawable.ic_media_play_button_container),
            )
        else -> null
    }
}

private fun PlaybackState.supportsPlaybackAction(@PlaybackState.Actions action: Long): Boolean {
    if (
        (action == PlaybackState.ACTION_PLAY || action == PlaybackState.ACTION_PAUSE) &&
            (actions and PlaybackState.ACTION_PLAY_PAUSE) != 0L
    ) {
        return true
    }
    return (actions and action) != 0L
}

private fun PlaybackState.isActivePlaybackState(): Boolean {
    return state == PlaybackState.STATE_PLAYING ||
        state == PlaybackState.STATE_BUFFERING ||
        state == PlaybackState.STATE_FAST_FORWARDING ||
        state == PlaybackState.STATE_REWINDING ||
        state == PlaybackState.STATE_SKIPPING_TO_NEXT ||
        state == PlaybackState.STATE_SKIPPING_TO_PREVIOUS
}

private data class PlaybackInfo(
    val durationMs: Long,
    val positionMs: Long,
    val canSeek: Boolean,
    val isPlaying: Boolean,
    val playOrPause: MediaAction?,
    val nextAction: MediaAction?,
    val previousAction: MediaAction?,
)

private data class MediaControlState(
    val model: MediaControlChipModel?,
    val token: MediaSession.Token?,
) {
    companion object {
        val Hidden = MediaControlState(model = null, token = null)
    }
}

private fun MediaControlChipModel.withPlaybackInfo(playbackInfo: PlaybackInfo?): MediaControlChipModel {
    if (playbackInfo == null) {
        return this
    }
    return copy(
        playOrPause = playbackInfo.playOrPause ?: playOrPause,
        nextAction = playbackInfo.nextAction ?: nextAction,
        previousAction = playbackInfo.previousAction ?: previousAction,
        durationMs = durationMs.takeIf { it > 0L } ?: playbackInfo.durationMs,
        positionMs = playbackInfo.positionMs,
        canBeScrubbed = canBeScrubbed || playbackInfo.canSeek,
        isPlaying = playbackInfo.isPlaying,
    )
}
