package com.example.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.Playlist
import com.example.data.model.Song
import com.example.ui.components.AudioSettingsSheet
import com.example.ui.components.EditSongInfoSheet
import com.example.ui.components.LocalEditSongInfo
import com.example.ui.components.LocalOnlineArtwork
import com.example.ui.components.LocalRequestOnlineArtwork
import com.example.ui.components.MoreSettingsSheet
import androidx.compose.runtime.staticCompositionLocalOf

/** Exports a playlist as an .m3u file; null hides the menu entry. */
val LocalExportPlaylist = staticCompositionLocalOf<((Playlist) -> Unit)?> { null }

data class WidgetLaunchRequest(
    val openNowPlaying: Boolean = false,
    val openLyrics: Boolean = false,
    val sequence: Int = 0,
)

/**
 * Entry point of the UI. Hosts app-wide sheets (song info editor, more settings) and the
 * file pickers used by playlist import/export and backup, then shows the main app content.
 */
@Composable
fun ResonanceApp(
    viewModel: MusicViewModel = viewModel(),
    launchRequest: WidgetLaunchRequest = WidgetLaunchRequest(),
) {
    val context = LocalContext.current
    val onlineArtwork by viewModel.onlineArtwork.collectAsStateWithLifecycle()
    val fetchOnlineCovers by viewModel.fetchOnlineCovers.collectAsStateWithLifecycle()
    val fadeSeconds by viewModel.fadeSeconds.collectAsStateWithLifecycle()
    val normalizeVolume by viewModel.normalizeVolume.collectAsStateWithLifecycle()

    var editingSong by remember { mutableStateOf<Song?>(null) }
    var showMoreSettings by remember { mutableStateOf(false) }
    var showAudioSettings by remember { mutableStateOf(false) }
    var hasCrashLog by remember { mutableStateOf(false) }
    var pendingExportPlaylist by remember { mutableStateOf<Playlist?>(null) }

    val exportPlaylistLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("audio/x-mpegurl"),
    ) { uri ->
        val playlist = pendingExportPlaylist
        if (uri != null && playlist != null) viewModel.exportPlaylist(uri, playlist)
        pendingExportPlaylist = null
    }
    val importPlaylistLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.importPlaylist(uri)
    }
    val exportBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) viewModel.exportBackup(uri)
    }
    val importBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.importBackup(uri)
    }

    val onEditSongInfo: (Song) -> Unit = remember { { song -> editingSong = song } }
    val onExportPlaylist: (Playlist) -> Unit = remember {
        { playlist ->
            pendingExportPlaylist = playlist
            exportPlaylistLauncher.launch("${playlist.name}.m3u")
        }
    }
    val onRequestOnlineArtwork: (Song) -> Unit = remember(viewModel) { { song -> viewModel.requestOnlineArtwork(song) } }

    CompositionLocalProvider(
        LocalOnlineArtwork provides onlineArtwork,
        LocalRequestOnlineArtwork provides onRequestOnlineArtwork,
        LocalEditSongInfo provides onEditSongInfo,
        LocalExportPlaylist provides onExportPlaylist,
    ) {
        ResonanceAppContent(
            viewModel = viewModel,
            onOpenMoreSettings = {
                hasCrashLog = viewModel.readCrashLog() != null
                showMoreSettings = true
            },
            onEditSongInfo = onEditSongInfo,
            launchRequest = launchRequest,
        )

        editingSong?.let { song ->
            EditSongInfoSheet(
                song = song,
                onSave = { title, artist, album, disc, track ->
                    viewModel.saveTagEdits(song.id, title, artist, album, disc, track)
                },
                onDismiss = { editingSong = null },
            )
        }

        if (showMoreSettings) {
            MoreSettingsSheet(
                fetchOnlineCovers = fetchOnlineCovers,
                onFetchOnlineCoversChange = viewModel::setFetchOnlineCovers,
                onOpenAudioSettings = {
                    showMoreSettings = false
                    showAudioSettings = true
                },
                onImportPlaylist = {
                    showMoreSettings = false
                    importPlaylistLauncher.launch(arrayOf("audio/x-mpegurl", "audio/mpegurl", "application/vnd.apple.mpegurl", "text/plain", "*/*"))
                },
                onExportBackup = {
                    showMoreSettings = false
                    exportBackupLauncher.launch("resonance-backup.json")
                },
                onImportBackup = {
                    showMoreSettings = false
                    importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                },
                onShareCrashLog = {
                    val log = viewModel.readCrashLog()
                    if (log != null) {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "Resonance crash log")
                            putExtra(Intent.EXTRA_TEXT, log)
                        }
                        context.startActivity(Intent.createChooser(send, "Share crash log"))
                    }
                },
                onClearCrashLog = {
                    viewModel.clearCrashLog()
                    hasCrashLog = false
                },
                hasCrashLog = hasCrashLog,
                onDismiss = { showMoreSettings = false },
            )
        }

        if (showAudioSettings) {
            AudioSettingsSheet(
                fadeSeconds = fadeSeconds,
                normalizeVolume = normalizeVolume,
                onFadeSecondsChange = viewModel::setFadeSeconds,
                onNormalizeVolumeChange = viewModel::setNormalizeVolume,
                onDismiss = { showAudioSettings = false },
            )
        }
    }
}
