package com.example.ui.components

import androidx.compose.ui.graphics.toArgb
import coil.request.CachePolicy
import android.graphics.drawable.BitmapDrawable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.palette.graphics.Palette
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.example.data.model.LrcParser
import com.example.data.model.Song
import com.example.data.remote.LrcLibTrackDto
import com.example.data.repository.LibraryExtrasRepository
import com.example.playback.PlaybackPositionState
import com.example.ui.LyricsSearchState
import com.example.ui.LyricsUiState
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

// ---------- App-wide hooks provided by ResonanceApp ----------

/** Online cover URLs keyed by [LibraryExtrasRepository.albumArtworkKey]. */
// Dynamic (not static) so a newly found cover only recomposes artwork views, not the whole app
val LocalOnlineArtwork = compositionLocalOf<Map<String, String>> { emptyMap() }

/** Asks the app to look up a cover online for a song whose file has none. */
val LocalRequestOnlineArtwork = staticCompositionLocalOf<(Song) -> Unit> { {} }

/** Opens the "Edit song info" sheet; null hides the menu entry. */
val LocalEditSongInfo = staticCompositionLocalOf<((Song) -> Unit)?> { null }

/** Opens the full song menu sheet for a song anywhere in the app. */
val LocalOpenSongMenu = staticCompositionLocalOf<((Song, ((String) -> Unit)?) -> Unit)?> { null }

fun onlineArtworkUrl(map: Map<String, String>, song: Song?): String? =
    song?.let { map[LibraryExtrasRepository.albumArtworkKey(it)] }

// ---------- Artwork color ----------

/** Cover colors already worked out this session, so reopening the player does not redo the work. */
private val ArtworkColorCache = java.util.concurrent.ConcurrentHashMap<String, Int>()

private fun artworkColorKey(song: Song?, onlineUrl: String?): String? =
    song?.let { "${it.fallbackDrawableResId ?: it.artworkUri ?: it.id}|${onlineUrl.orEmpty()}" }

/** Main color of the song's cover (from the file, or the online cover), or null while loading / none. */
@Composable
fun rememberArtworkColor(song: Song?): Color? {
    val context = LocalContext.current
    val onlineUrl = onlineArtworkUrl(LocalOnlineArtwork.current, song)
    val cacheKey = artworkColorKey(song, onlineUrl)
    var color by remember(song?.id, onlineUrl) {
        mutableStateOf<Color?>(cacheKey?.let { ArtworkColorCache[it] }?.let { Color(it) })
    }
    LaunchedEffect(song?.id, onlineUrl) {
        if (song == null || color != null) return@LaunchedEffect
        val candidates = listOfNotNull(song.fallbackDrawableResId ?: song.artworkUri, onlineUrl)
        for (model in candidates) {
            val extracted = withContext(Dispatchers.IO) {
                runCatching {
                    val request = ImageRequest.Builder(context)
                        .data(model)
                        .size(128)
                        .allowHardware(false)
                        // This tiny copy must not replace the full cover in memory
                        .memoryCachePolicy(CachePolicy.READ_ONLY)
                        .build()
                    val result = context.imageLoader.execute(request) as? SuccessResult
                    val bitmap = (result?.drawable as? BitmapDrawable)?.bitmap ?: return@runCatching null
                    val palette = Palette.from(bitmap).maximumColorCount(16).generate()
                    val swatch = palette.vibrantSwatch
                        ?: palette.dominantSwatch
                        ?: palette.mutedSwatch
                    swatch?.rgb?.let { Color(it) }
                }.getOrNull()
            }
            if (extracted != null) {
                color = extracted
                if (cacheKey != null) ArtworkColorCache[cacheKey] = extracted.toArgb()
                break
            }
        }
    }
    return color
}

/**
 * Several colors picked from the cover (vibrant, dark vibrant, dominant, muted, ...), best
 * first and without near-duplicates. Used for the lyrics share card colors.
 */
@Composable
fun rememberArtworkSwatches(song: Song?): List<Color> {
    val context = LocalContext.current
    val onlineUrl = onlineArtworkUrl(LocalOnlineArtwork.current, song)
    var colors by remember(song?.id, onlineUrl) { mutableStateOf<List<Color>>(emptyList()) }
    LaunchedEffect(song?.id, onlineUrl) {
        if (song == null) return@LaunchedEffect
        val candidates = listOfNotNull(song.fallbackDrawableResId ?: song.artworkUri, onlineUrl)
        for (model in candidates) {
            val extracted = withContext(Dispatchers.IO) {
                runCatching {
                    val request = ImageRequest.Builder(context)
                        .data(model)
                        .size(160)
                        .allowHardware(false)
                        // This tiny copy must not replace the full cover in memory
                        .memoryCachePolicy(CachePolicy.READ_ONLY)
                        .build()
                    val result = context.imageLoader.execute(request) as? SuccessResult
                    val bitmap = (result?.drawable as? BitmapDrawable)?.bitmap ?: return@runCatching null
                    val palette = Palette.from(bitmap).maximumColorCount(24).generate()
                    val picked = listOfNotNull(
                        palette.vibrantSwatch,
                        palette.dominantSwatch,
                        palette.darkVibrantSwatch,
                        palette.mutedSwatch,
                        palette.darkMutedSwatch,
                        palette.lightVibrantSwatch,
                        palette.lightMutedSwatch,
                    ).map { Color(it.rgb) }
                    val distinct = mutableListOf<Color>()
                    for (c in picked) {
                        val tooClose = distinct.any { other ->
                            abs(c.red - other.red) + abs(c.green - other.green) + abs(c.blue - other.blue) < 0.12f
                        }
                        if (!tooClose) distinct += c
                    }
                    distinct.takeIf { it.isNotEmpty() }
                }.getOrNull()
            }
            if (extracted != null) {
                colors = extracted
                break
            }
        }
    }
    return colors
}

// ---------- Audio settings ----------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioSettingsSheet(
    fadeSeconds: Int,
    normalizeVolume: Boolean,
    onFadeSecondsChange: (Int) -> Unit,
    onNormalizeVolumeChange: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var sliderValue by remember(fadeSeconds) { mutableFloatStateOf(fadeSeconds.toFloat()) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Text("Audio", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold))

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Fade between songs",
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = if (sliderValue.roundToInt() == 0) "Off" else "${sliderValue.roundToInt()} s",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Slider(
                    value = sliderValue,
                    onValueChange = { sliderValue = it },
                    onValueChangeFinished = { onFadeSecondsChange(sliderValue.roundToInt()) },
                    valueRange = 0f..12f,
                    steps = 11,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                    ),
                )
                Text(
                    text = "Fades the end of each song out and the next one in.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            SettingSwitchRow(
                title = "Volume normalization",
                subtitle = "Plays songs at a similar loudness using ReplayGain tags (when the files have them).",
                checked = normalizeVolume,
                onCheckedChange = onNormalizeVolumeChange,
            )
        }
    }
}

@Composable
fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedTrackColor = MaterialTheme.colorScheme.primary,
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
            ),
        )
    }
}

// ---------- Lyrics tools: timing offset + pick another match ----------

private val QUERY_PARENS_REGEX = Regex("""\s*[\(\[].*?[\)\]]""")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LyricsToolsSheet(
    song: Song,
    offsetMs: Long,
    searchState: LyricsSearchState,
    onOffsetChange: (Long) -> Unit,
    onSearch: (String) -> Unit,
    onChoose: (LrcLibTrackDto) -> Unit,
    onDismiss: () -> Unit,
    currentLyricsState: LyricsUiState? = null,
    positionStateFlow: StateFlow<PlaybackPositionState>? = null,
) {
    var query by remember(song.id) { mutableStateOf("${song.artist} ${song.title}") }
    val cleanTitle = remember(song.title) { song.title.replace(QUERY_PARENS_REGEX, "").trim() }
    val cleanArtist = remember(song.artist) { song.artist.replace(QUERY_PARENS_REGEX, "").trim() }
    val quickQueries = remember(song.id, cleanTitle, cleanArtist) {
        listOfNotNull(
            "$cleanArtist $cleanTitle".takeIf { it.isNotBlank() },
            cleanTitle.takeIf { it.isNotBlank() },
        ).distinct()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp)
                .testTag("lyrics_tools_sheet"),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                "Lyrics timing & matches",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
            )

            // Timing offset calibration card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        "Timing sync",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = formatOffset(offsetMs),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            modifier = Modifier.testTag("lyrics_offset_value"),
                        )
                        if (offsetMs != 0L) {
                            Text(
                                text = "Reset",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer)
                                    .clickable { onOffsetChange(0L) }
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                                    .testTag("lyrics_offset_reset"),
                            )
                        }
                    }
                }

                // Live current-line preview while adjusting offset
                if (currentLyricsState != null && currentLyricsState.syncedLines.isNotEmpty() && positionStateFlow != null) {
                    val pos by positionStateFlow.collectAsStateWithLifecycle()
                    val activeLine by remember(currentLyricsState.syncedLines, pos.currentPositionMs) {
                        derivedStateOf {
                            val idx = LrcParser.findActiveLineIndex(
                                currentLyricsState.syncedLines,
                                pos.currentPositionMs,
                            )
                            if (idx >= 0) currentLyricsState.syncedLines[idx].text else "Intro"
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = formatDuration(pos.currentPositionMs),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = activeLine.ifBlank { "•  •  •" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OffsetStepButton("−0.5s", Modifier.weight(1f).testTag("lyrics_offset_minus_500")) {
                        onOffsetChange(offsetMs - 500L)
                    }
                    OffsetStepButton("−0.1s", Modifier.weight(1f).testTag("lyrics_offset_minus_100")) {
                        onOffsetChange(offsetMs - 100L)
                    }
                    OffsetStepButton("+0.1s", Modifier.weight(1f).testTag("lyrics_offset_plus_100")) {
                        onOffsetChange(offsetMs + 100L)
                    }
                    OffsetStepButton("+0.5s", Modifier.weight(1f).testTag("lyrics_offset_plus_500")) {
                        onOffsetChange(offsetMs + 500L)
                    }
                }

                Text(
                    "Use + if lyrics appear too early, − if they appear too late.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Pick another match from LRCLIB
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Search LRCLIB matches",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                )
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("lyrics_tools_search_input"),
                    shape = RoundedCornerShape(20.dp),
                    placeholder = { Text("Artist and song title…") },
                    trailingIcon = {
                        IconButton(
                            onClick = { onSearch(query) },
                            modifier = Modifier.testTag("lyrics_tools_search_button"),
                        ) {
                            Icon(Icons.Rounded.Search, contentDescription = "Search lyrics")
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearch(query) }),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    quickQueries.forEachIndexed { idx, suggestion ->
                        Text(
                            text = if (idx == 0) "Clean: $suggestion" else "Title: $suggestion",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .clickable {
                                    query = suggestion
                                    onSearch(suggestion)
                                }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                        )
                    }
                }
            }

            when {
                searchState.isLoading -> Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
                }
                !searchState.searched -> Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Search online for alternative synced or plain lyrics.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Button(
                        onClick = { onSearch(query) },
                        shape = CircleShape,
                        modifier = Modifier.testTag("lyrics_tools_quick_search_cta"),
                    ) {
                        Text("Search", fontWeight = FontWeight.Bold)
                    }
                }
                searchState.searched && searchState.results.isEmpty() -> Text(
                    "No lyrics found for that search. Try a shorter title above.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                searchState.results.isNotEmpty() -> LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 340.dp)
                        .testTag("lyrics_tools_results_list"),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(
                        searchState.results,
                        key = { index, it -> it.id ?: (it.hashCode().toLong() * 31 + index) },
                    ) { index, candidate ->
                        LyricsCandidateRow(
                            candidate = candidate,
                            songDurationSec = song.durationMs / 1000.0,
                            index = index,
                            onClick = {
                                onChoose(candidate)
                                onDismiss()
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OffsetStepButton(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

@Composable
private fun LyricsCandidateRow(
    candidate: LrcLibTrackDto,
    songDurationSec: Double,
    index: Int,
    onClick: () -> Unit,
) {
    val isSynced = !candidate.syncedLyrics.isNullOrBlank()
    val durationDiff = candidate.duration?.let { abs(it - songDurationSec) }
    var expanded by remember(candidate.id, index) { mutableStateOf(false) }

    val previewLines = remember(candidate.id, candidate.syncedLyrics, candidate.plainLyrics) {
        val synced = candidate.syncedLyrics?.takeIf { it.isNotBlank() }?.let { raw ->
            LrcParser.parse(raw).map { it.text }.filter { it.isNotBlank() }
        }
        if (!synced.isNullOrEmpty()) {
            synced
        } else {
            candidate.plainLyrics.orEmpty()
                .lineSequence()
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .toList()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("lyrics_candidate_card_$index"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = candidate.trackName ?: "Unknown title",
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = listOfNotNull(candidate.artistName, candidate.albumName).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (previewLines.isNotEmpty()) {
                IconButton(
                    onClick = { expanded = !expanded },
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("lyrics_candidate_preview_$index"),
                ) {
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                        contentDescription = if (expanded) "Hide preview" else "Preview lyrics",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (isSynced) "SYNCED" else "PLAIN",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = if (isSynced) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(
                        if (isSynced) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                    )
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            )
            if (previewLines.isNotEmpty()) {
                Text(
                    text = "${previewLines.size} lines",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            durationDiff?.let { diff ->
                Text(
                    text = if (diff < 2.5) "· Exact length" else "· ${diff.roundToInt()}s diff",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (diff < 2.5) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                previewLines.take(5).forEach { snippetLine ->
                    Text(
                        text = snippetLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (previewLines.size > 5) {
                    Text(
                        text = "… +${previewLines.size - 5} more lines · Tap card to apply",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

private fun formatOffset(offsetMs: Long): String {
    if (offsetMs == 0L) return "In sync (0.0 s)"
    val seconds = offsetMs / 1000.0
    val sign = if (offsetMs > 0) "+" else ""
    return "$sign${"%.1f".format(seconds)} s"
}

// ---------- Tag editor (saved in the app, files are not changed) ----------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditSongInfoSheet(
    song: Song,
    onSave: (title: String, artist: String, album: String, disc: Int?, track: Int?) -> Unit,
    onDismiss: () -> Unit,
) {
    var title by remember(song.id) { mutableStateOf(song.title) }
    var artist by remember(song.id) { mutableStateOf(song.artist) }
    var album by remember(song.id) { mutableStateOf(song.album) }
    var disc by remember(song.id) { mutableStateOf(song.discNumber?.toString().orEmpty()) }
    var track by remember(song.id) { mutableStateOf(song.trackNumber?.toString().orEmpty()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Edit song info", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold))
            Text(
                "Changes are saved in Resonance only; the music file is not modified.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            EditField("Title", title) { title = it }
            EditField("Artist", artist) { artist = it }
            EditField("Album", album) { album = it }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                EditField("Disc", disc, numeric = true, modifier = Modifier.weight(1f)) {
                    disc = it.filter(Char::isDigit).take(2)
                }
                EditField("Track", track, numeric = true, modifier = Modifier.weight(1f)) {
                    track = it.filter(Char::isDigit).take(3)
                }
            }
            Button(
                onClick = {
                    onSave(title, artist, album, disc.toIntOrNull(), track.toIntOrNull())
                    onDismiss()
                },
                enabled = title.isNotBlank(),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Save", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
            }
        }
    }
}

@Composable
private fun EditField(
    label: String,
    value: String,
    modifier: Modifier = Modifier.fillMaxWidth(),
    numeric: Boolean = false,
    onValueChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        keyboardOptions = KeyboardOptions(
            keyboardType = if (numeric) KeyboardType.Number else KeyboardType.Text,
        ),
        modifier = modifier,
    )
}

// ---------- More settings: covers, playlists, backup, crash log ----------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoreSettingsSheet(
    fetchOnlineCovers: Boolean,
    onFetchOnlineCoversChange: (Boolean) -> Unit,
    onOpenAudioSettings: () -> Unit,
    onImportPlaylist: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onShareCrashLog: () -> Unit,
    onClearCrashLog: () -> Unit,
    hasCrashLog: Boolean,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("More settings", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold))

            SettingSwitchRow(
                title = "Find missing covers online",
                subtitle = "Looks up album art on the internet for songs that have none.",
                checked = fetchOnlineCovers,
                onCheckedChange = onFetchOnlineCoversChange,
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SettingActionRow("Audio", "Fade between songs, volume normalization", onOpenAudioSettings)
            SettingActionRow("Import playlist", "Create a playlist from an .m3u file", onImportPlaylist)
            SettingActionRow("Back up", "Save favorites, playlists and song edits to a file", onExportBackup)
            SettingActionRow("Restore backup", "Load a Resonance backup file", onImportBackup)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            if (hasCrashLog) {
                SettingActionRow("Share crash log", "Send the last crash details to the developer", onShareCrashLog)
                SettingActionRow("Clear crash log", "Delete the saved crash details", onClearCrashLog)
            } else {
                Text(
                    "No crashes recorded.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SettingActionRow(title: String, subtitle: String, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
