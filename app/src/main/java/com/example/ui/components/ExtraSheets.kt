package com.example.ui.components

import androidx.compose.runtime.compositionLocalOf
import android.graphics.drawable.BitmapDrawable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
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
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.palette.graphics.Palette
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.example.data.model.Song
import com.example.data.remote.LrcLibTrackDto
import com.example.data.repository.LibraryExtrasRepository
import com.example.ui.LyricsSearchState
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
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

/** Main color of the song's cover (from the file, or the online cover), or null while loading / none. */
@Composable
fun rememberArtworkColor(song: Song?): Color? {
    val context = LocalContext.current
    val onlineUrl = onlineArtworkUrl(LocalOnlineArtwork.current, song)
    var color by remember(song?.id, onlineUrl) { mutableStateOf<Color?>(null) }
    LaunchedEffect(song?.id, onlineUrl) {
        if (song == null) return@LaunchedEffect
        val candidates = listOfNotNull(song.fallbackDrawableResId ?: song.artworkUri, onlineUrl)
        for (model in candidates) {
            val extracted = withContext(Dispatchers.IO) {
                runCatching {
                    val request = ImageRequest.Builder(context)
                        .data(model)
                        .size(128)
                        .allowHardware(false)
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
) {
    var query by remember(song.id) { mutableStateOf("${song.artist} ${song.title}") }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("Lyrics", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold))

            // Timing offset
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Timing",
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedButton(onClick = { onOffsetChange(offsetMs - 500L) }, shape = CircleShape) {
                        Text("− 0.5 s")
                    }
                    Text(
                        text = formatOffset(offsetMs),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                    )
                    OutlinedButton(onClick = { onOffsetChange(offsetMs + 500L) }, shape = CircleShape) {
                        Text("+ 0.5 s")
                    }
                }
                Text(
                    "Use + if the lyrics show up too early, − if they show up too late.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (offsetMs != 0L) {
                    TextButton(onClick = { onOffsetChange(0L) }) { Text("Reset timing") }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Pick another match
            Text(
                "Wrong lyrics? Pick another match",
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
            )
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                trailingIcon = {
                    IconButton(onClick = { onSearch(query) }) {
                        Icon(Icons.Rounded.Search, contentDescription = "Search lyrics")
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch(query) }),
            )

            when {
                searchState.isLoading -> Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.dp)
                }
                searchState.searched && searchState.results.isEmpty() -> Text(
                    "No lyrics found for that search.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                searchState.results.isNotEmpty() -> LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(searchState.results, key = { it.id ?: it.hashCode().toLong() }) { candidate ->
                        LyricsCandidateRow(
                            candidate = candidate,
                            songDurationSec = song.durationMs / 1000.0,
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
private fun LyricsCandidateRow(
    candidate: LrcLibTrackDto,
    songDurationSec: Double,
    onClick: () -> Unit,
) {
    val durationDiff = candidate.duration?.let { abs(it - songDurationSec) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
    ) {
        Text(
            text = candidate.trackName ?: "Unknown title",
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        val details = listOfNotNull(
            candidate.artistName,
            candidate.albumName,
            if (!candidate.syncedLyrics.isNullOrBlank()) "Synced" else "Plain text",
            durationDiff?.let { if (it < 3) "Same length" else "${it.roundToInt()} s off" },
        ).joinToString(" · ")
        Text(
            text = details,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun formatOffset(offsetMs: Long): String {
    if (offsetMs == 0L) return "In sync (0 s)"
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
