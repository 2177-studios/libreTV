package com.example.ui.screens

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import android.view.OrientationEventListener
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.VpnLock
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLivePlaybackSpeedControl
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter
import androidx.media3.ui.compose.ContentFrame
import androidx.media3.ui.compose.SURFACE_TYPE_SURFACE_VIEW
import com.example.data.model.ChannelEntity
import com.example.data.model.ChannelEpgSummary
import com.example.data.model.EpgProgramEntity
import com.example.data.model.NetworkSettings
import com.example.data.model.ProxyMode
import com.example.network.StreamHeaderProfiles
import com.example.player.AudioSyncDelayProcessor
import com.example.player.SyncRenderersFactory
import com.example.ui.components.ChannelListRow
import com.example.ui.components.ChannelLogoBadge
import com.example.ui.components.LivePulseBadge
import com.example.ui.components.formatEpgTime
import kotlinx.coroutines.delay
import okhttp3.OkHttpClient
import java.util.Locale
import kotlin.math.absoluteValue
import kotlin.math.roundToInt

@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    channel: ChannelEntity?,
    channelList: List<ChannelEntity>,
    okHttpClient: OkHttpClient,
    networkSettings: NetworkSettings,
    audioSyncOffsetMs: Int,
    activeChannelEpg: ChannelEpgSummary? = null,
    activeChannelSchedule: List<EpgProgramEntity> = emptyList(),
    epgNowNextMap: Map<String, ChannelEpgSummary> = emptyMap(),
    nowMs: Long = System.currentTimeMillis(),
    onRefreshEpg: () -> Unit = {},
    onAudioSyncOffsetChange: (Int) -> Unit,
    onNetworkSettingsChange: (NetworkSettings) -> Unit,
    onFindAlternativeMirrors: suspend (ChannelEntity) -> List<ChannelEntity>,
    onSelectChannel: (ChannelEntity) -> Unit,
    onPreviousChannel: () -> Unit,
    onNextChannel: () -> Unit,
    onToggleFavorite: (ChannelEntity) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val lifecycleOwner = LocalLifecycleOwner.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }
    val maxStreamVolume = remember(audioManager) {
        (audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15).coerceAtLeast(1)
    }
    val initialVolume = remember(audioManager, maxStreamVolume) {
        ((audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: maxStreamVolume).toFloat() /
            maxStreamVolume.toFloat()).coerceIn(0f, 1f)
    }

    var isFullscreen by remember { mutableStateOf(isLandscape) }
    var orientationLock by remember { mutableIntStateOf(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED) }
    var showHud by remember { mutableStateOf(true) }
    var showVolumePanel by remember { mutableStateOf(false) }
    var showSyncPanel by remember { mutableStateOf(false) }
    var showGeoUnblockSheet by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(true) }
    var volumeLevel by remember { mutableFloatStateOf(initialVolume) }
    var lastNonZeroVolume by remember {
        mutableFloatStateOf(initialVolume.takeIf { it > 0.05f } ?: 0.6f)
    }
    var isMuted by remember { mutableStateOf(initialVolume <= 0.001f) }
    var playbackError by remember { mutableStateOf<String?>(null) }
    var manualScaleIndex by remember { mutableStateOf<Int?>(null) }
    var qualityModeIndex by remember { mutableIntStateOf(0) }
    var videoResolutionLabel by remember { mutableStateOf<String?>(null) }
    var liveLatencyMs by remember { mutableStateOf<Long?>(null) }
    var autoResyncCount by remember { mutableIntStateOf(0) }
    var baselineLiveOffsetMs by remember { mutableStateOf<Long?>(null) }
    var showChannelDrawer by remember { mutableStateOf(false) }
    var showEpgSheet by remember { mutableStateOf(false) }
    var retryTrigger by remember { mutableIntStateOf(0) }
    var activeStreamChannel by remember(channel?.id) { mutableStateOf(channel) }
    var headerProfileIndex by remember(channel?.id, retryTrigger) { mutableIntStateOf(0) }
    var triedUrls by remember(channel?.id, retryTrigger) { mutableStateOf(emptySet<String>()) }
    var availableMirrors by remember(channel?.id) { mutableStateOf(emptyList<ChannelEntity>()) }
    var unblockBannerText by remember(channel?.id) { mutableStateOf<String?>(null) }

    val scaleModes = listOf(
        ContentScale.Crop to "Remplir",
        ContentScale.FillBounds to "Étirer",
        ContentScale.Fit to "Original"
    )
    // In fullscreen, cover the entire screen by default (Crop); in portrait 16:9, show full frame (Fit)
    val effectiveScaleIndex = manualScaleIndex ?: if (isFullscreen) 0 else 2
    val currentScaleMode = scaleModes[effectiveScaleIndex]

    val qualityModes = listOf("HD Auto", "HD Max", "Éco")
    val currentQualityLabel = qualityModes[qualityModeIndex]

    val enterFullscreen: () -> Unit = {
        isFullscreen = true
        manualScaleIndex = null
        if (!isLandscape) {
            orientationLock = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
    }

    val exitFullscreen: () -> Unit = {
        isFullscreen = false
        manualScaleIndex = null
        orientationLock = if (isLandscape) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    // Automatically sync fullscreen state when device rotates between portrait and landscape
    LaunchedEffect(isLandscape) {
        isFullscreen = isLandscape
        manualScaleIndex = null
        if (!isLandscape && orientationLock == ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT) {
            delay(500)
            orientationLock = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    // Unlock manual orientation lock once the physical device rotation matches
    DisposableEffect(context, orientationLock) {
        val listener = object : OrientationEventListener(context) {
            override fun onOrientationChanged(orientation: Int) {
                if (orientation == ORIENTATION_UNKNOWN) return
                val isPhysicallyLandscape = (orientation in 60..120) || (orientation in 240..300)
                val isPhysicallyPortrait = orientation <= 30 || orientation >= 330
                if (orientationLock == ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE && isPhysicallyLandscape) {
                    orientationLock = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                } else if (orientationLock == ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT && isPhysicallyPortrait) {
                    orientationLock = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                }
            }
        }
        if (orientationLock != ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED && listener.canDetectOrientation()) {
            listener.enable()
        }
        onDispose {
            listener.disable()
        }
    }

    BackHandler {
        when {
            showEpgSheet -> showEpgSheet = false
            showSyncPanel -> showSyncPanel = false
            showVolumePanel -> showVolumePanel = false
            isFullscreen -> exitFullscreen()
            else -> onBack()
        }
    }

    // Apply requested orientation independently from system bar updates
    LaunchedEffect(orientationLock, activity) {
        activity?.requestedOrientation = orientationLock
    }

    // True full-bleed window configuration including display cutouts & transient system bars
    DisposableEffect(isFullscreen, activity) {
        val window = activity?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (window != null) {
            WindowCompat.setDecorFitsSystemWindows(window, false)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                window.attributes = window.attributes.apply {
                    layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                }
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                window.attributes = window.attributes.apply {
                    layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            if (isFullscreen) {
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose { }
    }

    // Restore orientation and system bars only when exiting the player screen
    DisposableEffect(activity) {
        onDispose {
            val window = activity?.window
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            if (activity != null && window != null) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                WindowCompat.getInsetsController(window, window.decorView)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    // Auto-hide HUD after 4 seconds while playing (paused while volume or sync slider is open in fullscreen)
    LaunchedEffect(showHud, showVolumePanel, showSyncPanel, isFullscreen, isPlaying, isBuffering, playbackError) {
        if (!showHud) {
            if (isFullscreen) {
                showVolumePanel = false
                showSyncPanel = false
            }
        } else if (!(isFullscreen && (showVolumePanel || showSyncPanel)) && isPlaying && !isBuffering && playbackError == null) {
            delay(4000)
            showHud = false
        }
    }

    // Sync UI volume level with hardware volume buttons
    DisposableEffect(context, audioManager, maxStreamVolume) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val manager = audioManager ?: return
                val step = manager.getStreamVolume(AudioManager.STREAM_MUSIC)
                val uiStep = (volumeLevel * maxStreamVolume).roundToInt()
                if ((step - uiStep).absoluteValue >= 1) {
                    val fraction = (step.toFloat() / maxStreamVolume.toFloat()).coerceIn(0f, 1f)
                    volumeLevel = fraction
                    if (fraction > 0.01f) {
                        lastNonZeroVolume = fraction
                        isMuted = false
                    } else {
                        isMuted = true
                    }
                }
            }
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter("android.media.VOLUME_CHANGED_ACTION"),
            ContextCompat.RECEIVER_EXPORTED
        )
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    val audioDelayProcessor = remember {
        AudioSyncDelayProcessor(initialDelayMs = if (audioSyncOffsetMs > 0) audioSyncOffsetMs else 0)
    }
    val currentSyncOffsetMs by rememberUpdatedState(audioSyncOffsetMs)

    LaunchedEffect(audioSyncOffsetMs, audioDelayProcessor) {
        audioDelayProcessor.delayMs = if (audioSyncOffsetMs > 0) audioSyncOffsetMs else 0
    }

    val trackSelector = remember(context) {
        DefaultTrackSelector(context).apply {
            parameters = buildUponParameters()
                .clearVideoSizeConstraints()
                .setPreferredAudioLanguage("fr")
                // Avoid mid-stream codec re-instantiations that cause A/V drift
                .setAllowVideoMixedMimeTypeAdaptiveness(false)
                .setAllowVideoNonSeamlessAdaptiveness(false)
                .build()
        }
    }

    val exoPlayer = remember(context) {
        val bandwidthMeter = DefaultBandwidthMeter.Builder(context)
            .setInitialBitrateEstimate(1_800_000L)
            .build()

        // Tight live buffer window keeps latency low and prevents progressive buffer skew
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                4_000,
                12_000,
                1_500,
                2_500
            )
            .setBackBuffer(0, false)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        // Lock live speed at 1.0x so SonicAudioProcessor does not resample and introduce audio lag
        val liveSpeedControl = DefaultLivePlaybackSpeedControl.Builder()
            .setFallbackMinPlaybackSpeed(1.0f)
            .setFallbackMaxPlaybackSpeed(1.0f)
            .build()

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        val renderersFactory = SyncRenderersFactory(
            context = context,
            audioDelayProcessor = audioDelayProcessor,
            videoDelayMsProvider = {
                val offset = currentSyncOffsetMs
                if (offset < 0) -offset else 0
            }
        )

        ExoPlayer.Builder(context, renderersFactory)
            .setTrackSelector(trackSelector)
            .setBandwidthMeter(bandwidthMeter)
            .setLoadControl(loadControl)
            .setLivePlaybackSpeedControl(liveSpeedControl)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
            .apply {
                skipSilenceEnabled = false
                videoScalingMode = C.VIDEO_SCALING_MODE_SCALE_TO_FIT
                videoChangeFrameRateStrategy = C.VIDEO_CHANGE_FRAME_RATE_STRATEGY_OFF
                volume = if (isMuted) 0f else 1f
            }
    }

    // Apply user quality preset without resetting playback or surface
    LaunchedEffect(qualityModeIndex, trackSelector) {
        val builder = trackSelector.buildUponParameters()
        when (qualityModeIndex) {
            0 -> {
                builder
                    .clearVideoSizeConstraints()
                    .setMaxVideoBitrate(4_500_000)
                    .setForceHighestSupportedBitrate(false)
            }
            1 -> {
                builder
                    .clearVideoSizeConstraints()
                    .setMaxVideoBitrate(Int.MAX_VALUE)
                    .setForceHighestSupportedBitrate(true)
            }
            else -> {
                builder
                    .setMaxVideoSize(854, 480)
                    .setMaxVideoBitrate(2_000_000)
                    .setForceHighestSupportedBitrate(false)
            }
        }
        trackSelector.setParameters(builder)
    }

    // Preload alternative mirror streams for instant geo-block failover
    LaunchedEffect(channel?.id) {
        activeStreamChannel = channel
        availableMirrors = if (channel != null) {
            onFindAlternativeMirrors(channel)
        } else {
            emptyList()
        }
    }

    // Auto-clear transient unblock banner once stream plays cleanly
    LaunchedEffect(unblockBannerText, playbackError, isBuffering) {
        if (unblockBannerText != null && !isBuffering && playbackError == null) {
            delay(3500)
            unblockBannerText = null
        }
    }

    // Attach MediaItem whenever active stream URL, HTTP header profile, retryTrigger, or network client changes
    LaunchedEffect(
        activeStreamChannel?.id,
        activeStreamChannel?.streamUrl,
        headerProfileIndex,
        retryTrigger,
        okHttpClient
    ) {
        val current = activeStreamChannel ?: return@LaunchedEffect
        playbackError = null
        videoResolutionLabel = null
        liveLatencyMs = null
        baselineLiveOffsetMs = null
        isBuffering = true

        val resolvedHeaders = StreamHeaderProfiles.resolveHeaders(current, headerProfileIndex)
        val httpFactory = OkHttpDataSource.Factory(okHttpClient)
            .setUserAgent(resolvedHeaders.userAgent)
            .apply {
                if (resolvedHeaders.requestProperties.isNotEmpty()) {
                    setDefaultRequestProperties(resolvedHeaders.requestProperties)
                }
            }

        val mediaItem = MediaItem.Builder()
            .setUri(current.streamUrl)
            .setLiveConfiguration(
                MediaItem.LiveConfiguration.Builder()
                    .setMinPlaybackSpeed(1.0f)
                    .setMaxPlaybackSpeed(1.0f)
                    .build()
            )
            .build()

        // Use HlsMediaSource with chunkless prep disabled for .m3u8 so audio & video initialize from container timestamps
        val isHls = current.streamUrl.contains(".m3u8", ignoreCase = true)
        val mediaSource = if (isHls) {
            HlsMediaSource.Factory(httpFactory)
                .setAllowChunklessPreparation(false)
                .createMediaSource(mediaItem)
        } else {
            DefaultMediaSourceFactory(httpFactory)
                .createMediaSource(mediaItem)
        }

        exoPlayer.setMediaSource(mediaSource)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    // Periodic live-window drift watchdog: locks baseline offset and auto-realigns if buffer drifts > 2.5s
    LaunchedEffect(exoPlayer, isPlaying, isBuffering, playbackError, activeStreamChannel?.id) {
        if (!isPlaying || isBuffering || playbackError != null) return@LaunchedEffect
        var lastDriftCorrectionMs = 0L
        delay(3_000L)
        while (true) {
            if (exoPlayer.isCurrentMediaItemLive) {
                val offset = exoPlayer.currentLiveOffset
                if (offset != C.TIME_UNSET && offset >= 0L) {
                    liveLatencyMs = offset
                    val baseline = baselineLiveOffsetMs
                    if (baseline == null) {
                        baselineLiveOffsetMs = offset
                    } else if ((offset - baseline).absoluteValue > 2_500L) {
                        val now = System.currentTimeMillis()
                        if (now - lastDriftCorrectionMs > 25_000L) {
                            lastDriftCorrectionMs = now
                            baselineLiveOffsetMs = null
                            autoResyncCount++
                            exoPlayer.seekToDefaultPosition()
                        }
                    }
                }
            } else {
                liveLatencyMs = null
            }
            delay(4_000L)
        }
    }

    DisposableEffect(exoPlayer, lifecycleOwner) {
        var lastAutoResyncMs = 0L
        var consecutiveLagWindows = 0

        val playerListener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    playbackError = null
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.height > 0) {
                    videoResolutionLabel = "${videoSize.height}p"
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                if (error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
                    baselineLiveOffsetMs = null
                    exoPlayer.seekToDefaultPosition()
                    exoPlayer.prepare()
                    return
                }

                val current = activeStreamChannel
                val httpCode = (error.cause as? HttpDataSource.InvalidResponseCodeException)?.responseCode
                val isRecoverableIoError = error.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ||
                    error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
                    error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ||
                    error.errorCode == PlaybackException.ERROR_CODE_IO_UNSPECIFIED ||
                    error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED

                if (current != null && isRecoverableIoError) {
                    // Step 1: Cycle through browser / VLC header profiles automatically
                    if (headerProfileIndex < StreamHeaderProfiles.PROFILE_COUNT - 1) {
                        val nextProfile = headerProfileIndex + 1
                        val nextLabel = StreamHeaderProfiles.resolveHeaders(current, nextProfile).profileLabel
                        unblockBannerText = "Déblocage auto ($nextLabel)..."
                        headerProfileIndex = nextProfile
                        isBuffering = true
                        playbackError = null
                        return
                    }

                    // Step 2: Try untried alternative mirror streams matching this channel
                    val updatedTried = triedUrls + current.streamUrl
                    triedUrls = updatedTried
                    val nextMirror = availableMirrors.firstOrNull { !updatedTried.contains(it.streamUrl) }
                    if (nextMirror != null) {
                        triedUrls = updatedTried + nextMirror.streamUrl
                        headerProfileIndex = 0
                        activeStreamChannel = nextMirror
                        unblockBannerText = "Flux restreint — bascule sur un miroir (${nextMirror.countryFlag})"
                        isBuffering = true
                        playbackError = null
                        return
                    }
                }

                unblockBannerText = null
                isBuffering = false
                playbackError = when {
                    httpCode == 403 || httpCode == 451 ||
                        (error.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS && current?.isGeoBlocked == true) ->
                        "Chaîne géo-restreinte par le diffuseur (HTTP ${httpCode ?: 403})."
                    error.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ->
                        "Flux refusé ou indisponible${httpCode?.let { " (HTTP $it)" } ?: ""}."
                    error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
                        error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
                        "Connexion au flux impossible (réseau ou serveur lent)."
                    else ->
                        "Impossible de lire cette chaîne (${error.errorCodeName})."
                }
                showHud = true
            }
        }

        val syncWatchdog = object : AnalyticsListener {
            override fun onAudioUnderrun(
                eventTime: AnalyticsListener.EventTime,
                bufferSize: Int,
                bufferSizeMs: Long,
                elapsedSinceLastFeedMs: Long
            ) {
                val now = System.currentTimeMillis()
                if (now - lastAutoResyncMs > 12_000L && exoPlayer.isCurrentMediaItemLive) {
                    lastAutoResyncMs = now
                    baselineLiveOffsetMs = null
                    autoResyncCount++
                    exoPlayer.seekToDefaultPosition()
                }
            }

            override fun onDroppedVideoFrames(
                eventTime: AnalyticsListener.EventTime,
                droppedFrames: Int,
                elapsedMs: Long
            ) {
                val now = System.currentTimeMillis()
                if (droppedFrames >= 20 && now - lastAutoResyncMs > 15_000L && exoPlayer.isCurrentMediaItemLive) {
                    lastAutoResyncMs = now
                    baselineLiveOffsetMs = null
                    autoResyncCount++
                    exoPlayer.seekToDefaultPosition()
                }
            }

            override fun onVideoFrameProcessingOffset(
                eventTime: AnalyticsListener.EventTime,
                totalProcessingOffsetUs: Long,
                frameCount: Int
            ) {
                if (frameCount < 15 || currentSyncOffsetMs < 0) {
                    consecutiveLagWindows = 0
                    return
                }
                val avgOffsetUs = totalProcessingOffsetUs / frameCount
                if (avgOffsetUs < -180_000L) {
                    consecutiveLagWindows++
                    val now = System.currentTimeMillis()
                    if (consecutiveLagWindows >= 3 && now - lastAutoResyncMs > 20_000L && exoPlayer.isCurrentMediaItemLive) {
                        consecutiveLagWindows = 0
                        lastAutoResyncMs = now
                        baselineLiveOffsetMs = null
                        autoResyncCount++
                        exoPlayer.seekToDefaultPosition()
                    }
                } else {
                    consecutiveLagWindows = 0
                }
            }
        }

        exoPlayer.addListener(playerListener)
        exoPlayer.addAnalyticsListener(syncWatchdog)

        val lifecycleObserver = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> exoPlayer.pause()
                Lifecycle.Event.ON_RESUME -> if (playbackError == null) {
                    if (exoPlayer.isCurrentMediaItemLive) {
                        baselineLiveOffsetMs = null
                        exoPlayer.seekToDefaultPosition()
                    }
                    exoPlayer.play()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
            exoPlayer.removeAnalyticsListener(syncWatchdog)
            exoPlayer.removeListener(playerListener)
            exoPlayer.release()
        }
    }

    val applyVolume: (Float) -> Unit = { target ->
        val clamped = target.coerceIn(0f, 1f)
        volumeLevel = clamped
        if (clamped > 0.01f) {
            lastNonZeroVolume = clamped
            isMuted = false
        } else {
            isMuted = true
        }
        val step = (clamped * maxStreamVolume).roundToInt().coerceIn(0, maxStreamVolume)
        audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, step, 0)
        exoPlayer.volume = if (isMuted) 0f else 1f
    }

    val toggleMute: () -> Unit = {
        if (isMuted || volumeLevel <= 0.01f) {
            val restored = lastNonZeroVolume.coerceAtLeast(0.35f)
            applyVolume(restored)
        } else {
            lastNonZeroVolume = volumeLevel.takeIf { it > 0.05f } ?: 0.6f
            isMuted = true
            exoPlayer.volume = 0f
        }
    }

    val cycleScaleMode: () -> Unit = {
        manualScaleIndex = (effectiveScaleIndex + 1) % scaleModes.size
    }

    val cycleQualityMode: () -> Unit = {
        qualityModeIndex = (qualityModeIndex + 1) % qualityModes.size
    }

    val resyncLiveEdge: () -> Unit = {
        baselineLiveOffsetMs = null
        exoPlayer.seekToDefaultPosition()
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    // Native Compose Media3 ContentFrame stays in the exact same tree slot in portrait & fullscreen
    val playerSurface: @Composable (Modifier) -> Unit = { boxModifier ->
        Box(
            modifier = boxModifier
                .background(Color.Black)
                .clipToBounds()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    when {
                        isFullscreen && showVolumePanel -> showVolumePanel = false
                        isFullscreen && showSyncPanel -> showSyncPanel = false
                        else -> showHud = !showHud
                    }
                }
        ) {
            ContentFrame(
                player = exoPlayer,
                surfaceType = SURFACE_TYPE_SURFACE_VIEW,
                contentScale = currentScaleMode.first,
                modifier = Modifier.fillMaxSize()
            )

            if (isBuffering && playbackError == null) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(44.dp)
                )
            }

            if (unblockBannerText != null && playbackError == null) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xCC0F172A),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = if (isFullscreen) 56.dp else 10.dp)
                        .testTag("player_unblock_banner")
                ) {
                    Text(
                        text = unblockBannerText.orEmpty(),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }

            if (playbackError != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xD9000000))
                        .then(
                            if (isFullscreen) {
                                Modifier
                                    .displayCutoutPadding()
                                    .statusBarsPadding()
                                    .navigationBarsPadding()
                            } else {
                                Modifier
                            }
                        )
                        .padding(12.dp)
                ) {
                    IconButton(
                        onClick = { if (isFullscreen) exitFullscreen() else onBack() },
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Retour",
                            tint = Color.White
                        )
                    }

                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = playbackError ?: "Flux indisponible",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    activeStreamChannel = channel
                                    headerProfileIndex = 0
                                    triedUrls = emptySet()
                                    retryTrigger++
                                },
                                modifier = Modifier.testTag("player_retry_button")
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Réessayer")
                            }
                            FilledTonalButton(
                                onClick = { showGeoUnblockSheet = true },
                                modifier = Modifier.testTag("player_geo_unblock_button")
                            ) {
                                Icon(Icons.Filled.VpnLock, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Débloquer")
                            }
                            OutlinedButton(
                                onClick = onNextChannel,
                                modifier = Modifier.testTag("player_error_next_button")
                            ) {
                                Text("Suivante", color = Color.White)
                            }
                        }
                    }
                }
            }

            // Custom Broadcast HUD Overlay (hidden during blocking error state so text never overlaps)
            AnimatedVisibility(
                visible = showHud && playbackError == null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0xB8000000),
                                    Color(0x18000000),
                                    if (isFullscreen) Color(0xCC000000) else Color(0x44000000)
                                )
                            )
                        )
                        .then(
                            if (isFullscreen) {
                                Modifier
                                    .displayCutoutPadding()
                                    .statusBarsPadding()
                                    .navigationBarsPadding()
                            } else {
                                Modifier
                            }
                        )
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    // Top HUD Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                if (isFullscreen) exitFullscreen() else onBack()
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("player_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Retour",
                                tint = Color.White
                            )
                        }

                        if (channel != null) {
                            ChannelLogoBadge(channel = channel, size = 34.dp, cornerRadius = 8.dp)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = channel.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .clickable(onClick = resyncLiveEdge)
                                            .testTag("player_live_resync_badge")
                                    ) {
                                        LivePulseBadge(label = "DIRECT")
                                    }
                                }
                                Text(
                                    text = "${channel.countryFlag} ${channel.country} • ${channel.category}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFCBD5E1),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val hudProg = activeChannelEpg?.current
                                if (hudProg != null) {
                                    Text(
                                        text = "${formatEpgTime(hudProg.startTimeMs)}–${formatEpgTime(hudProg.stopTimeMs)} • ${hudProg.title}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            IconButton(
                                onClick = { onToggleFavorite(channel) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("player_favorite_button")
                            ) {
                                Icon(
                                    imageVector = if (channel.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                    contentDescription = "Favori",
                                    tint = if (channel.isFavorite) MaterialTheme.colorScheme.secondary else Color.White
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                if (isFullscreen) exitFullscreen() else enterFullscreen()
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("player_fullscreen_button")
                        ) {
                            Icon(
                                imageVector = if (isFullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                                contentDescription = if (isFullscreen) "Quitter plein écran" else "Plein écran",
                                tint = Color.White
                            )
                        }
                    }

                    // Center Zapping & Play/Pause Controls
                    if (playbackError == null && !isBuffering && !(isFullscreen && (showVolumePanel || showSyncPanel))) {
                        Row(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalArrangement = Arrangement.spacedBy(20.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilledTonalIconButton(
                                onClick = onPreviousChannel,
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = Color(0x73000000),
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("player_prev_channel_button")
                            ) {
                                Icon(Icons.Filled.SkipPrevious, contentDescription = "Chaîne précédente")
                            }

                            Surface(
                                onClick = {
                                    if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                                },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.92f),
                                modifier = Modifier
                                    .size(56.dp)
                                    .testTag("player_play_pause_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                        contentDescription = if (isPlaying) "Pause" else "Lecture",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }

                            FilledTonalIconButton(
                                onClick = onNextChannel,
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = Color(0x73000000),
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("player_next_channel_button")
                            ) {
                                Icon(Icons.Filled.SkipNext, contentDescription = "Chaîne suivante")
                            }
                        }
                    }

                    // In Fullscreen, show floating Volume / Sync Panels + Bottom Controls inside the HUD
                    if (isFullscreen) {
                        AnimatedVisibility(
                            visible = showVolumePanel,
                            enter = fadeIn(),
                            exit = fadeOut(),
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(bottom = 58.dp)
                        ) {
                            VolumeSliderCard(
                                volumeLevel = volumeLevel,
                                isMuted = isMuted,
                                maxStreamVolume = maxStreamVolume,
                                onToggleMute = toggleMute,
                                onVolumeChange = applyVolume,
                                modifier = Modifier
                                    .widthIn(max = 360.dp)
                                    .fillMaxWidth()
                            )
                        }

                        AnimatedVisibility(
                            visible = showSyncPanel,
                            enter = fadeIn(),
                            exit = fadeOut(),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 58.dp)
                        ) {
                            SyncCalibrationCard(
                                syncOffsetMs = audioSyncOffsetMs,
                                liveLatencyMs = liveLatencyMs,
                                autoResyncCount = autoResyncCount,
                                onOffsetChange = onAudioSyncOffsetChange,
                                onResyncNow = resyncLiveEdge,
                                modifier = Modifier
                                    .widthIn(max = 440.dp)
                                    .fillMaxWidth()
                            )
                        }

                        PlayerUtilityBar(
                            isMuted = isMuted,
                            volumeLevel = volumeLevel,
                            showVolumePanel = showVolumePanel,
                            showSyncPanel = showSyncPanel,
                            syncOffsetMs = audioSyncOffsetMs,
                            scaleLabel = currentScaleMode.second,
                            qualityModeIndex = qualityModeIndex,
                            qualityLabel = currentQualityLabel,
                            videoResolutionLabel = videoResolutionLabel,
                            onToggleVolumePanel = {
                                val next = !showVolumePanel
                                showVolumePanel = next
                                if (next) showSyncPanel = false
                            },
                            onCycleScale = cycleScaleMode,
                            onCycleQuality = cycleQualityMode,
                            onToggleSyncPanel = {
                                val next = !showSyncPanel
                                showSyncPanel = next
                                if (next) showVolumePanel = false
                            },
                            onOpenGuide = { showEpgSheet = true },
                            onOpenChannels = { showChannelDrawer = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                        )
                    }
                }
            }
        }
    }

    // Single persistent root layout keeps ContentFrame/PlayerSurface unbroken across portrait & fullscreen
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(if (isFullscreen) Color.Black else MaterialTheme.colorScheme.background)
            .then(
                if (!isFullscreen) {
                    Modifier
                        .statusBarsPadding()
                        .navigationBarsPadding()
                } else {
                    Modifier
                }
            )
    ) {
        playerSurface(
            if (isFullscreen) {
                Modifier.fillMaxSize()
            } else {
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
            }
        )

        if (!isFullscreen) {
            // Dedicated Portrait Control Strip directly under the video (zero HUD cramping/overlap)
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    PlayerUtilityBar(
                        isMuted = isMuted,
                        volumeLevel = volumeLevel,
                        showVolumePanel = showVolumePanel,
                        showSyncPanel = showSyncPanel,
                        syncOffsetMs = audioSyncOffsetMs,
                        scaleLabel = currentScaleMode.second,
                        qualityModeIndex = qualityModeIndex,
                        qualityLabel = currentQualityLabel,
                        videoResolutionLabel = videoResolutionLabel,
                        onToggleVolumePanel = {
                            val next = !showVolumePanel
                            showVolumePanel = next
                            if (next) showSyncPanel = false
                        },
                        onCycleScale = cycleScaleMode,
                        onCycleQuality = cycleQualityMode,
                        onToggleSyncPanel = {
                            val next = !showSyncPanel
                            showSyncPanel = next
                            if (next) showVolumePanel = false
                        },
                        onOpenGuide = { showEpgSheet = true },
                        onOpenChannels = { showChannelDrawer = true },
                        darkOverlayStyle = false,
                        modifier = Modifier.fillMaxWidth()
                    )

                    AnimatedVisibility(
                        visible = showVolumePanel,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Box(modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)) {
                            VolumeSliderCard(
                                volumeLevel = volumeLevel,
                                isMuted = isMuted,
                                maxStreamVolume = maxStreamVolume,
                                onToggleMute = toggleMute,
                                onVolumeChange = applyVolume,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = showSyncPanel,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Box(modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)) {
                            SyncCalibrationCard(
                                syncOffsetMs = audioSyncOffsetMs,
                                liveLatencyMs = liveLatencyMs,
                                autoResyncCount = autoResyncCount,
                                onOffsetChange = onAudioSyncOffsetChange,
                                onResyncNow = resyncLiveEdge,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            // Quick Zapping List & Active EPG Card below the control bar in portrait
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 16.dp)
            ) {
                if (activeChannelEpg?.current != null || activeChannelEpg?.next != null) {
                    Spacer(Modifier.height(10.dp))
                    PlayerNowNextCard(
                        summary = activeChannelEpg,
                        nowMs = nowMs,
                        onOpenFullSchedule = { showEpgSheet = true }
                    )
                }

                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Zapping rapide",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${channelList.size} chaînes",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(10.dp))

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(channelList.take(120), key = { "zap_${it.id}" }) { item ->
                        ChannelListRow(
                            channel = item,
                            isPlaying = item.id == channel?.id,
                            epgSummary = epgNowNextMap[item.id],
                            nowMs = nowMs,
                            onPlayClick = { onSelectChannel(item) },
                            onToggleFavorite = { onToggleFavorite(item) }
                        )
                    }
                }
            }
        }
    }

    if (showChannelDrawer) {
        ModalBottomSheet(onDismissRequest = { showChannelDrawer = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Text(
                    text = "Changer de chaîne",
                    style = MaterialTheme.typography.headlineSmall
                )
                Spacer(Modifier.height(10.dp))
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 20.dp)
                ) {
                    items(channelList.take(120), key = { "drawer_${it.id}" }) { item ->
                        ChannelListRow(
                            channel = item,
                            isPlaying = item.id == channel?.id,
                            epgSummary = epgNowNextMap[item.id],
                            nowMs = nowMs,
                            onPlayClick = {
                                onSelectChannel(item)
                                showChannelDrawer = false
                            },
                            onToggleFavorite = { onToggleFavorite(item) }
                        )
                    }
                }
            }
        }
    }

    if (showEpgSheet) {
        ChannelEpgSheet(
            channel = channel,
            schedule = activeChannelSchedule,
            nowMs = nowMs,
            onRefreshEpg = onRefreshEpg,
            onDismiss = { showEpgSheet = false }
        )
    }

    if (showGeoUnblockSheet) {
        GeoUnblockSheet(
            channel = channel,
            mirrors = availableMirrors,
            activeStreamUrl = activeStreamChannel?.streamUrl,
            networkSettings = networkSettings,
            onSelectMirror = { mirror ->
                activeStreamChannel = mirror
                headerProfileIndex = 0
                triedUrls = emptySet()
                unblockBannerText = "Miroir sélectionné (${mirror.countryFlag})"
                showGeoUnblockSheet = false
            },
            onRetryWithProfile = { profileIdx ->
                headerProfileIndex = profileIdx
                playbackError = null
                retryTrigger++
                showGeoUnblockSheet = false
            },
            onUpdateNetworkSettings = { updated ->
                onNetworkSettingsChange(updated)
                playbackError = null
                triedUrls = emptySet()
                headerProfileIndex = 0
                retryTrigger++
            },
            onOpenVpnSettings = {
                runCatching {
                    context.startActivity(
                        Intent(Settings.ACTION_VPN_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            },
            onDismiss = { showGeoUnblockSheet = false }
        )
    }
}

@kotlin.OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun GeoUnblockSheet(
    channel: ChannelEntity?,
    mirrors: List<ChannelEntity>,
    activeStreamUrl: String?,
    networkSettings: NetworkSettings,
    onSelectMirror: (ChannelEntity) -> Unit,
    onRetryWithProfile: (Int) -> Unit,
    onUpdateNetworkSettings: (NetworkSettings) -> Unit,
    onOpenVpnSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    var proxyMode by remember(networkSettings.proxyMode) { mutableStateOf(networkSettings.proxyMode) }
    var proxyHost by remember(networkSettings.proxyHost) { mutableStateOf(networkSettings.proxyHost) }
    var proxyPort by remember(networkSettings.proxyPort) { mutableStateOf(networkSettings.proxyPort.toString()) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 28.dp)
        ) {
            item {
                Text(
                    text = "Déblocage Géo-restriction",
                    style = MaterialTheme.typography.headlineSmall
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (channel != null) {
                        "Options de contournement pour ${channel.name} (${channel.country}) :"
                    } else {
                        "Options réseau et flux miroirs :"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (mirrors.isNotEmpty()) {
                item {
                    Text(
                        text = "Flux miroirs détectés (${mirrors.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                items(mirrors, key = { "mirror_${it.id}" }) { mirror ->
                    ChannelListRow(
                        channel = mirror,
                        isPlaying = mirror.streamUrl == activeStreamUrl,
                        onPlayClick = { onSelectMirror(mirror) },
                        onToggleFavorite = {}
                    )
                }
            }

            item {
                HorizontalDivider()
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Forcer un profil de requête HTTP",
                    style = MaterialTheme.typography.titleSmall
                )
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = false,
                        onClick = { onRetryWithProfile(1) },
                        label = { Text("Chrome + Referer") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = { onRetryWithProfile(2) },
                        label = { Text("Lecteur VLC") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = { onRetryWithProfile(0) },
                        label = { Text("Source brute") }
                    )
                }
            }

            item {
                HorizontalDivider()
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("DNS anti-blocage (DoH 1.1.1.1)", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Contourne les restrictions DNS locales.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = networkSettings.useSecureDns,
                        onCheckedChange = { onUpdateNetworkSettings(networkSettings.copy(useSecureDns = it)) }
                    )
                }

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Priorité IPv4", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Évite les refus 403/token liés à l'IPv6.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = networkSettings.preferIpv4,
                        onCheckedChange = { onUpdateNetworkSettings(networkSettings.copy(preferIpv4 = it)) }
                    )
                }
            }

            item {
                HorizontalDivider()
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Proxy HTTP / SOCKS5 ou VPN",
                    style = MaterialTheme.typography.titleSmall
                )
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ProxyMode.entries.forEach { option ->
                        FilterChip(
                            selected = proxyMode == option,
                            onClick = { proxyMode = option },
                            label = {
                                Text(
                                    when (option) {
                                        ProxyMode.NONE -> "Sans proxy"
                                        ProxyMode.HTTP -> "HTTP"
                                        ProxyMode.SOCKS -> "SOCKS5"
                                    }
                                )
                            }
                        )
                    }
                }
                if (proxyMode != ProxyMode.NONE) {
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = proxyHost,
                            onValueChange = { proxyHost = it },
                            label = { Text("Hôte / IP") },
                            placeholder = { Text("127.0.0.1") },
                            singleLine = true,
                            modifier = Modifier.weight(2f)
                        )
                        OutlinedTextField(
                            value = proxyPort,
                            onValueChange = { proxyPort = it.filter(Char::isDigit).take(5) },
                            label = { Text("Port") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            val parsedPort = (proxyPort.toIntOrNull() ?: 8080).coerceIn(1, 65535)
                            onUpdateNetworkSettings(
                                networkSettings.copy(
                                    proxyMode = if (proxyMode != ProxyMode.NONE && proxyHost.isBlank()) ProxyMode.NONE else proxyMode,
                                    proxyHost = proxyHost.trim(),
                                    proxyPort = parsedPort
                                )
                            )
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Appliquer & Relancer")
                    }
                    OutlinedButton(
                        onClick = onOpenVpnSettings,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Réglages VPN")
                    }
                }
            }
        }
    }
}

@Composable
private fun VolumeSliderCard(
    volumeLevel: Float,
    isMuted: Boolean,
    maxStreamVolume: Int,
    onToggleMute: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = Color(0xEB0F172A),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
        tonalElevation = 6.dp,
        modifier = modifier.testTag("player_volume_panel")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(
                onClick = onToggleMute,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("player_mute_button")
            ) {
                Icon(
                    imageVector = when {
                        isMuted || volumeLevel <= 0.01f -> Icons.AutoMirrored.Filled.VolumeOff
                        volumeLevel < 0.5f -> Icons.AutoMirrored.Filled.VolumeDown
                        else -> Icons.AutoMirrored.Filled.VolumeUp
                    },
                    contentDescription = if (isMuted) "Activer le son" else "Couper le son",
                    tint = if (isMuted) MaterialTheme.colorScheme.secondary else Color.White
                )
            }

            IconButton(
                onClick = {
                    val stepDelta = (1f / maxStreamVolume.toFloat()).coerceAtLeast(0.08f)
                    val base = if (isMuted) 0f else volumeLevel
                    onVolumeChange(base - stepDelta)
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("player_volume_down_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Remove,
                    contentDescription = "Baisser le volume",
                    tint = Color.White
                )
            }

            Slider(
                value = if (isMuted) 0f else volumeLevel,
                onValueChange = onVolumeChange,
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("player_volume_slider")
            )

            IconButton(
                onClick = {
                    val stepDelta = (1f / maxStreamVolume.toFloat()).coerceAtLeast(0.08f)
                    val base = if (isMuted) 0f else volumeLevel
                    onVolumeChange(base + stepDelta)
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("player_volume_up_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = "Augmenter le volume",
                    tint = Color.White
                )
            }

            Text(
                text = "${if (isMuted) 0 else (volumeLevel * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(end = 8.dp)
            )
        }
    }
}

@Composable
private fun SyncCalibrationCard(
    syncOffsetMs: Int,
    liveLatencyMs: Long?,
    autoResyncCount: Int,
    onOffsetChange: (Int) -> Unit,
    onResyncNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val directionLabel = when {
        syncOffsetMs > 0 -> "+$syncOffsetMs ms • Son retardé"
        syncOffsetMs < 0 -> "$syncOffsetMs ms • Image retardée"
        else -> "0 ms • Synchro 1.0x"
    }
    val liveTag = liveLatencyMs?.let { latency ->
        String.format(Locale.FRANCE, "Flux %.1fs", latency / 1000f)
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = Color(0xEB0F172A),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
        tonalElevation = 6.dp,
        modifier = modifier.testTag("player_sync_panel")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Calibrage Son / Image",
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (liveTag != null) {
                        Text(
                            text = liveTag,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF94A3B8)
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = if (syncOffsetMs != 0) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                        } else {
                            Color.White.copy(alpha = 0.10f)
                        }
                    ) {
                        Text(
                            text = directionLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (syncOffsetMs != 0) MaterialTheme.colorScheme.primary else Color.White,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    onClick = { onOffsetChange((syncOffsetMs - 25).coerceIn(-500, 500)) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("player_sync_minus_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Remove,
                        contentDescription = "Réduire décalage de 25 ms",
                        tint = Color.White
                    )
                }

                Slider(
                    value = syncOffsetMs.toFloat(),
                    onValueChange = { raw ->
                        val snapped = ((raw / 25f).roundToInt() * 25).coerceIn(-500, 500)
                        if (snapped != syncOffsetMs) {
                            onOffsetChange(snapped)
                        }
                    },
                    valueRange = -500f..500f,
                    steps = 39,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("player_sync_slider")
                )

                IconButton(
                    onClick = { onOffsetChange((syncOffsetMs + 25).coerceIn(-500, 500)) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("player_sync_plus_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "Augmenter décalage de 25 ms",
                        tint = Color.White
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "← Son en retard",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFCBD5E1),
                    maxLines = 1,
                    softWrap = false
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (syncOffsetMs != 0) {
                        Surface(
                            onClick = { onOffsetChange(0) },
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.14f),
                            modifier = Modifier.testTag("player_sync_reset_button")
                        ) {
                            Text(
                                text = "0 ms",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    Surface(
                        onClick = onResyncNow,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.24f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)),
                        modifier = Modifier.testTag("player_sync_resync_now_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Sync,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (autoResyncCount > 0) "Recaler ($autoResyncCount)" else "Recaler direct",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                Text(
                    text = "Son en avance →",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFCBD5E1),
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun PlayerUtilityBar(
    isMuted: Boolean,
    volumeLevel: Float,
    showVolumePanel: Boolean,
    showSyncPanel: Boolean,
    syncOffsetMs: Int,
    scaleLabel: String,
    qualityModeIndex: Int,
    qualityLabel: String,
    videoResolutionLabel: String?,
    onToggleVolumePanel: () -> Unit,
    onCycleScale: () -> Unit,
    onCycleQuality: () -> Unit,
    onToggleSyncPanel: () -> Unit,
    onOpenGuide: () -> Unit,
    onOpenChannels: () -> Unit,
    modifier: Modifier = Modifier,
    darkOverlayStyle: Boolean = true
) {
    val pillBackground = if (darkOverlayStyle) {
        Color(0x66000000)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val pillContentColor = if (darkOverlayStyle) {
        Color.White
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = onToggleVolumePanel,
                shape = CircleShape,
                color = if (showVolumePanel) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                } else {
                    pillBackground
                },
                border = if (showVolumePanel) {
                    BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                } else {
                    null
                },
                modifier = Modifier.testTag("player_volume_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = when {
                            isMuted || volumeLevel <= 0.01f -> Icons.AutoMirrored.Filled.VolumeOff
                            volumeLevel < 0.5f -> Icons.AutoMirrored.Filled.VolumeDown
                            else -> Icons.AutoMirrored.Filled.VolumeUp
                        },
                        contentDescription = "Volume",
                        tint = if (isMuted) MaterialTheme.colorScheme.secondary else pillContentColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (isMuted || volumeLevel <= 0.01f) {
                            "Muet"
                        } else {
                            "Vol • ${(volumeLevel * 100).roundToInt()}%"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = pillContentColor,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Surface(
                onClick = onCycleScale,
                shape = CircleShape,
                color = pillBackground,
                modifier = Modifier.testTag("player_aspect_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AspectRatio,
                        contentDescription = "Format d'image",
                        tint = pillContentColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = scaleLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = pillContentColor,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Surface(
                onClick = onCycleQuality,
                shape = CircleShape,
                color = pillBackground,
                modifier = Modifier.testTag("player_quality_button")
            ) {
                val compactQuality = when (qualityModeIndex) {
                    0 -> "Auto"
                    1 -> "Max"
                    else -> "Éco"
                }
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.HighQuality,
                        contentDescription = "Qualité vidéo",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (videoResolutionLabel != null) {
                            "$compactQuality • $videoResolutionLabel"
                        } else {
                            qualityLabel
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = pillContentColor,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Surface(
                onClick = onToggleSyncPanel,
                shape = CircleShape,
                color = if (showSyncPanel || syncOffsetMs != 0) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                } else {
                    pillBackground
                },
                border = if (showSyncPanel || syncOffsetMs != 0) {
                    BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                } else {
                    null
                },
                modifier = Modifier.testTag("player_resync_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Sync,
                        contentDescription = "Synchronisation son et image",
                        tint = if (showSyncPanel || syncOffsetMs != 0) MaterialTheme.colorScheme.primary else pillContentColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = when {
                            syncOffsetMs > 0 -> "Synchro +${syncOffsetMs}ms"
                            syncOffsetMs < 0 -> "Synchro ${syncOffsetMs}ms"
                            else -> "Synchro"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = pillContentColor,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        Surface(
            onClick = onOpenGuide,
            shape = CircleShape,
            color = pillBackground,
            modifier = Modifier.testTag("player_epg_guide_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.EventNote,
                    contentDescription = "Guide TV",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Guide",
                    style = MaterialTheme.typography.labelMedium,
                    color = pillContentColor,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        Surface(
            onClick = onOpenChannels,
            shape = CircleShape,
            color = pillBackground,
            modifier = Modifier.testTag("player_zap_drawer_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                    contentDescription = null,
                    tint = pillContentColor,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Chaînes",
                    style = MaterialTheme.typography.labelMedium,
                    color = pillContentColor,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun PlayerNowNextCard(
    summary: ChannelEpgSummary,
    nowMs: Long,
    onOpenFullSchedule: () -> Unit
) {
    Card(
        onClick = onOpenFullSchedule,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("player_epg_now_next_card")
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (summary.current != null) "EN CE MOMENT" else "À SUIVRE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Voir la grille →",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            summary.current?.let { current ->
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = current.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${formatEpgTime(current.startTimeMs)}–${formatEpgTime(current.stopTimeMs)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(5.dp))
                LinearProgressIndicator(
                    progress = { summary.progressFraction(nowMs) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(50)),
                    trackColor = MaterialTheme.colorScheme.outlineVariant
                )
            }

            summary.next?.let { next ->
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "À suivre (${formatEpgTime(next.startTimeMs)}) : ${next.title}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChannelEpgSheet(
    channel: ChannelEntity?,
    schedule: List<EpgProgramEntity>,
    nowMs: Long,
    onRefreshEpg: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (channel != null) {
                        ChannelLogoBadge(channel = channel, size = 36.dp, cornerRadius = 8.dp)
                    }
                    Column {
                        Text(
                            text = "Programme TV",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        if (channel != null) {
                            Text(
                                text = "${channel.name} • ${channel.country}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                TextButton(
                    onClick = onRefreshEpg,
                    modifier = Modifier.testTag("epg_sheet_refresh_button")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Actualiser")
                }
            }

            Spacer(Modifier.height(10.dp))

            if (schedule.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Filled.EventNote,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(36.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Aucun programme EPG trouvé pour cette chaîne",
                        style = MaterialTheme.typography.titleSmall,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Ajoutez ou actualisez un guide XMLTV compatible dans l'onglet Sources.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(schedule, key = { it.id }) { prog ->
                        val isLive = prog.startTimeMs <= nowMs && prog.stopTimeMs > nowMs
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (isLive) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainer
                                }
                            ),
                            border = BorderStroke(
                                width = if (isLive) 1.5.dp else 1.dp,
                                color = if (isLive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${formatEpgTime(prog.startTimeMs)} – ${formatEpgTime(prog.stopTimeMs)}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (isLive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (!prog.category.isNullOrBlank()) {
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = MaterialTheme.colorScheme.surfaceContainerHigh
                                            ) {
                                                Text(
                                                    text = prog.category,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        if (isLive) {
                                            LivePulseBadge(label = "EN DIRECT")
                                        }
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = prog.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (!prog.subtitle.isNullOrBlank()) {
                                    Text(
                                        text = prog.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (isLive) {
                                    val duration = (prog.stopTimeMs - prog.startTimeMs).coerceAtLeast(1L)
                                    val frac = ((nowMs - prog.startTimeMs).toFloat() / duration.toFloat()).coerceIn(0f, 1f)
                                    Spacer(Modifier.height(6.dp))
                                    LinearProgressIndicator(
                                        progress = { frac },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.dp)
                                            .clip(RoundedCornerShape(50))
                                    )
                                }
                                if (!prog.description.isNullOrBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = prog.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
