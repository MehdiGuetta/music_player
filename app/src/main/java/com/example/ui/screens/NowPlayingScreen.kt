package com.example.ui.screens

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
) {
    BackHandler(onBack = onCollapse)

    val song = playbackState.currentSong ?: return
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showLyrics by rememberSaveable { mutableStateOf(false) }
    var showSleepTimerSheet by remember { mutableStateOf(false) }
    var showSpeedSheet by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showAudioSheet by remember { mutableStateOf(false) }
    var showLyricsTools by remember { mutableStateOf(false) }

    // Background tinted with the main color of the cover art
    val artworkColor = rememberArtworkColor(song)
    val tint by animateColorAsState(
        targetValue = artworkColor?.copy(alpha = 0.55f) ?: Color.Transparent,
        animationSpec = tween(durationMillis = 600),
        label = "now_playing_artwork_tint",
    )
    val swipeThresholdPx = with(LocalDensity.current) { 80.dp.toPx() }
    var artworkDragX by remember { mutableFloatStateOf(0f) }
    var artworkDragY by remember { mutableFloatStateOf(0f) }
    val latestOnSkipNext by rememberUpdatedState(onSkipNext)
    val latestOnSkipPrevious by rememberUpdatedState(onSkipPrevious)
    val latestOnCollapse by rememberUpdatedState(onCollapse)

    LaunchedEffect(song.id, lyricsState.isLoading, lyricsState.hasLyrics) {
        if (!lyricsState.isLoading && !lyricsState.hasLyrics) {
            showLyrics = false
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .background(Brush.verticalGradient(listOf(tint, Color.Transparent)))
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        val minContentHeight = maxHeight
        val artworkDiameter = minOf(264.dp, (maxHeight - 430.dp).coerceAtLeast(180.dp), maxWidth - 64.dp)
        val lyricsAreaHeight = (maxHeight - 340.dp).coerceIn(240.dp, 420.dp)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = minContentHeight)
                .verticalScroll(rememberScrollState())
                .padding(top = 8.dp, bottom = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top bar: collapse arrow on left, three-dot overflow menu on right
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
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

                Text(
                    text = "Now playing",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Box {
                    IconButton(
                        onClick = { showOverflowMenu = true },
                        modifier = Modifier
                            .size(42.dp)
                            .glassCircle()
                            .testTag("now_playing_menu_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "More options",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(22.dp),
                        )
                    }

                    DropdownMenu(
                        expanded = showOverflowMenu,
                        onDismissRequest = { showOverflowMenu = false },
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp,
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text("Playback speed · ${formatPlaybackSpeed(playbackState.playbackSpeed)}")
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Speed,
                                    contentDescription = null,
                                )
                            },
                            onClick = {
                                showOverflowMenu = false
                                showSpeedSheet = true
                            },
                            modifier = Modifier.testTag("now_playing_speed_button"),
                        )
                        DropdownMenuItem(
                            text = {
                                Text("Equalizer · ${if (equalizerEnabled) "On" else "Off"}")
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Equalizer,
                                    contentDescription = null,
                                )
                            },
                            onClick = {
                                showOverflowMenu = false
                                onOpenEqualizer()
                            },
                            modifier = Modifier.testTag("now_playing_menu_equalizer"),
                        )
                        DropdownMenuItem(
                            text = {
                                val timerLabel = playbackState.sleepTimerRemainingMs
                                    ?.let(::formatSleepTimerRemaining) ?: "Off"
                                Text("Sleep timer · $timerLabel")
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Bedtime,
                                    contentDescription = null,
                                )
                            },
                            onClick = {
                                showOverflowMenu = false
                                showSleepTimerSheet = true
                            },
                            modifier = Modifier.testTag("now_playing_menu_sleep_timer"),
                        )
                        DropdownMenuItem(
                            text = {
                                Text("Fade & volume · ${if (fadeSeconds > 0) "${fadeSeconds}s" else "Off"}")
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.GraphicEq,
                                    contentDescription = null,
                                )
                            },
                            onClick = {
                                showOverflowMenu = false
                                showAudioSheet = true
                            },
                            modifier = Modifier.testTag("now_playing_menu_audio"),
                        )
                        DropdownMenuItem(
                            text = { Text("Lyrics timing & matches") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.Lyrics,
                                    contentDescription = null,
                                )
                            },
                            onClick = {
                                showOverflowMenu = false
                                showLyricsTools = true
                            },
                            modifier = Modifier.testTag("now_playing_menu_lyrics_tools"),
                        )
                        if (onEditSongInfo != null) {
                            DropdownMenuItem(
                                text = { Text("Edit info") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = null,
                                    )
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    onEditSongInfo(song)
                                },
                                modifier = Modifier.testTag("now_playing_menu_edit_info"),
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Add to playlist") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                                    contentDescription = null,
                                )
                            },
                            onClick = {
                                showOverflowMenu = false
                                onAddToPlaylist(song)
                            },
                            modifier = Modifier.testTag("now_playing_menu_add_to_playlist"),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))
            Spacer(modifier = Modifier.height(12.dp))

            // Circular artwork with a lime lyrics button on its edge, or the full lyrics view.
            // Swipe the artwork left/right to change song, or down to close.
            val showingLyrics = showLyrics && lyricsState.hasLyrics
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .then(
                        if (showingLyrics) {
                            Modifier
                        } else {
                            Modifier.pointerInput(Unit) {
                                detectDragGestures(
                                    onDragEnd = {
                                        val horizontal = abs(artworkDragX) > abs(artworkDragY)
                                        when {
                                            horizontal && artworkDragX < -swipeThresholdPx -> latestOnSkipNext()
                                            horizontal && artworkDragX > swipeThresholdPx -> latestOnSkipPrevious()
                                            !horizontal && artworkDragY > swipeThresholdPx -> latestOnCollapse()
                                        }
                                        artworkDragX = 0f
                                        artworkDragY = 0f
                                    },
                                    onDragCancel = {
                                        artworkDragX = 0f
                                        artworkDragY = 0f
                                    },
                                    onDrag = { change, amount ->
                                        change.consume()
                                        artworkDragX += amount.x
                                        artworkDragY += amount.y
                                    },
                                )
                            }
                        },
                    )
                    .graphicsLayer {
                        translationX = artworkDragX * 0.5f
                        translationY = artworkDragY.coerceAtLeast(0f) * 0.4f
                    },
                contentAlignment = Alignment.Center,
            ) {
                Crossfade(
                    targetState = showingLyrics,
                    animationSpec = tween(durationMillis = 220),
                    label = "artwork_lyrics_crossfade",
                ) { lyricsVisible ->
                    if (lyricsVisible) {
                        SyncedLyricsCard(
                            lyricsState = lyricsState,
                            positionStateFlow = positionStateFlow,
                            onSeekTo = onSeekTo,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(lyricsAreaHeight),
                        )
                    } else {
                        AlbumArtwork(
                            song = song,
                            modifier = Modifier
                                .size(artworkDiameter)
                                .clip(CircleShape),
                            shape = CircleShape,
                            iconSize = 72.dp,
                            artworkSize = 528.dp,
                            crossfade = false,
                        )
                    }
                }

                // 52dp lime lyrics toggle with a dark ring, on the artwork edge (bottom-right)
                if (lyricsState.isLoading || lyricsState.hasLyrics) {
                    val canToggleLyrics = !lyricsState.isLoading && lyricsState.hasLyrics
                    val interactionSource = remember { MutableInteractionSource() }
                    val buttonModifier = if (showingLyrics) {
                        Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 0.dp, bottom = 8.dp)
                    } else {
                        Modifier
                            .align(Alignment.Center)
                            .offset(x = artworkDiameter * 0.354f, y = artworkDiameter * 0.354f)
                    }
                    Box(
                        modifier = buttonModifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .border(4.dp, MaterialTheme.colorScheme.background, CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                            .clickable(
                                enabled = canToggleLyrics,
                                role = Role.Button,
                                interactionSource = interactionSource,
                                indication = ripple(bounded = true),
                                onClick = { showLyrics = !showLyrics },
                            )
                            .testTag("now_playing_lyrics_button"),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (lyricsState.isLoading) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp),
                            )
                        } else {
                            Icon(
                                imageVector = if (showLyrics) {
                                    Icons.Filled.Lyrics
                                } else {
                                    Icons.Outlined.Lyrics
                                },
                                contentDescription = if (showLyrics) "Show album artwork" else "Show lyrics",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))
            Spacer(modifier = Modifier.height(24.dp))

            // Title and artist left-aligned, favorite heart on the right
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = song.title,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        modifier = Modifier.basicMarquee(),
                    )
                    Text(
                        text = song.artist,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("now_playing_favorite_button"),
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = if (isFavorite) "Remove from favorites" else "Add to favorites",
                        tint = if (isFavorite) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            if (!(showLyrics && lyricsState.hasLyrics) && lyricsState.syncedLines.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                LyricsPreview(
                    lyricsState = lyricsState,
                    positionStateFlow = positionStateFlow,
                    onClick = { showLyrics = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Lime seek bar with elapsed and total time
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

            Spacer(modifier = Modifier.height(20.dp))

            // Controls row: shuffle, previous, large play/pause, next, repeat
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(
                    onClick = onToggleShuffle,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("now_playing_shuffle_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = if (playbackState.shuffleEnabled) "Shuffle on" else "Shuffle off",
                        tint = if (playbackState.shuffleEnabled) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(22.dp),
                    )
                }

                IconButton(
                    onClick = onSkipPrevious,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .testTag("now_playing_previous_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = "Previous track",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(28.dp),
                    )
                }

                IconButton(
                    onClick = onTogglePlayPause,
                    modifier = Modifier
                        .size(76.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .testTag("now_playing_play_pause_button"),
                ) {
                    Icon(
                        imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (playbackState.isPlaying) "Pause" else "Play",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(40.dp),
                    )
                }

                IconButton(
                    onClick = onSkipNext,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .testTag("now_playing_next_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next track",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(28.dp),
                    )
                }

                IconButton(
                    onClick = onCycleRepeat,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("now_playing_repeat_button"),
                ) {
                    val repeatIcon = when (playbackState.repeatMode) {
                        RepeatModeOption.ONE -> Icons.Rounded.RepeatOne
                        else -> Icons.Rounded.Repeat
                    }
                    val repeatActive = playbackState.repeatMode != RepeatModeOption.OFF
                    Icon(
                        imageVector = repeatIcon,
                        contentDescription = "Repeat mode: ${playbackState.repeatMode.name}",
                        tint = if (repeatActive) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Bottom row: queue icon on the left and nothing else
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start,
            ) {
                IconButton(
                    onClick = { showQueueSheet = true },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("now_playing_queue_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                        contentDescription = "Open queue",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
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
        PlaybackSpeedBottomSheet(
            currentSpeed = playbackState.playbackSpeed,
            onDismiss = { showSpeedSheet = false },
            onSpeedChange = onPlaybackSpeedChange,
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
