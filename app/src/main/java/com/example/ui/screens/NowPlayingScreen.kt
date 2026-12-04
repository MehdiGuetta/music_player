package com.example.ui.screens

import com.example.ui.components.SongDetailsDialog
import com.example.ui.components.SaveQueueDialog
import com.example.ui.components.EditLyricsSheet
import com.example.ui.components.SpeedPitchSheet
import com.example.ui.components.SongMenuActions
import com.example.ui.components.SongMenuSheet
import com.example.ui.components.FullScreenLyrics
import kotlinx.coroutines.launch
import android.content.Intent
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.draw.shadow
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.Animatable
import com.example.ui.components.rememberArtworkColor
import com.example.ui.components.LyricsToolsSheet
import com.example.ui.components.AudioSettingsSheet
import com.example.ui.LyricsSearchState
import com.example.data.remote.LrcLibTrackDto
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.animation.animateColorAsState
import com.example.ui.components.glassCircle
import com.example.data.model.LrcParser
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.border
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Lyrics
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.KeyboardArrowDown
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.RepeatModeOption
import com.example.data.model.Song
import com.example.playback.PlaybackPositionState
import com.example.playback.PlaybackUiState
import com.example.ui.LyricsUiState
import com.example.ui.components.AlbumArtwork
import com.example.ui.components.QueueBottomSheet
import com.example.ui.components.SyncedLyricsCard
import com.example.ui.components.formatDuration
import com.example.ui.components.formatSleepTimerRemaining
import com.example.ui.theme.TimecodeTextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.StateFlow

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
    onGoToAlbum: ((Song) -> Unit)? = null,
    onGoToArtist: ((Song) -> Unit)? = null,
    onGoToAlbumArtist: ((Song) -> Unit)? = null,
    onGoToFolder: ((Song) -> Unit)? = null,
    onSaveLyrics: ((songId: String, text: String) -> Unit)? = null,
    onLoadLyricsText: ((songId: String, onLoaded: (String) -> Unit) -> Unit)? = null,
    onDeleteSong: ((Song) -> Unit)? = null,
) {
    val song = playbackState.currentSong ?: return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showLyrics by rememberSaveable { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showSleepTimerSheet by remember { mutableStateOf(false) }
    var showSpeedSheet by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showAudioSheet by remember { mutableStateOf(false) }
    var showLyricsTools by remember { mutableStateOf(false) }
    var showSaveQueue by remember { mutableStateOf(false) }
    var showDetails by remember { mutableStateOf(false) }
    var editLyricsText by remember { mutableStateOf<String?>(null) }

    BackHandler {
        if (showLyrics) showLyrics = false else onCollapse()
    }

    // Background tinted with the main color of the cover art
    val artworkColor = rememberArtworkColor(song)
    val tint by animateColorAsState(
        targetValue = artworkColor?.copy(alpha = 0.6f) ?: Color.Transparent,
        animationSpec = tween(durationMillis = 600),
        label = "now_playing_artwork_tint",
    )
    val latestOnCollapse by rememberUpdatedState(onCollapse)

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val screenHeightPx = constraints.maxHeight.toFloat()

        // ---- Swipe down to close: the whole card follows the finger (like Oto Music) ----
        var dismissOffset by remember { mutableFloatStateOf(0f) }
        val dismissConnection = remember(screenHeightPx) {
            object : NestedScrollConnection {
                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    // Dragging back up while the card is pulled down moves the card first
                    if (available.y < 0f && dismissOffset > 0f) {
                        val consumed = maxOf(available.y, -dismissOffset)
                        dismissOffset += consumed
                        return Offset(0f, consumed)
                    }
                    return Offset.Zero
                }

                override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                    if (available.y > 0f && source == NestedScrollSource.Drag) {
                        dismissOffset += available.y
                        return Offset(0f, available.y)
                    }
                    return Offset.Zero
                }

                override suspend fun onPreFling(available: Velocity): Velocity {
                    if (dismissOffset <= 0f) return Velocity.Zero
                    val shouldClose = dismissOffset > screenHeightPx * 0.22f || available.y > 1800f
                    val target = if (shouldClose) screenHeightPx else 0f
                    animate(
                        initialValue = dismissOffset,
                        targetValue = target,
                        animationSpec = tween(durationMillis = if (shouldClose) 180 else 260),
                    ) { value, _ -> dismissOffset = value }
                    if (shouldClose) latestOnCollapse()
                    return available
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset { IntOffset(0, dismissOffset.roundToInt()) }
                .clip(RoundedCornerShape(topStart = if (dismissOffset > 0f) 28.dp else 0.dp, topEnd = if (dismissOffset > 0f) 28.dp else 0.dp))
                .background(MaterialTheme.colorScheme.background)
                .background(Brush.verticalGradient(listOf(tint, Color.Transparent)))
                .nestedScroll(dismissConnection),
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing),
            ) {
                val artworkSize = minOf(maxWidth - 48.dp, (maxHeight - 400.dp).coerceAtLeast(200.dp))
                val minContentHeight = maxHeight

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = minContentHeight)
                        .verticalScroll(rememberScrollState())
                        .padding(top = 4.dp, bottom = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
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
                                .size(42.dp)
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
                                .size(42.dp)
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
                    Spacer(modifier = Modifier.height(16.dp))

                    // Square artwork carousel: swipe left/right to the real next/previous song
                    ArtworkCarousel(
                        current = song,
                        previous = playbackState.previousSong,
                        next = playbackState.nextSong,
                        artworkSize = artworkSize,
                        showLyricsButton = lyricsState.isLoading || lyricsState.hasLyrics,
                        lyricsLoading = lyricsState.isLoading,
                        onOpenLyrics = { if (lyricsState.hasLyrics) showLyrics = true },
                        onSwipeToNext = onSkipNext,
                        onSwipeToPrevious = onSkipToPreviousTrack,
                    )

                    Spacer(modifier = Modifier.weight(1f))
                    Spacer(modifier = Modifier.height(24.dp))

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

                    Spacer(modifier = Modifier.height(16.dp))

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
                            active = false,
                            enabled = lyricsState.hasLyrics,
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
                }
            }

            // Full-screen lyrics slide up over the player
            AnimatedVisibility(
                visible = showLyrics && (lyricsState.hasLyrics || lyricsState.isLoading),
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
            ) {
                FullScreenLyrics(
                    song = song,
                    lyricsState = lyricsState,
                    positionStateFlow = positionStateFlow,
                    isPlaying = playbackState.isPlaying,
                    backgroundColor = artworkColor,
                    onSeekTo = onSeekTo,
                    onTogglePlayPause = onTogglePlayPause,
                    onClose = { showLyrics = false },
                    onOpenLyricsTools = { showLyricsTools = true },
                )
            }
        }
    }

    if (showMenu) {
        SongMenuSheet(
            song = song,
            actions = SongMenuActions(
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
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "audio/*"
                        putExtra(Intent.EXTRA_STREAM, song.uri)
                        putExtra(Intent.EXTRA_TEXT, "${song.title} — ${song.artist}")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    runCatching { context.startActivity(Intent.createChooser(send, "Share song")) }
                },
                onDelete = onDeleteSong?.takeIf { !song.isSample }?.let { { it(song) } },
            ),
            onDismiss = { showMenu = false },
        )
    }

    if (showSleepTimerSheet) {
        SleepTimerBottomSheet(
            selectedMinutes = playbackState.sleepTimerSelectedMinutes,
            remainingMs = playbackState.sleepTimerRemainingMs,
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
        )
    }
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
 * Square cover with the previous and next covers just off screen. Dragging slides all three;
 * letting go past the threshold finishes the slide and changes the song, so the side covers are
 * always the songs that will really play (shuffle and repeat included).
 */
@Composable
private fun ArtworkCarousel(
    current: Song,
    previous: Song?,
    next: Song?,
    artworkSize: Dp,
    showLyricsButton: Boolean,
    lyricsLoading: Boolean,
    onOpenLyrics: () -> Unit,
    onSwipeToNext: () -> Unit,
    onSwipeToPrevious: () -> Unit,
) {
    val density = LocalDensity.current
    val gap = 20.dp
    val pagePx = with(density) { (artworkSize + gap).toPx() }
    val thresholdPx = with(density) { 72.dp.toPx() }
    val offsetX = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val latestPrevious by rememberUpdatedState(previous)
    val latestNext by rememberUpdatedState(next)
    val latestOnNext by rememberUpdatedState(onSwipeToNext)
    val latestOnPrevious by rememberUpdatedState(onSwipeToPrevious)

    // When the song changes (swipe, buttons, or auto-advance), recentre instantly
    LaunchedEffect(current.id) { offsetX.snapTo(0f) }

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
                                    offsetX.animateTo(-pagePx, tween(220))
                                    latestOnNext()
                                }
                                value > thresholdPx && latestPrevious != null -> {
                                    offsetX.animateTo(pagePx, tween(220))
                                    latestOnPrevious()
                                }
                                else -> offsetX.animateTo(0f, spring(dampingRatio = 0.8f))
                            }
                        }
                    },
                    onDragCancel = { scope.launch { offsetX.animateTo(0f) } },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        scope.launch {
                            // Resist a little when there is nothing on that side
                            val resistance = when {
                                offsetX.value + dragAmount < 0f && latestNext == null -> 0.3f
                                offsetX.value + dragAmount > 0f && latestPrevious == null -> 0.3f
                                else -> 1f
                            }
                            offsetX.snapTo(offsetX.value + dragAmount * resistance)
                        }
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        previous?.let { song ->
            CarouselCover(song, artworkSize, translationX = offsetX.value - pagePx)
        }
        next?.let { song ->
            CarouselCover(song, artworkSize, translationX = offsetX.value + pagePx)
        }
        Box(
            modifier = Modifier
                .size(artworkSize)
                .graphicsLayer { translationX = offsetX.value },
        ) {
            CarouselCover(current, artworkSize, translationX = 0f)
            if (showLyricsButton) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(12.dp)
                        .size(52.dp)
                        .clip(CircleShape)
                        .border(4.dp, MaterialTheme.colorScheme.background, CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .clickable(enabled = !lyricsLoading, onClick = onOpenLyrics)
                        .testTag("now_playing_lyrics_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    if (lyricsLoading) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Lyrics,
                            contentDescription = "Show lyrics",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CarouselCover(song: Song, size: Dp, translationX: Float) {
    AlbumArtwork(
        song = song,
        modifier = Modifier
            .size(size)
            .graphicsLayer { this.translationX = translationX }
            .shadow(elevation = 18.dp, shape = RoundedCornerShape(28.dp), clip = false),
        shape = RoundedCornerShape(28.dp),
        iconSize = 72.dp,
        artworkSize = size * 2,
        crossfade = false,
    )
}

@Composable
private fun LyricsPreview(
    lyricsState: LyricsUiState,
    positionStateFlow: StateFlow<PlaybackPositionState>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val lines = lyricsState.syncedLines
    val positionState by positionStateFlow.collectAsStateWithLifecycle()
    val activeIndex by remember(lines) {
        derivedStateOf { LrcParser.findActiveLineIndex(lines, positionState.currentPositionMs) }
    }
    val start = activeIndex.coerceAtLeast(0)

    Column(
        modifier = modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .testTag("now_playing_lyrics_preview"),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        for (offset in 0..2) {
            val line = lines.getOrNull(start + offset) ?: continue
            Text(
                text = line.text,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = if (offset == 0 && activeIndex >= 0) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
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
private fun PlaybackSpeedBottomSheet(
    currentSpeed: Float,
    onDismiss: () -> Unit,
    onSpeedChange: (Float) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val presets = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        tonalElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Playback Speed",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = "Adjust tempo from 0.5x to 2.0x",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Text(
                    text = formatPlaybackSpeed(currentSpeed),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("playback_speed_readout"),
                )
            }

            Column {
                Slider(
                    value = currentSpeed.coerceIn(0.5f, 2.0f),
                    onValueChange = { raw ->
                        val stepped = ((raw * 20f).roundToInt() / 20f).coerceIn(0.5f, 2.0f)
                        onSpeedChange(stepped)
                    },
                    valueRange = 0.5f..2.0f,
                    steps = 29,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("playback_speed_slider"),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "0.5x",
                        style = TimecodeTextStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "1.0x",
                        style = TimecodeTextStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "2.0x",
                        style = TimecodeTextStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(end = 4.dp),
            ) {
                items(presets) { preset ->
                    val selected = abs(currentSpeed - preset) < 0.025f
                    Text(
                        text = formatPlaybackSpeed(preset),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                        ),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier
                            .clickable { onSpeedChange(preset) }
                            .padding(vertical = 8.dp, horizontal = 4.dp)
                            .testTag("playback_speed_chip_${preset}"),
                    )
                }
            }

            if (abs(currentSpeed - 1.0f) > 0.01f) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(
                        onClick = { onSpeedChange(1.0f) },
                        modifier = Modifier.testTag("playback_speed_reset_button"),
                    ) {
                        Text("Reset to 1.0x")
                    }
                }
            }
        }
    }
}

private fun formatPlaybackSpeed(speed: Float): String {
    val rounded = (speed * 20f).roundToInt() / 20f
    return if ((rounded * 100f).roundToInt() % 10 == 0) {
        String.format(Locale.US, "%.1fx", rounded)
    } else {
        String.format(Locale.US, "%.2fx", rounded)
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
