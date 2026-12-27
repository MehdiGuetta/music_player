package com.example.ui.screens

import kotlinx.coroutines.flow.first
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.core.Spring
import com.example.ui.Motion
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.runtime.snapshotFlow
import com.example.ui.rememberSheetProgress
import com.example.ui.sheetSurface
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Lyrics
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.TimerOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.RepeatModeOption
import com.example.data.model.Song
import com.example.data.remote.LrcLibTrackDto
import com.example.playback.PlaybackPositionState
import com.example.playback.PlaybackUiState
import com.example.ui.LyricsSearchState
import com.example.ui.LyricsUiState
import com.example.ui.components.AlbumArtwork
import com.example.ui.components.AudioSettingsSheet
import com.example.ui.components.EditLyricsSheet
import com.example.ui.components.FullScreenLyrics
import com.example.ui.components.LyricsToolsSheet
import com.example.ui.components.LyricsPreviewCard
import com.example.ui.components.QueueBottomSheet
import com.example.ui.components.SaveQueueDialog
import com.example.ui.components.UpNextCard
import com.example.ui.components.ClipShareSheet
import com.example.data.model.LrcParser
import com.example.ui.components.SongDetailsDialog
import com.example.ui.components.SongMenuActions
import com.example.ui.components.SongMenuSheet
import com.example.ui.components.SpeedPitchSheet
import com.example.ui.components.formatDuration
import com.example.ui.components.formatSleepTimerRemaining
import com.example.ui.components.glassCircle
import com.example.ui.components.rememberArtworkColor
import com.example.ui.theme.TimecodeTextStyle
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun NowPlayingScreen(
    playbackState: PlaybackUiState,
    positionStateFlow: StateFlow<PlaybackPositionState>,
    lyricsState: LyricsUiState,
    isFavorite: Boolean,
    equalizerEnabled: Boolean,
    onCollapse: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onSelectSleepTimer: (Int?) -> Unit,
    onPlaybackSpeedChange: (Float) -> Unit,
    onOpenEqualizer: () -> Unit,
    onJumpToQueueIndex: (Int) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    onRemoveQueueItem: (Int) -> Unit,
    modifier: Modifier = Modifier,
    /** 0..1 while the screen opens/closes (from its AnimatedVisibility), for the card look. */
    sheetProgress: () -> Float = { 1f },
    /** 0..1 as the card is dragged down, so the dim layer behind can lighten. */
    onDragProgress: (Float) -> Unit = {},
    fadeSeconds: Int = 0,
    normalizeVolume: Boolean = false,
    onFadeSecondsChange: (Int) -> Unit = {},
    onNormalizeVolumeChange: (Boolean) -> Unit = {},
    lyricsOffsetMs: Long = 0L,
    onLyricsOffsetChange: (Long) -> Unit = {},
    lyricsSearchState: LyricsSearchState = LyricsSearchState(),
    onSearchLyrics: (String) -> Unit = {},
    onChooseLyrics: (LrcLibTrackDto) -> Unit = {},
    onEditSongInfo: ((Song) -> Unit)? = null,
    onSkipToPreviousTrack: () -> Unit = onSkipPrevious,
    onPitchChange: (Float) -> Unit = {},
    onSaveQueue: ((String) -> Unit)? = null,
    onClearQueue: (() -> Unit)? = null,
    onClearUpcoming: (() -> Unit)? = null,
    onGoToAlbum: ((Song) -> Unit)? = null,
    onGoToArtist: ((Song) -> Unit)? = null,
    onGoToAlbumArtist: ((Song) -> Unit)? = null,
    onGoToFolder: ((Song) -> Unit)? = null,
    onSaveLyrics: ((songId: String, text: String) -> Unit)? = null,
    onLoadLyricsText: ((songId: String, onLoaded: (String) -> Unit) -> Unit)? = null,
    onDeleteSong: ((Song) -> Unit)? = null,
    sleepTimerRemainingFlow: StateFlow<Long?>? = null,
    openLyricsRequestCount: Int = 0,
) {
    val song = playbackState.currentSong ?: return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showLyrics by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(openLyricsRequestCount) {
        if (openLyricsRequestCount > 0) {
            showLyrics = true
        }
    }
    var showMenu by remember { mutableStateOf(false) }
    var showSleepTimerSheet by remember { mutableStateOf(false) }
    var showSpeedSheet by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showAudioSheet by remember { mutableStateOf(false) }
    var showLyricsTools by remember { mutableStateOf(false) }
    var showSaveQueue by remember { mutableStateOf(false) }
    var showClipShare by remember { mutableStateOf(false) }
    var showDetails by remember { mutableStateOf(false) }
    var editLyricsText by remember { mutableStateOf<String?>(null) }

    BackHandler {
        if (showLyrics) showLyrics = false else onCollapse()
    }

    // Background tinted with the main color of the cover art
    val artworkColor = rememberArtworkColor(song)
    // Read only while drawing: animating it must not rebuild the whole player on every frame
    val tint = animateColorAsState(
        targetValue = artworkColor?.copy(alpha = 0.6f) ?: Color.Transparent,
        animationSpec = tween(durationMillis = 600),
        label = "now_playing_artwork_tint",
    )
    val audioTechSpec = rememberAudioTechSpec(song)
    val latestOnCollapse by rememberUpdatedState(onCollapse)

    // Lyrics preview and "next in queue" sit below the fold: they are built once the opening
    // animation is over, so opening the player stays smooth
    var showBelowFold by remember {
        mutableStateOf(Snapshot.withoutReadObservation { sheetProgress() } >= 0.999f)
    }
    val latestSheetProgress by rememberUpdatedState(sheetProgress)
    LaunchedEffect(Unit) {
        if (!showBelowFold) {
            snapshotFlow { latestSheetProgress() >= 0.999f }.first { it }
            showBelowFold = true
        }
    }
    val pageScroll = rememberScrollState()
    // Set while the lyrics screen is open; when it fully covers the player, the player is not drawn
    val lyricsSheet = remember { mutableStateOf<State<Float>?>(null) }
    val lyricsDrag = remember { mutableFloatStateOf(0f) }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val screenHeightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)

        // ---- Swipe down to close: the whole card slides down like Oto Music ----
        var dismissOffset by remember { mutableFloatStateOf(0f) }
        // Swipe up on the card opens the lyrics
        var openLyricsPull by remember { mutableFloatStateOf(0f) }
        val openLyricsThresholdPx = with(LocalDensity.current) { 90.dp.toPx() }
        val cornerPx = with(LocalDensity.current) { 28.dp.toPx() }
        val latestOnDragProgress by rememberUpdatedState(onDragProgress)
        LaunchedEffect(screenHeightPx) {
            snapshotFlow { (dismissOffset / screenHeightPx).coerceIn(0f, 1f) }
                .collect { latestOnDragProgress(it) }
        }
        // Safety net: if the card ends up fully pulled down, always close (never leave an
        // invisible Now Playing over the app)
        LaunchedEffect(screenHeightPx) {
            snapshotFlow { dismissOffset >= screenHeightPx * 0.985f }
                .collect { offScreen -> if (offScreen) latestOnCollapse() }
        }

        val dismissConnection = remember(screenHeightPx) {
            object : NestedScrollConnection {
                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    // Changing direction during a swipe-up cancels the lyrics pull first
                    if (available.y > 0f && openLyricsPull > 0f) {
                        val consumed = minOf(available.y, openLyricsPull)
                        openLyricsPull -= consumed
                        return Offset(0f, consumed)
                    }
                    // Dragging back up while the card is pulled down moves the card first
                    if (available.y < 0f && dismissOffset > 0f) {
                        val consumed = maxOf(available.y, -dismissOffset)
                        dismissOffset += consumed
                        return Offset(0f, consumed)
                    }
                    return Offset.Zero
                }

                override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                    if (available.y > 0f && source == NestedScrollSource.UserInput) {
                        dismissOffset += available.y
                        return Offset(0f, available.y)
                    }
                    // Swiping up with nothing left to scroll: pull towards the lyrics
                    if (available.y < 0f && source == NestedScrollSource.UserInput && !showLyrics) {
                        openLyricsPull += -available.y
                        return Offset(0f, available.y)
                    }
                    return Offset.Zero
                }

                override suspend fun onPreFling(available: Velocity): Velocity {
                    if (openLyricsPull > 0f) {
                        val open = openLyricsPull > openLyricsThresholdPx || available.y < -1400f
                        openLyricsPull = 0f
                        if (open && !showLyrics) showLyrics = true
                        return available
                    }
                    if (dismissOffset <= 0f) return Velocity.Zero
                    val shouldClose = dismissOffset > screenHeightPx * 0.22f || available.y > 1600f
                    val target = if (shouldClose) screenHeightPx else 0f
                    var finished = false
                    try {
                        // Continue with the finger's speed, then settle without bouncing
                        animate(
                            initialValue = dismissOffset,
                            targetValue = target,
                            initialVelocity = available.y,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = if (shouldClose) Spring.StiffnessMedium else Spring.StiffnessMediumLow,
                            ),
                        ) { value, _ -> dismissOffset = value }
                        finished = true
                    } finally {
                        // Even if the animation is interrupted, finish what the swipe decided:
                        // close, or put the card back (it used to get stuck half-way)
                        if (shouldClose) {
                            latestOnCollapse()
                        } else if (!finished) {
                            dismissOffset = 0f
                        }
                    }
                    return available
                }
            }
        }

        // The dim layer behind the card now lives in ResonanceApp, where it fades in and out
        // with this screen (it could stay stuck dark over the app before)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset { IntOffset(0, dismissOffset.roundToInt()) }
                .sheetSurface(
                    progress = sheetProgress,
                    // Never larger than the drag, so the bottom corners stay off screen
                    dragCornerPx = { dismissOffset.coerceIn(0f, cornerPx) },
                )
                .background(MaterialTheme.colorScheme.background)
                .drawBehind { drawRect(Brush.verticalGradient(listOf(tint.value, Color.Transparent))) }
                .nestedScroll(dismissConnection)
                .testTag("now_playing_card"),
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        val covered = (lyricsSheet.value?.value ?: 0f) >= 1f && lyricsDrag.floatValue <= 0f
                        if (!covered) drawContent()
                    }
                    .windowInsetsPadding(WindowInsets.safeDrawing),
            ) {
                val artworkSize = minOf(maxWidth - 64.dp, (maxHeight - 410.dp).coerceAtLeast(210.dp))
                val minContentHeight = maxHeight

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = minContentHeight)
                        .verticalScroll(pageScroll)
                        .padding(top = 6.dp, bottom = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // Subtle swipe-down handle pill
                    Box(
                        modifier = Modifier
                            .padding(bottom = 6.dp)
                            .width(38.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)),
                    )

                    // Top bar: close, "Playing from" album, menu
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = onCollapse,
                            modifier = Modifier
                                .size(48.dp)
                                .glassCircle()
                                .testTag("now_playing_collapse_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Collapse Now Playing",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "PLAYING FROM",
                                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.5.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = song.album,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(
                            onClick = { showMenu = true },
                            modifier = Modifier
                                .size(48.dp)
                                .glassCircle()
                                .testTag("now_playing_menu_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "More options",
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.weight(1f))
                    Spacer(modifier = Modifier.height(14.dp))

                    // Square artwork carousel: swipe left/right to the real next/previous song (respects repeat & shuffle)
                    ArtworkCarousel(
                        current = song,
                        queueIndex = playbackState.currentQueueIndex,
                        previous = playbackState.previousSong,
                        next = playbackState.nextSong,
                        artworkSize = artworkSize,
                        onSwipeToNext = onSkipNext,
                        onSwipeToPrevious = onSkipToPreviousTrack,
                    )

                    Spacer(modifier = Modifier.weight(1f))
                    Spacer(modifier = Modifier.height(22.dp))

                    // Title + artist + favorite
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = song.title,
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                modifier = Modifier
                                    .basicMarquee()
                                    .testTag("now_playing_title"),
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = song.artist,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.clickable(enabled = onGoToArtist != null) {
                                    onGoToArtist?.invoke(song)
                                },
                            )
                        }
                        IconButton(
                            onClick = onToggleFavorite,
                            modifier = Modifier.testTag("now_playing_favorite_button"),
                        ) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = if (isFavorite) "Remove from favorites" else "Add to favorites",
                                tint = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp),
                    ) {
                        NowPlayingSeekSection(
                            positionStateFlow = positionStateFlow,
                            onSeekTo = onSeekTo,
                        )
                    }

                    if (audioTechSpec != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = audioTechSpec,
                            style = TimecodeTextStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("now_playing_audio_spec"),
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Controls: shuffle, previous, play/pause, next, repeat
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        IconButton(
                            onClick = onToggleShuffle,
                            modifier = Modifier.testTag("now_playing_shuffle_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shuffle,
                                contentDescription = if (playbackState.shuffleEnabled) "Shuffle on" else "Shuffle off",
                                tint = if (playbackState.shuffleEnabled) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        IconButton(
                            onClick = onSkipPrevious,
                            modifier = Modifier
                                .size(58.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .testTag("now_playing_previous_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipPrevious,
                                contentDescription = "Previous track",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(30.dp),
                            )
                        }
                        IconButton(
                            onClick = onTogglePlayPause,
                            modifier = Modifier
                                .size(78.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .testTag("now_playing_play_pause_button"),
                        ) {
                            Icon(
                                imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (playbackState.isPlaying) "Pause" else "Play",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(42.dp),
                            )
                        }
                        IconButton(
                            onClick = onSkipNext,
                            modifier = Modifier
                                .size(58.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .testTag("now_playing_next_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = "Next track",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(30.dp),
                            )
                        }
                        IconButton(
                            onClick = onCycleRepeat,
                            modifier = Modifier.testTag("now_playing_repeat_button"),
                        ) {
                            Icon(
                                imageVector = if (playbackState.repeatMode == RepeatModeOption.ONE) {
                                    Icons.Rounded.RepeatOne
                                } else {
                                    Icons.Rounded.Repeat
                                },
                                contentDescription = "Repeat mode: ${playbackState.repeatMode.name}",
                                tint = if (playbackState.repeatMode != RepeatModeOption.OFF) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    // Action row: lyrics, sleep timer, speed, queue, more
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ActionIcon(
                            icon = if (showLyrics) Icons.Filled.Lyrics else Icons.Outlined.Lyrics,
                            description = "Lyrics",
                            active = lyricsState.hasLyrics,
                            testTag = "now_playing_lyrics_action",
                        ) { showLyrics = true }
                        ActionIcon(
                            icon = Icons.Outlined.Bedtime,
                            description = "Sleep timer",
                            active = playbackState.sleepTimerRemainingMs != null,
                            testTag = "now_playing_sleep_action",
                        ) { showSleepTimerSheet = true }
                        ActionIcon(
                            icon = Icons.Rounded.Speed,
                            description = "Speed & pitch",
                            active = playbackState.playbackSpeed != 1f || playbackState.playbackPitch != 1f,
                            testTag = "now_playing_speed_action",
                        ) { showSpeedSheet = true }
                        ActionIcon(
                            icon = Icons.AutoMirrored.Rounded.QueueMusic,
                            description = "Queue",
                            active = false,
                            testTag = "now_playing_queue_button",
                        ) { showQueueSheet = true }
                        ActionIcon(
                            icon = Icons.Rounded.MoreHoriz,
                            description = "More",
                            active = false,
                            testTag = "now_playing_more_action",
                        ) { showMenu = true }
                    }

                    // Scroll down for a live lyrics preview (like Spotify)
                    Spacer(modifier = Modifier.height(30.dp))
                    if (showBelowFold) {
                        LyricsPreviewCard(
                            lyricsState = lyricsState,
                            positionStateFlow = positionStateFlow,
                            coverColor = artworkColor,
                            onShowLyrics = { showLyrics = true },
                            onFindLyrics = { showLyricsTools = true },
                            // No gliding while nobody can see it
                            animateFollow = { !showLyrics && pageScroll.value > 0 },
                            lyricsOffsetMs = lyricsOffsetMs,
                            onEditLyrics = if (onSaveLyrics != null) {
                                {
                                    if (onLoadLyricsText != null) {
                                        onLoadLyricsText(song.id) { text -> editLyricsText = text }
                                    } else {
                                        editLyricsText = ""
                                    }
                                }
                            } else {
                                null
                            },
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                        // What plays next, with a shortcut to the full queue
                        Spacer(modifier = Modifier.height(14.dp))
                        UpNextCard(
                            queueItems = playbackState.queueItems,
                            upNextIndices = playbackState.upNextIndices,
                            onOpenQueue = { showQueueSheet = true },
                            onJumpToIndex = onJumpToQueueIndex,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    } else {
                        // Same room as the cards, so nothing above moves when they appear
                        Spacer(modifier = Modifier.height(420.dp))
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }

            // Grand Spotify-style Full-screen lyrics slide up over the player
            AnimatedVisibility(
                visible = showLyrics,
                enter = Motion.sheetEnter,
                exit = Motion.sheetExit,
            ) {
                val lyricsSheetProgress = rememberSheetProgress()
                DisposableEffect(lyricsSheetProgress) {
                    lyricsDrag.floatValue = 0f
                    lyricsSheet.value = lyricsSheetProgress
                    onDispose { lyricsSheet.value = null }
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .sheetSurface(progress = { lyricsSheetProgress.value }),
                ) {
                    FullScreenLyrics(
                        song = song,
                        lyricsState = lyricsState,
                        positionStateFlow = positionStateFlow,
                        isPlaying = playbackState.isPlaying,
                        isFavorite = isFavorite,
                        backgroundColor = artworkColor,
                        onSeekTo = onSeekTo,
                        onTogglePlayPause = onTogglePlayPause,
                        onSkipNext = onSkipNext,
                        onSkipPrevious = onSkipPrevious,
                        onToggleFavorite = onToggleFavorite,
                        onClose = { showLyrics = false },
                        onDragOffset = { lyricsDrag.floatValue = it },
                        onOpenLyricsTools = { showLyricsTools = true },
                        lyricsOffsetMs = lyricsOffsetMs,
                        onEditLyrics = if (onSaveLyrics != null) {
                            {
                                if (onLoadLyricsText != null) {
                                    onLoadLyricsText(song.id) { text -> editLyricsText = text }
                                } else {
                                    editLyricsText = ""
                                }
                            }
                        } else {
                            null
                        },
                    )
                }
            }
        }
    }

    if (showMenu) {
        SongMenuSheet(
            song = song,
            actions = SongMenuActions(
                isFavorite = isFavorite,
                onToggleFavorite = onToggleFavorite,
                onEqualizer = onOpenEqualizer,
                onSpeedAndPitch = { showSpeedSheet = true },
                onAudioSettings = { showAudioSheet = true },
                onSaveQueue = onSaveQueue?.let { { showSaveQueue = true } },
                onClearQueue = onClearQueue,
                onGoToAlbum = onGoToAlbum?.let { { it(song) } },
                onGoToArtist = onGoToArtist?.let { { it(song) } },
                onGoToAlbumArtist = onGoToAlbumArtist?.let { { it(song) } },
                onGoToFolder = onGoToFolder?.let { { it(song) } },
                onAddToPlaylist = { onAddToPlaylist(song) },
                onTagEditor = onEditSongInfo?.let { { it(song) } },
                onEditLyrics = if (onSaveLyrics != null) {
                    {
                        if (onLoadLyricsText != null) {
                            onLoadLyricsText(song.id) { text -> editLyricsText = text }
                        } else {
                            editLyricsText = ""
                        }
                    }
                } else {
                    null
                },
                onLyricsTools = { showLyricsTools = true },
                onDetails = { showDetails = true },
                onShare = {
                    val send = if (song.isSample) {
                        Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, "Listening to ${song.title} by ${song.artist} — ${song.album}")
                        }
                    } else {
                        Intent(Intent.ACTION_SEND).apply {
                            type = "audio/*"
                            putExtra(Intent.EXTRA_STREAM, song.uri)
                            putExtra(Intent.EXTRA_TEXT, "${song.title} — ${song.artist}")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                    }
                    runCatching { context.startActivity(Intent.createChooser(send, "Share song")) }
                },
                onShareClip = { showClipShare = true },
                onDelete = onDeleteSong?.takeIf { !song.isSample }?.let { { it(song) } },
            ),
            onDismiss = { showMenu = false },
        )
    }

    if (showClipShare) {
        ClipShareSheet(
            song = song,
            durationMs = positionStateFlow.value.durationMs.takeIf { it > 0L } ?: song.durationMs,
            // Start from what is playing right now
            startHintMs = positionStateFlow.value.currentPositionMs,
            coverColor = artworkColor,
            lyricLineAt = { ms ->
                val lines = lyricsState.syncedLines
                LrcParser.findActiveLineIndex(lines, ms + 400L).takeIf { it >= 0 }?.let { lines[it].text }
            },
            onPauseMain = { if (playbackState.isPlaying) onTogglePlayPause() },
            syncedLines = lyricsState.syncedLines,
            plainLines = lyricsState.plainLines,
            onDismiss = { showClipShare = false },
        )
    }

    if (showSleepTimerSheet) {
        LiveSleepTimerSheet(
            selectedMinutes = playbackState.sleepTimerSelectedMinutes,
            fallbackRemainingMs = playbackState.sleepTimerRemainingMs,
            remainingFlow = sleepTimerRemainingFlow,
            onDismiss = { showSleepTimerSheet = false },
            onSelectMinutes = { minutes ->
                onSelectSleepTimer(minutes)
                showSleepTimerSheet = false
            },
        )
    }

    if (showSpeedSheet) {
        SpeedPitchSheet(
            speed = playbackState.playbackSpeed,
            pitch = playbackState.playbackPitch,
            onSpeedChange = onPlaybackSpeedChange,
            onPitchChange = onPitchChange,
            onDismiss = { showSpeedSheet = false },
        )
    }

    if (showAudioSheet) {
        AudioSettingsSheet(
            fadeSeconds = fadeSeconds,
            normalizeVolume = normalizeVolume,
            onFadeSecondsChange = onFadeSecondsChange,
            onNormalizeVolumeChange = onNormalizeVolumeChange,
            onDismiss = { showAudioSheet = false },
        )
    }

    if (showLyricsTools) {
        LyricsToolsSheet(
            song = song,
            offsetMs = lyricsOffsetMs,
            searchState = lyricsSearchState,
            onOffsetChange = onLyricsOffsetChange,
            onSearch = onSearchLyrics,
            onChoose = onChooseLyrics,
            onDismiss = { showLyricsTools = false },
            currentLyricsState = lyricsState,
            positionStateFlow = positionStateFlow,
        )
    }

    if (showSaveQueue && onSaveQueue != null) {
        SaveQueueDialog(
            songCount = playbackState.queue.size,
            onSave = onSaveQueue,
            onDismiss = { showSaveQueue = false },
        )
    }

    if (showDetails) {
        SongDetailsDialog(song = song, onDismiss = { showDetails = false })
    }

    editLyricsText?.let { initial ->
        EditLyricsSheet(
            song = song,
            initialText = initial,
            onSave = { text -> onSaveLyrics?.invoke(song.id, text) },
            onDismiss = { editLyricsText = null },
            currentPositionMs = { positionStateFlow.value.currentPositionMs },
        )
    }

    if (showQueueSheet) {
        QueueBottomSheet(
            queueItems = playbackState.queueItems,
            currentQueueIndex = playbackState.currentQueueIndex,
            isPlaying = playbackState.isPlaying,
            onDismiss = { showQueueSheet = false },
            onJumpToIndex = onJumpToQueueIndex,
            onMoveItem = onMoveQueueItem,
            onRemoveItem = onRemoveQueueItem,
            upNextIndices = playbackState.upNextIndices,
            shuffleEnabled = playbackState.shuffleEnabled,
            repeatMode = playbackState.repeatMode,
            onToggleShuffle = onToggleShuffle,
            onCycleRepeat = onCycleRepeat,
            onClearUpcoming = onClearUpcoming,
            onSaveQueue = onSaveQueue?.let { { showSaveQueue = true } },
        )
    }
}

/** Reads the per-second countdown only here, so ticking does not redraw the player. */
@Composable
private fun LiveSleepTimerSheet(
    selectedMinutes: Int?,
    fallbackRemainingMs: Long?,
    remainingFlow: StateFlow<Long?>?,
    onDismiss: () -> Unit,
    onSelectMinutes: (Int?) -> Unit,
) {
    val live = remainingFlow?.collectAsStateWithLifecycle()
    SleepTimerBottomSheet(
        selectedMinutes = selectedMinutes,
        remainingMs = if (live != null) live.value else fallbackRemainingMs,
        onDismiss = onDismiss,
        onSelectMinutes = onSelectMinutes,
    )
}

@Composable
private fun ActionIcon(
    icon: ImageVector,
    description: String,
    active: Boolean,
    testTag: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.testTag(testTag),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = when {
                !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                active -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.size(24.dp),
        )
    }
}

/**
 * Square cover with subtle peeking previous/next covers on the sides. Dragging horizontally
 * changes tracks strictly following active Repeat and Shuffle settings; lyrics are hidden
 * beneath the cover for a clean, modern Oto-style layout.
 */
@Composable
private fun ArtworkCarousel(
    current: Song,
    queueIndex: Int,
    previous: Song?,
    next: Song?,
    artworkSize: Dp,
    onSwipeToNext: () -> Unit,
    onSwipeToPrevious: () -> Unit,
) {
    val density = LocalDensity.current
    val gap = 14.dp
    val pagePx = with(density) { (artworkSize + gap).toPx() }
    val thresholdPx = with(density) { 68.dp.toPx() }
    val offsetX = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val latestPrevious by rememberUpdatedState(previous)
    val latestNext by rememberUpdatedState(next)
    val latestOnNext by rememberUpdatedState(onSwipeToNext)
    val latestOnPrevious by rememberUpdatedState(onSwipeToPrevious)

    // When the song or queue position changes, recentre cleanly
    LaunchedEffect(current.id, queueIndex) { offsetX.snapTo(0f) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(artworkSize)
            .pointerInput(pagePx) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        scope.launch {
                            val value = offsetX.value
                            when {
                                value < -thresholdPx && latestNext != null -> {
                                    offsetX.animateTo(-pagePx, tween(200))
                                    latestOnNext()
                                    delay(180)
                                    if (offsetX.value != 0f) offsetX.snapTo(0f)
                                }
                                value > thresholdPx && latestPrevious != null -> {
                                    offsetX.animateTo(pagePx, tween(200))
                                    latestOnPrevious()
                                    delay(180)
                                    if (offsetX.value != 0f) offsetX.snapTo(0f)
                                }
                                else -> offsetX.animateTo(0f, spring(dampingRatio = 0.82f))
                            }
                        }
                    },
                    onDragCancel = { scope.launch { offsetX.animateTo(0f) } },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        scope.launch {
                            val nextOffset = offsetX.value + dragAmount
                            // Soft rubber-band resistance when there is no track on that side (e.g. Repeat OFF)
                            val resistance = when {
                                nextOffset < 0f && latestNext == null -> 0.25f
                                nextOffset > 0f && latestPrevious == null -> 0.25f
                                else -> 1f
                            }
                            offsetX.snapTo(offsetX.value + dragAmount * resistance)
                        }
                    },
                )
            }
            .testTag("now_playing_artwork_carousel"),
        contentAlignment = Alignment.Center,
    ) {
        previous?.let { song ->
            CarouselCover(song, artworkSize, offsetPx = { offsetX.value - pagePx })
        }
        next?.let { song ->
            CarouselCover(song, artworkSize, offsetPx = { offsetX.value + pagePx })
        }
        CarouselCover(
            song = current,
            size = artworkSize,
            offsetPx = { offsetX.value },
            modifier = Modifier.testTag("now_playing_cover_art"),
        )
    }
}

@Composable
private fun CarouselCover(
    song: Song,
    size: Dp,
    offsetPx: () -> Float,
    modifier: Modifier = Modifier,
) {
    val coverShape = RoundedCornerShape(18.dp)
    AlbumArtwork(
        song = song,
        modifier = modifier
            .size(size)
            .aspectRatio(1f)
            .graphicsLayer { translationX = offsetPx() }
            .shadow(elevation = 18.dp, shape = coverShape, clip = false),
        shape = coverShape,
        iconSize = 72.dp,
        artworkSize = size,
        crossfade = false,
    )
}

@Composable
private fun rememberAudioTechSpec(song: Song): String? {
    val context = LocalContext.current
    var spec by remember(song.id) { mutableStateOf<String?>(null) }
    LaunchedEffect(song.id) {
        spec = withContext(Dispatchers.IO) {
            if (song.isSample) {
                return@withContext "WAV · Lossless · 44.1 kHz"
            }
            runCatching {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(context, song.uri)
                    val mime = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)
                        ?.substringAfter('/')
                        ?.uppercase(Locale.US)
                        ?.replace("MPEG", "MP3")
                        ?.replace("MP4", "AAC")
                    val bitrate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                        ?.toLongOrNull()
                        ?.takeIf { it > 0L }
                        ?.let { "${it / 1000} kb/s" }
                    val sampleRate = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)
                            ?.toLongOrNull()
                            ?.takeIf { it > 0L }
                            ?.let { String.format(Locale.US, "%.1f kHz", it / 1000.0) }
                    } else {
                        null
                    }
                    listOfNotNull(mime, bitrate, sampleRate).joinToString("  ·  ").takeIf { it.isNotEmpty() }
                } finally {
                    runCatching { retriever.release() }
                }
            }.getOrNull()
        }
    }
    return spec
}

@Composable
private fun NowPlayingSeekSection(
    positionStateFlow: StateFlow<PlaybackPositionState>,
    onSeekTo: (Long) -> Unit,
) {
    val positionState by positionStateFlow.collectAsStateWithLifecycle()
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubValue by remember { mutableFloatStateOf(0f) }

    val durationFloat = positionState.durationMs.coerceAtLeast(1L).toFloat()
    val currentPosFloat = if (isScrubbing) {
        scrubValue
    } else {
        positionState.currentPositionMs.toFloat().coerceIn(0f, durationFloat)
    }

    val latestDuration by rememberUpdatedState(durationFloat)
    val latestOnSeekTo by rememberUpdatedState(onSeekTo)
    var barWidthPx by remember { mutableIntStateOf(1) }

    val activeColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.outlineVariant

    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp)
                .onSizeChanged { barWidthPx = it.width.coerceAtLeast(1) }
                .semantics(mergeDescendants = true) {
                    contentDescription = "Seek position"
                    progressBarRangeInfo = ProgressBarRangeInfo(
                        current = currentPosFloat,
                        range = 0f..durationFloat,
                    )
                    setProgress { target ->
                        latestOnSeekTo(target.toLong().coerceIn(0L, latestDuration.toLong()))
                        true
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val frac = (offset.x / barWidthPx.toFloat()).coerceIn(0f, 1f)
                        latestOnSeekTo((frac * latestDuration).toLong())
                    }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            isScrubbing = true
                            val frac = (offset.x / barWidthPx.toFloat()).coerceIn(0f, 1f)
                            scrubValue = frac * latestDuration
                        },
                        onDragEnd = {
                            latestOnSeekTo(scrubValue.toLong())
                            isScrubbing = false
                        },
                        onDragCancel = {
                            isScrubbing = false
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            val frac = (change.position.x / barWidthPx.toFloat()).coerceIn(0f, 1f)
                            scrubValue = frac * latestDuration
                        },
                    )
                }
                .testTag("now_playing_seek_bar"),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val y = size.height / 2f
                val strokePx = 4.dp.toPx()
                val thumbRadius = 7.dp.toPx()
                val fraction = (currentPosFloat / durationFloat).coerceIn(0f, 1f)
                val activeEndX = (size.width * fraction).coerceIn(0f, size.width)

                drawLine(
                    color = trackColor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = strokePx,
                    cap = StrokeCap.Round,
                )
                if (activeEndX > 0f) {
                    drawLine(
                        color = activeColor,
                        start = Offset(0f, y),
                        end = Offset(activeEndX, y),
                        strokeWidth = strokePx,
                        cap = StrokeCap.Round,
                    )
                }
                drawCircle(
                    color = activeColor,
                    radius = thumbRadius,
                    center = Offset(activeEndX, y),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = formatDuration(currentPosFloat.toLong()),
                style = TimecodeTextStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("now_playing_current_time"),
            )
            Text(
                text = formatDuration(positionState.durationMs),
                style = TimecodeTextStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("now_playing_total_time"),
            )
        }
    }
}



@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SleepTimerBottomSheet(
    selectedMinutes: Int?,
    remainingMs: Long?,
    onDismiss: () -> Unit,
    onSelectMinutes: (Int?) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val options = listOf(15, 30, 45, 60)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        tonalElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp),
        ) {
            Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) {
                Text(
                    text = "Sleep Timer",
                    style = MaterialTheme.typography.titleLarge,
                )
                Spacer(modifier = Modifier.height(2.dp))
                if (remainingMs != null) {
                    Text(
                        text = "Pauses playback in ${formatSleepTimerRemaining(remainingMs)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                } else {
                    Text(
                        text = "Automatically pause audio after a set duration.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(top = 8.dp),
            )

            options.forEach { minutes ->
                val isSelected = selectedMinutes == minutes
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectMinutes(minutes) }
                        .testTag("sleep_timer_option_$minutes"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 15.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bedtime,
                            contentDescription = null,
                            tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Text(
                            text = "$minutes minutes",
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                            ),
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.padding(start = 60.dp, end = 24.dp),
                    )
                }
            }

            if (remainingMs != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectMinutes(null) }
                        .padding(horizontal = 24.dp, vertical = 15.dp)
                        .testTag("sleep_timer_off"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TimerOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Text(
                        text = "Turn off timer",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}
