package com.example.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.data.model.Song
import com.example.ui.components.AddSongToPlaylistSheet
import com.example.ui.components.MiniPlayerBar
import com.example.ui.screens.AlbumDetailScreen
import com.example.ui.screens.AlbumsScreen
import com.example.ui.screens.ArtistDetailScreen
import com.example.ui.screens.ArtistsScreen
import com.example.ui.screens.EqualizerScreen
import com.example.ui.screens.FavoritesScreen
import com.example.ui.screens.NowPlayingScreen
import com.example.ui.screens.PermissionScreen
import com.example.ui.screens.PlaylistDetailScreen
import com.example.ui.screens.PlaylistsScreen
import com.example.ui.screens.SongsScreen
import kotlinx.serialization.Serializable

@Serializable
data object SongsRoute

@Serializable
data object AlbumsRoute

@Serializable
data object ArtistsRoute

@Serializable
data object PlaylistsRoute

@Serializable
data object FavoritesRoute

@Serializable
data class PlaylistDetailRoute(val playlistId: Long)

@Serializable
data class AlbumDetailRoute(val albumKey: String)

@Serializable
data class ArtistDetailRoute(val artistKey: String)

private data class BottomNavTab(
    val label: String,
    val route: Any,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

@Composable
fun ResonanceApp(
    viewModel: MusicViewModel = viewModel(),
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val hasAudioPermission by viewModel.hasAudioPermission.collectAsStateWithLifecycle()
    val allSongs by viewModel.allSongs.collectAsStateWithLifecycle()
    val filteredSongs by viewModel.filteredSongs.collectAsStateWithLifecycle()
    val isScanning by viewModel.isScanning.collectAsStateWithLifecycle()
    val isPullRefreshing by viewModel.isPullRefreshing.collectAsStateWithLifecycle()
    val isUsingSampleTracks by viewModel.isUsingSampleTracks.collectAsStateWithLifecycle()
    val hideShortAudio by viewModel.hideShortAudio.collectAsStateWithLifecycle()
    val hiddenShortAudioCount by viewModel.hiddenShortAudioCount.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val sortPrefs by viewModel.sortPreferences.collectAsStateWithLifecycle()
    val favoriteIds by viewModel.favoriteIds.collectAsStateWithLifecycle()
    val favoriteSongs by viewModel.favoriteSongs.collectAsStateWithLifecycle()
    val recentlyPlayedSongs by viewModel.recentlyPlayedSongs.collectAsStateWithLifecycle()
    val mostPlayedSongs by viewModel.mostPlayedSongs.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val albums by viewModel.albums.collectAsStateWithLifecycle()
    val artists by viewModel.artists.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val equalizerState by viewModel.equalizerState.collectAsStateWithLifecycle()
    val lyricsState by viewModel.lyricsState.collectAsStateWithLifecycle()
    val fetchLyricsOnline by viewModel.fetchLyricsOnline.collectAsStateWithLifecycle()
    val lyricsFolderUri by viewModel.lyricsFolderUri.collectAsStateWithLifecycle()

    var hasAskedPermission by rememberSaveable { mutableStateOf(false) }
    var permanentlyDenied by rememberSaveable { mutableStateOf(false) }
    var showNowPlaying by rememberSaveable { mutableStateOf(false) }
    var showEqualizer by rememberSaveable { mutableStateOf(false) }
    var songToAddToPlaylist by remember { mutableStateOf<Song?>(null) }

    val audioPermission = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
    }

    val permissionsToRequest = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(Manifest.permission.READ_MEDIA_AUDIO, Manifest.permission.POST_NOTIFICATIONS)
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    fun checkPermissionState() {
        val granted = isAudioPermissionGranted(context, audioPermission)
        viewModel.onAudioPermissionStatusChanged(granted)
        if (!granted && hasAskedPermission) {
            val activity = context as? Activity
            val shouldShow = activity?.let {
                ActivityCompat.shouldShowRequestPermissionRationale(it, audioPermission)
            } ?: true
            permanentlyDenied = !shouldShow
        } else if (granted) {
            permanentlyDenied = false
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        hasAskedPermission = true
        val granted = results[audioPermission] == true || isAudioPermissionGranted(context, audioPermission)
        viewModel.onAudioPermissionStatusChanged(granted)
        if (!granted) {
            val activity = context as? Activity
            val shouldShow = activity?.let {
                ActivityCompat.shouldShowRequestPermissionRationale(it, audioPermission)
            } ?: true
            permanentlyDenied = !shouldShow
        } else {
            permanentlyDenied = false
        }
    }

    LaunchedEffect(Unit) {
        val initiallyGranted = isAudioPermissionGranted(context, audioPermission)
        viewModel.onAudioPermissionStatusChanged(initiallyGranted)
        if (!initiallyGranted && !hasAskedPermission) {
            hasAskedPermission = true
            permissionLauncher.launch(permissionsToRequest)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                checkPermissionState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    if (!hasAudioPermission) {
        PermissionScreen(
            permanentlyDenied = permanentlyDenied,
            onRequestPermission = {
                hasAskedPermission = true
                permissionLauncher.launch(permissionsToRequest)
            },
            onOpenSettings = {
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", context.packageName, null)
                }
                context.startActivity(intent)
            },
            modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars),
        )
        return
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val tabs = remember {
        listOf(
            BottomNavTab(
                label = "Songs",
                route = SongsRoute,
                selectedIcon = Icons.Filled.MusicNote,
                unselectedIcon = Icons.Outlined.MusicNote,
                testTag = "nav_songs",
            ),
            BottomNavTab(
                label = "Albums",
                route = AlbumsRoute,
                selectedIcon = Icons.Filled.Album,
                unselectedIcon = Icons.Outlined.Album,
                testTag = "nav_albums",
            ),
            BottomNavTab(
                label = "Artists",
                route = ArtistsRoute,
                selectedIcon = Icons.Filled.Person,
                unselectedIcon = Icons.Outlined.Person,
                testTag = "nav_artists",
            ),
            BottomNavTab(
                label = "Playlists",
                route = PlaylistsRoute,
                selectedIcon = Icons.AutoMirrored.Filled.QueueMusic,
                unselectedIcon = Icons.AutoMirrored.Outlined.QueueMusic,
                testTag = "nav_playlists",
            ),
            BottomNavTab(
                label = "Favorites",
                route = FavoritesRoute,
                selectedIcon = Icons.Filled.Favorite,
                unselectedIcon = Icons.Outlined.FavoriteBorder,
                testTag = "nav_favorites",
            ),
        )
    }

    fun navigateToTab(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.statusBars,
            bottomBar = {
                if (!useNavigationRail) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding(),
                    ) {
                        AnimatedVisibility(
                            visible = playbackState.currentSong != null,
                            enter = slideInVertically { it } + fadeIn(),
                            exit = slideOutVertically { it } + fadeOut(),
                        ) {
                            playbackState.currentSong?.let { activeSong ->
                                MiniPlayerBar(
                                    song = activeSong,
                                    isPlaying = playbackState.isPlaying,
                                    currentPositionMs = playbackState.currentPositionMs,
                                    durationMs = playbackState.durationMs,
                                    onClick = { showNowPlaying = true },
                                    onTogglePlayPause = viewModel::togglePlayPause,
                                    onSkipNext = viewModel::skipNext,
                                )
                            }
                        }

                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        ) {
                            tabs.forEach { tab ->
                                val selected = when (tab.route) {
                                    is SongsRoute -> currentDestination?.hasRoute<SongsRoute>() == true
                                    is AlbumsRoute -> currentDestination?.hasRoute<AlbumsRoute>() == true ||
                                        currentDestination?.hasRoute<AlbumDetailRoute>() == true
                                    is ArtistsRoute -> currentDestination?.hasRoute<ArtistsRoute>() == true ||
                                        currentDestination?.hasRoute<ArtistDetailRoute>() == true
                                    is PlaylistsRoute -> currentDestination?.hasRoute<PlaylistsRoute>() == true ||
                                        currentDestination?.hasRoute<PlaylistDetailRoute>() == true
                                    is FavoritesRoute -> currentDestination?.hasRoute<FavoritesRoute>() == true
                                    else -> false
                                }
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToTab(tab.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label,
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = tab.label,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    modifier = Modifier.testTag(tab.testTag),
                                )
                            }
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = innerPadding.calculateTopPadding()),
            ) {
                if (useNavigationRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .fillMaxHeight()
                            .navigationBarsPadding(),
                    ) {
                        Spacer(modifier = Modifier.padding(top = 12.dp))
                        tabs.forEach { tab ->
                            val selected = when (tab.route) {
                                is SongsRoute -> currentDestination?.hasRoute<SongsRoute>() == true
                                is AlbumsRoute -> currentDestination?.hasRoute<AlbumsRoute>() == true ||
                                    currentDestination?.hasRoute<AlbumDetailRoute>() == true
                                is ArtistsRoute -> currentDestination?.hasRoute<ArtistsRoute>() == true ||
                                    currentDestination?.hasRoute<ArtistDetailRoute>() == true
                                is PlaylistsRoute -> currentDestination?.hasRoute<PlaylistsRoute>() == true ||
                                    currentDestination?.hasRoute<PlaylistDetailRoute>() == true
                                is FavoritesRoute -> currentDestination?.hasRoute<FavoritesRoute>() == true
                                else -> false
                            }
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    val contentBottomPadding = PaddingValues(
                        bottom = if (useNavigationRail && playbackState.currentSong != null) {
                            92.dp
                        } else {
                            innerPadding.calculateBottomPadding()
                        },
                    )

                    NavHost(
                        navController = navController,
                        startDestination = SongsRoute,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        composable<SongsRoute> {
                            SongsScreen(
                                songs = filteredSongs,
                                recentlyPlayed = recentlyPlayedSongs,
                                mostPlayed = mostPlayedSongs,
                                totalLibraryCount = allSongs.size,
                                isScanning = isScanning,
                                isRefreshing = isPullRefreshing,
                                isUsingSampleTracks = isUsingSampleTracks,
                                hideShortAudio = hideShortAudio,
                                hiddenShortAudioCount = hiddenShortAudioCount,
                                fetchLyricsOnline = fetchLyricsOnline,
                                lyricsFolderUri = lyricsFolderUri,
                                searchQuery = searchQuery,
                                sortPreferences = sortPrefs,
                                currentSongId = playbackState.currentSong?.id,
                                isPlaying = playbackState.isPlaying,
                                favoriteIds = favoriteIds,
                                bottomContentPadding = contentBottomPadding,
                                onSearchQueryChange = viewModel::updateSearchQuery,
                                onSelectSortOption = viewModel::selectSortOption,
                                onToggleSortDirection = viewModel::toggleSortDirection,
                                onToggleHideShortAudio = viewModel::setHideShortAudio,
                                onToggleFetchLyricsOnline = viewModel::setFetchLyricsOnline,
                                onSelectLyricsFolderUri = viewModel::setLyricsFolderUri,
                                onClearHistory = viewModel::clearPlayHistory,
                                onRefreshLibrary = { viewModel.refreshLibrary(userInitiated = true) },
                                onSongClick = { song -> viewModel.playSong(song, filteredSongs) },
                                onHistorySongClick = { song, queue -> viewModel.playSong(song, queue) },
                                onPlayAll = { viewModel.playQueue(filteredSongs, shuffle = false) },
                                onShuffleAll = { viewModel.playQueue(filteredSongs, shuffle = true) },
                                onToggleFavorite = viewModel::toggleFavorite,
                                onPlayNext = viewModel::playNext,
                                onAddToQueue = viewModel::addToQueue,
                                onAddToPlaylist = { song -> songToAddToPlaylist = song },
                            )
                        }

                        composable<AlbumsRoute> {
                            AlbumsScreen(
                                albums = albums,
                                bottomContentPadding = contentBottomPadding,
                                onOpenAlbum = { album ->
                                    navController.navigate(AlbumDetailRoute(album.key))
                                },
                            )
                        }

                        composable<AlbumDetailRoute> { backStackEntry ->
                            val route = backStackEntry.toRoute<AlbumDetailRoute>()
                            val album = albums.firstOrNull { it.key == route.albumKey }
                            if (album == null) {
                                LaunchedEffect(Unit) {
                                    navController.popBackStack()
                                }
                            } else {
                                AlbumDetailScreen(
                                    album = album,
                                    currentSongId = playbackState.currentSong?.id,
                                    isPlaying = playbackState.isPlaying,
                                    favoriteIds = favoriteIds,
                                    bottomContentPadding = contentBottomPadding,
                                    onBack = { navController.popBackStack() },
                                    onPlayAll = { viewModel.playQueue(album.songs, shuffle = false) },
                                    onShuffleAll = { viewModel.playQueue(album.songs, shuffle = true) },
                                    onSongClick = { song -> viewModel.playSong(song, album.songs) },
                                    onToggleFavorite = viewModel::toggleFavorite,
                                    onPlayNext = viewModel::playNext,
                                    onAddToQueue = viewModel::addToQueue,
                                    onAddToPlaylist = { song -> songToAddToPlaylist = song },
                                )
                            }
                        }

                        composable<ArtistsRoute> {
                            ArtistsScreen(
                                artists = artists,
                                bottomContentPadding = contentBottomPadding,
                                onOpenArtist = { artist ->
                                    navController.navigate(ArtistDetailRoute(artist.key))
                                },
                            )
                        }

                        composable<ArtistDetailRoute> { backStackEntry ->
                            val route = backStackEntry.toRoute<ArtistDetailRoute>()
                            val artist = artists.firstOrNull { it.key == route.artistKey }
                            if (artist == null) {
                                LaunchedEffect(Unit) {
                                    navController.popBackStack()
                                }
                            } else {
                                ArtistDetailScreen(
                                    artist = artist,
                                    currentSongId = playbackState.currentSong?.id,
                                    isPlaying = playbackState.isPlaying,
                                    favoriteIds = favoriteIds,
                                    bottomContentPadding = contentBottomPadding,
                                    onBack = { navController.popBackStack() },
                                    onPlayAll = { viewModel.playQueue(artist.songs, shuffle = false) },
                                    onShuffleAll = { viewModel.playQueue(artist.songs, shuffle = true) },
                                    onSongClick = { song -> viewModel.playSong(song, artist.songs) },
                                    onToggleFavorite = viewModel::toggleFavorite,
                                    onPlayNext = viewModel::playNext,
                                    onAddToQueue = viewModel::addToQueue,
                                    onAddToPlaylist = { song -> songToAddToPlaylist = song },
                                )
                            }
                        }

                        composable<PlaylistsRoute> {
                            PlaylistsScreen(
                                playlists = playlists,
                                allSongs = allSongs,
                                bottomContentPadding = contentBottomPadding,
                                onCreatePlaylist = { name -> viewModel.createPlaylist(name) },
                                onRenamePlaylist = viewModel::renamePlaylist,
                                onDeletePlaylist = viewModel::deletePlaylist,
                                onOpenPlaylist = { playlist ->
                                    navController.navigate(PlaylistDetailRoute(playlist.id))
                                },
                            )
                        }

                        composable<PlaylistDetailRoute> { backStackEntry ->
                            val route = backStackEntry.toRoute<PlaylistDetailRoute>()
                            val playlist = playlists.firstOrNull { it.id == route.playlistId }
                            if (playlist == null) {
                                LaunchedEffect(Unit) {
                                    navController.popBackStack()
                                }
                            } else {
                                val playlistSongs = remember(playlist, allSongs) {
                                    viewModel.resolvePlaylistSongs(playlist, allSongs)
                                }
                                PlaylistDetailScreen(
                                    playlist = playlist,
                                    playlistSongs = playlistSongs,
                                    allLibrarySongs = allSongs,
                                    currentSongId = playbackState.currentSong?.id,
                                    isPlaying = playbackState.isPlaying,
                                    favoriteIds = favoriteIds,
                                    bottomContentPadding = contentBottomPadding,
                                    onBack = { navController.popBackStack() },
                                    onPlayAll = { viewModel.playQueue(playlistSongs, shuffle = false) },
                                    onShuffleAll = { viewModel.playQueue(playlistSongs, shuffle = true) },
                                    onSongClick = { song -> viewModel.playSong(song, playlistSongs) },
                                    onToggleFavorite = viewModel::toggleFavorite,
                                    onAddSongs = { songIds ->
                                        viewModel.addSongsToPlaylist(playlist.id, songIds)
                                    },
                                    onRemoveSong = { songId ->
                                        viewModel.removeSongFromPlaylist(playlist.id, songId)
                                    },
                                    onPlayNext = viewModel::playNext,
                                    onAddToQueue = viewModel::addToQueue,
                                    onAddToOtherPlaylist = { song -> songToAddToPlaylist = song },
                                    onRenamePlaylist = { newName ->
                                        viewModel.renamePlaylist(playlist.id, newName)
                                    },
                                    onDeletePlaylist = {
                                        viewModel.deletePlaylist(playlist.id)
                                        navController.popBackStack()
                                    },
                                )
                            }
                        }

                        composable<FavoritesRoute> {
                            FavoritesScreen(
                                favoriteSongs = favoriteSongs,
                                currentSongId = playbackState.currentSong?.id,
                                isPlaying = playbackState.isPlaying,
                                bottomContentPadding = contentBottomPadding,
                                onSongClick = { song -> viewModel.playSong(song, favoriteSongs) },
                                onPlayAll = { viewModel.playQueue(favoriteSongs, shuffle = false) },
                                onShuffleAll = { viewModel.playQueue(favoriteSongs, shuffle = true) },
                                onToggleFavorite = viewModel::toggleFavorite,
                                onPlayNext = viewModel::playNext,
                                onAddToQueue = viewModel::addToQueue,
                                onAddToPlaylist = { song -> songToAddToPlaylist = song },
                            )
                        }
                    }

                    if (useNavigationRail && playbackState.currentSong != null) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(bottom = 8.dp),
                        ) {
                            playbackState.currentSong?.let { activeSong ->
                                MiniPlayerBar(
                                    song = activeSong,
                                    isPlaying = playbackState.isPlaying,
                                    currentPositionMs = playbackState.currentPositionMs,
                                    durationMs = playbackState.durationMs,
                                    onClick = { showNowPlaying = true },
                                    onTogglePlayPause = viewModel::togglePlayPause,
                                    onSkipNext = viewModel::skipNext,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Full-screen Now Playing overlay
        AnimatedVisibility(
            visible = showNowPlaying && playbackState.currentSong != null,
            enter = slideInVertically(
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                initialOffsetY = { it },
            ) + fadeIn(),
            exit = slideOutVertically(
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                targetOffsetY = { it },
            ) + fadeOut(),
        ) {
            val currentSong = playbackState.currentSong
            if (currentSong != null) {
                NowPlayingScreen(
                    playbackState = playbackState,
                    lyricsState = lyricsState,
                    isFavorite = favoriteIds.contains(currentSong.id),
                    equalizerEnabled = equalizerState.enabled,
                    onCollapse = { showNowPlaying = false },
                    onTogglePlayPause = viewModel::togglePlayPause,
                    onSeekTo = viewModel::seekTo,
                    onSkipNext = viewModel::skipNext,
                    onSkipPrevious = viewModel::skipPrevious,
                    onToggleShuffle = viewModel::toggleShuffle,
                    onCycleRepeat = viewModel::cycleRepeatMode,
                    onToggleFavorite = { viewModel.toggleFavorite(currentSong.id) },
                    onAddToPlaylist = { song -> songToAddToPlaylist = song },
                    onSelectSleepTimer = viewModel::setSleepTimer,
                    onPlaybackSpeedChange = viewModel::setPlaybackSpeed,
                    onOpenEqualizer = { showEqualizer = true },
                    onJumpToQueueIndex = viewModel::jumpToQueueIndex,
                    onMoveQueueItem = viewModel::moveQueueItem,
                    onRemoveQueueItem = viewModel::removeQueueItem,
                )
            }
        }

        // Full-screen Equalizer overlay opened from Now Playing menu
        AnimatedVisibility(
            visible = showEqualizer,
            enter = slideInHorizontally(
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                initialOffsetX = { it },
            ) + fadeIn(),
            exit = slideOutHorizontally(
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                targetOffsetX = { it },
            ) + fadeOut(),
        ) {
            EqualizerScreen(
                state = equalizerState,
                onBack = { showEqualizer = false },
                onToggleEnabled = viewModel::setEqualizerEnabled,
                onSelectPreset = viewModel::selectEqualizerPreset,
                onBandLevelChange = viewModel::setEqualizerBandLevel,
                onBassBoostChange = viewModel::setBassBoostStrength,
                onReset = viewModel::resetEqualizer,
            )
        }

        songToAddToPlaylist?.let { targetSong ->
            AddSongToPlaylistSheet(
                song = targetSong,
                playlists = playlists,
                onDismiss = { songToAddToPlaylist = null },
                onSelectPlaylist = { playlist ->
                    viewModel.addSongToPlaylist(playlist.id, targetSong.id)
                },
                onCreateNewPlaylist = { newName ->
                    viewModel.createPlaylist(newName, initialSongId = targetSong.id)
                },
            )
        }
    }
}

private fun isAudioPermissionGranted(context: Context, permission: String): Boolean {
    return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}
