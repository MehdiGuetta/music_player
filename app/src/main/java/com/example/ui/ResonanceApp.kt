package com.example.ui

import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.State
import androidx.compose.ui.draw.drawWithContent
import com.example.ui.screens.SearchTab
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.HomeScreen
import com.example.data.model.songFolderKey
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.filled.Home
import androidx.activity.result.IntentSenderRequest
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
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import com.example.data.model.AlbumGroup
import com.example.data.model.ArtistGroup
import com.example.data.model.Playlist
import com.example.data.model.Song
import androidx.compose.runtime.CompositionLocalProvider
import com.example.data.model.LrcParser
import com.example.data.model.LyricLine
import com.example.ui.components.AddSongToPlaylistSheet
import com.example.ui.components.AudioSettingsSheet
import com.example.ui.components.ClipShareSheet
import com.example.ui.components.EditLyricsSheet
import com.example.ui.components.FloatingNavBar
import com.example.ui.components.FloatingNavItem
import com.example.ui.components.LocalOpenSongMenu
import com.example.ui.components.LyricsToolsSheet
import com.example.ui.components.MiniPlayerBar
import com.example.ui.components.SaveQueueDialog
import com.example.ui.components.SongDetailsDialog
import com.example.ui.components.SongMenuActions
import com.example.ui.components.SongMenuSheet
import com.example.ui.components.SpeedPitchSheet
import com.example.ui.components.rememberArtworkColor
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
import com.example.ui.screens.RecentlyPlayedScreen
import com.example.ui.screens.SongsScreen
import kotlinx.serialization.Serializable

@Serializable
data object HomeRoute

@Serializable
data class SearchRoute(val query: String = "", val tab: String = "ALL")

@Serializable
data object SongsRoute

@Serializable
data object RecentlyPlayedRoute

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
internal fun ResonanceAppContent(
    viewModel: MusicViewModel,
    onOpenMoreSettings: () -> Unit,
    onEditSongInfo: (Song) -> Unit,
    launchRequest: WidgetLaunchRequest = WidgetLaunchRequest(),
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
    val albumInfoMap by viewModel.albumInfo.collectAsStateWithLifecycle()
    val albumInfoSearch by viewModel.albumInfoSearch.collectAsStateWithLifecycle()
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
    val fadeSeconds by viewModel.fadeSeconds.collectAsStateWithLifecycle()
    val normalizeVolume by viewModel.normalizeVolume.collectAsStateWithLifecycle()
    val lyricsOffsetMs by viewModel.currentLyricsOffsetMs.collectAsStateWithLifecycle()
    val lyricsSearchState by viewModel.lyricsCandidates.collectAsStateWithLifecycle()
    val recentSearches by viewModel.recentSearches.collectAsStateWithLifecycle()
    val pendingFolder by viewModel.pendingFolder.collectAsStateWithLifecycle()
    var songPendingDelete by remember { mutableStateOf<Song?>(null) }
    val deleteLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        val song = songPendingDelete
        if (result.resultCode == Activity.RESULT_OK && song != null) viewModel.onSongDeleted(song)
        songPendingDelete = null
    }

    var hasAskedPermission by rememberSaveable { mutableStateOf(false) }
    var permanentlyDenied by rememberSaveable { mutableStateOf(false) }
    var showNowPlaying by rememberSaveable { mutableStateOf(false) }
    var openLyricsRequestCount by rememberSaveable { mutableIntStateOf(0) }
    var showEqualizer by rememberSaveable { mutableStateOf(false) }
    var songToAddToPlaylist by remember { mutableStateOf<Song?>(null) }

    LaunchedEffect(launchRequest.sequence) {
        if (launchRequest.sequence > 0) {
            if (launchRequest.openNowPlaying) {
                showNowPlaying = true
            }
            if (launchRequest.openLyrics) {
                showNowPlaying = true
                openLyricsRequestCount++
            }
        }
    }

    var menuSong by remember { mutableStateOf<Song?>(null) }
    var menuRemoveFromPlaylist by remember { mutableStateOf<((String) -> Unit)?>(null) }
    var speedSheetOpen by remember { mutableStateOf(false) }
    var audioSheetOpen by remember { mutableStateOf(false) }
    var saveQueueDialogOpen by remember { mutableStateOf(false) }
    var lyricsToolsSong by remember { mutableStateOf<Song?>(null) }
    var editLyricsSong by remember { mutableStateOf<Song?>(null) }
    var editLyricsInitialText by remember { mutableStateOf("") }
    var detailsSong by remember { mutableStateOf<Song?>(null) }
    var clipShareSong by remember { mutableStateOf<Song?>(null) }
    var clipShareSynced by remember { mutableStateOf<List<LyricLine>>(emptyList()) }
    var clipSharePlain by remember { mutableStateOf<List<String>>(emptyList()) }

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
            when (event) {
                Lifecycle.Event.ON_START -> viewModel.setAppInForeground(true)
                Lifecycle.Event.ON_RESUME -> checkPermissionState()
                Lifecycle.Event.ON_STOP -> viewModel.setAppInForeground(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val isNowPlayingVisible = showNowPlaying && playbackState.currentSong != null && !showEqualizer
    LaunchedEffect(isNowPlayingVisible) {
        viewModel.setNowPlayingVisible(isNowPlayingVisible)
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
            modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing),
        )
        return
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val tabs = remember {
        listOf(
            BottomNavTab(
                label = "Home",
                route = HomeRoute,
                selectedIcon = Icons.Filled.Home,
                unselectedIcon = Icons.Outlined.Home,
                testTag = "nav_home",
            ),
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

    val onOpenNowPlaying = remember { { showNowPlaying = true } }
    val onCollapseNowPlaying = remember { { showNowPlaying = false } }
    val onOpenEqualizer = remember { { showEqualizer = true } }
    val onCloseEqualizer = remember { { showEqualizer = false } }
    val onAddToPlaylistRequest = remember { { song: Song -> songToAddToPlaylist = song } }
    val onRefreshLibrary = remember(viewModel) { { viewModel.refreshLibrary(userInitiated = true) } }
    val onHistorySongClick = remember(viewModel) {
        { song: Song, queue: List<Song> -> viewModel.playSong(song, queue) }
    }
    val onCreatePlaylist = remember(viewModel) { { name: String -> viewModel.createPlaylist(name) } }
    val onNavigateBack = remember(navController) { { navController.popBackStack(); Unit } }
    val onOpenRecentlyPlayed = remember(navController) {
        { navController.navigate(RecentlyPlayedRoute) }
    }
    val onOpenFavorites = remember(navController) {
        { navController.navigate(FavoritesRoute) }
    }
    val onOpenAlbum = remember(navController) {
        { album: AlbumGroup -> navController.navigate(AlbumDetailRoute(album.key)) }
    }
    val onOpenArtist = remember(navController) {
        { artist: ArtistGroup -> navController.navigate(ArtistDetailRoute(artist.key)) }
    }
    val onOpenPlaylist = remember(navController) {
        { playlist: Playlist -> navController.navigate(PlaylistDetailRoute(playlist.id)) }
    }

    val navBarItemColors = NavigationBarItemDefaults.colors(
        selectedIconColor = MaterialTheme.colorScheme.primary,
        selectedTextColor = MaterialTheme.colorScheme.primary,
        indicatorColor = Color.Transparent,
        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    val navRailItemColors = NavigationRailItemDefaults.colors(
        selectedIconColor = MaterialTheme.colorScheme.primary,
        selectedTextColor = MaterialTheme.colorScheme.primary,
        indicatorColor = Color.Transparent,
        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    val isTabSelected: (Any) -> Boolean = { route ->
        when (route) {
            is HomeRoute -> currentDestination?.hasRoute<HomeRoute>() == true ||
                currentDestination?.hasRoute<SearchRoute>() == true
            is SongsRoute -> currentDestination?.hasRoute<SongsRoute>() == true ||
                currentDestination?.hasRoute<RecentlyPlayedRoute>() == true
            is AlbumsRoute -> currentDestination?.hasRoute<AlbumsRoute>() == true ||
                currentDestination?.hasRoute<AlbumDetailRoute>() == true
            is ArtistsRoute -> currentDestination?.hasRoute<ArtistsRoute>() == true ||
                currentDestination?.hasRoute<ArtistDetailRoute>() == true
            is PlaylistsRoute -> currentDestination?.hasRoute<PlaylistsRoute>() == true ||
                currentDestination?.hasRoute<PlaylistDetailRoute>() == true ||
                currentDestination?.hasRoute<FavoritesRoute>() == true
            else -> false
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        // While Now Playing fully covers the app, the screens behind it are not drawn at all
        val nowPlayingDrag = remember { mutableFloatStateOf(0f) }
        val nowPlayingSheet = remember { mutableStateOf<State<Float>?>(null) }

        Scaffold(
            modifier = Modifier.drawWithContent {
                val covered = (nowPlayingSheet.value?.value ?: 0f) >= 1f && nowPlayingDrag.floatValue <= 0f
                if (!covered) drawContent()
            },
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding),
            ) {
                if (useNavigationRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.background,
                        windowInsets = WindowInsets(0, 0, 0, 0),
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        Spacer(modifier = Modifier.padding(top = 12.dp))
                        tabs.forEach { tab ->
                            val selected = isTabSelected(tab.route)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                alwaysShowLabel = false,
                                colors = navRailItemColors,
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
                    VerticalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                ) {
                    val isSearchScreen = currentDestination?.hasRoute<SearchRoute>() == true
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    ) {
                        val hasMiniPlayer = playbackState.currentSong != null
                        // Kept in a state so a change does not make NavHost rebuild its whole graph
                        val contentBottomPadding by rememberUpdatedState(
                            if (useNavigationRail || isSearchScreen) {
                                PaddingValues(0.dp)
                            } else {
                                PaddingValues(bottom = 12.dp + 64.dp + if (hasMiniPlayer) 68.dp else 0.dp)
                            },
                        )
                        val openSongMenu: (Song, ((String) -> Unit)?) -> Unit = remember {
                            { song, removeCb ->
                                menuSong = song
                                menuRemoveFromPlaylist = removeCb
                            }
                        }

                        CompositionLocalProvider(LocalOpenSongMenu provides openSongMenu) {
                            NavHost(
                                navController = navController,
                                startDestination = HomeRoute,
                                modifier = Modifier.fillMaxSize(),
                                enterTransition = navEnter,
                                exitTransition = navExit,
                                popEnterTransition = navPopEnter,
                                popExitTransition = navPopExit,
                            ) {
                            composable<HomeRoute> {
                                HomeScreen(
                                    allSongs = allSongs,
                                    recentlyPlayed = recentlyPlayedSongs,
                                    mostPlayed = mostPlayedSongs,
                                    albums = albums,
                                    bottomContentPadding = contentBottomPadding,
                                    onOpenSearch = { navController.navigate(SearchRoute()) },
                                    onOpenHistory = onOpenRecentlyPlayed,
                                    onOpenFavorites = onOpenFavorites,
                                    onOpenMoreSettings = onOpenMoreSettings,
                                    onPlayQueue = { songs, shuffle -> viewModel.playQueue(songs, shuffle) },
                                    onPlaySong = { song, queue -> viewModel.playSong(song, queue) },
                                    onOpenAlbum = onOpenAlbum,
                                )
                            }

                            composable<SearchRoute> { backStackEntry ->
                                val route = backStackEntry.toRoute<SearchRoute>()
                                SearchScreen(
                                    initialQuery = route.query,
                                    initialTab = SearchTab.entries.firstOrNull { it.name == route.tab } ?: SearchTab.ALL,
                                    allSongs = allSongs,
                                    albums = albums,
                                    artists = artists,
                                    playlists = playlists,
                                    recentSearches = recentSearches,
                                    currentSongId = playbackState.currentSong?.id,
                                    isPlaying = playbackState.isPlaying,
                                    favoriteIds = favoriteIds,
                                    bottomContentPadding = contentBottomPadding,
                                    onBack = onNavigateBack,
                                    onPlaySong = { song, queue -> viewModel.playSong(song, queue) },
                                    onOpenAlbum = onOpenAlbum,
                                    onOpenArtist = onOpenArtist,
                                    onOpenPlaylist = onOpenPlaylist,
                                    onSaveRecentSearch = viewModel::addRecentSearch,
                                    onRemoveRecentSearch = viewModel::removeRecentSearch,
                                    onClearRecentSearches = viewModel::clearRecentSearches,
                                    onToggleFavorite = viewModel::toggleFavorite,
                                    onPlayNext = viewModel::playNext,
                                    onAddToQueue = viewModel::addToQueue,
                                    onAddToPlaylist = onAddToPlaylistRequest,
                                )
                            }

                            composable<SongsRoute> {
                                val onSongsClick = remember(filteredSongs, viewModel) {
                                    { song: Song -> viewModel.playSong(song, filteredSongs) }
                                }
                                val onPlayAllSongs = remember(filteredSongs, viewModel) {
                                    { viewModel.playQueue(filteredSongs, shuffle = false) }
                                }
                                val onShuffleAllSongs = remember(filteredSongs, viewModel) {
                                    { viewModel.playQueue(filteredSongs, shuffle = true) }
                                }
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
                                    onRefreshLibrary = onRefreshLibrary,
                                    onSongClick = onSongsClick,
                                    onOpenRecentlyPlayed = onOpenRecentlyPlayed,
                                    onPlayAll = onPlayAllSongs,
                                    onOpenMoreSettings = onOpenMoreSettings,
                                    onOpenSearch = { navController.navigate(SearchRoute()) },
                                    pendingFolder = pendingFolder,
                                    onPendingFolderConsumed = viewModel::consumePendingFolder,
                                    onPlayMostPlayed = {
                                        viewModel.playQueue(mostPlayedSongs.map { it.song }, shuffle = false)
                                    },
                                    onShuffleAll = onShuffleAllSongs,
                                    onToggleFavorite = viewModel::toggleFavorite,
                                    onPlayNext = viewModel::playNext,
                                    onAddToQueue = viewModel::addToQueue,
                                    onAddToPlaylist = onAddToPlaylistRequest,
                                )
                            }

                            composable<RecentlyPlayedRoute> {
                                RecentlyPlayedScreen(
                                    recentlyPlayed = recentlyPlayedSongs,
                                    mostPlayed = mostPlayedSongs,
                                    currentSongId = playbackState.currentSong?.id,
                                    isPlaying = playbackState.isPlaying,
                                    favoriteIds = favoriteIds,
                                    bottomContentPadding = contentBottomPadding,
                                    onBack = onNavigateBack,
                                    onSongClick = onHistorySongClick,
                                    onPlayAll = viewModel::playQueue,
                                    onToggleFavorite = viewModel::toggleFavorite,
                                    onPlayNext = viewModel::playNext,
                                    onAddToQueue = viewModel::addToQueue,
                                    onAddToPlaylist = onAddToPlaylistRequest,
                                    onClearHistory = viewModel::clearPlayHistory,
                                )
                            }

                            composable<AlbumsRoute> {
                                AlbumsScreen(
                                    albums = albums,
                                    bottomContentPadding = contentBottomPadding,
                                    onOpenAlbum = onOpenAlbum,
                                    onPlayAlbum = { album -> viewModel.playQueue(album.songs, shuffle = false) },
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
                                    val onAlbumPlayAll = remember(album.songs, viewModel) {
                                        { viewModel.playQueue(album.songs, shuffle = false) }
                                    }
                                    val onAlbumShuffleAll = remember(album.songs, viewModel) {
                                        { viewModel.playQueue(album.songs, shuffle = true) }
                                    }
                                    val onAlbumSongClick = remember(album.songs, viewModel) {
                                        { song: Song -> viewModel.playSong(song, album.songs) }
                                    }
                                    AlbumDetailScreen(
                                        album = album,
                                        currentSongId = playbackState.currentSong?.id,
                                        isPlaying = playbackState.isPlaying,
                                        favoriteIds = favoriteIds,
                                        bottomContentPadding = contentBottomPadding,
                                        onBack = onNavigateBack,
                                        onPlayAll = onAlbumPlayAll,
                                        onShuffleAll = onAlbumShuffleAll,
                                        onSongClick = onAlbumSongClick,
                                        onToggleFavorite = viewModel::toggleFavorite,
                                        onPlayNext = viewModel::playNext,
                                        onAddToQueue = viewModel::addToQueue,
                                        onAddToPlaylist = onAddToPlaylistRequest,
                                        moreByArtist = albums.filter {
                                            it.key != album.key && it.artist.equals(album.artist, ignoreCase = true)
                                        },
                                        onOpenAlbum = onOpenAlbum,
                                        onOpenArtist = artists.firstOrNull { artist ->
                                            artist.name.equals(album.artist, ignoreCase = true)
                                        }?.let { artist -> { onOpenArtist(artist) } },
                                        onQueueAll = { album.songs.forEach(viewModel::addToQueue) },
                                        // Insert in reverse so the album keeps its order after the current song
                                        onPlayAllNext = { album.songs.asReversed().forEach(viewModel::playNext) },
                                        albumInfo = albumInfoMap[album.key],
                                        albumInfoSearch = if (albumInfoSearch.albumKey == album.key) {
                                            albumInfoSearch
                                        } else {
                                            com.example.data.model.AlbumInfoSearchState()
                                        },
                                        onSearchAlbumInfo = { query -> viewModel.searchAlbumInfo(album, query) },
                                        onChooseAlbumInfo = { candidate -> viewModel.chooseAlbumInfo(album.key, candidate) },
                                        onClearAlbumInfo = { viewModel.clearAlbumInfo(album.key) },
                                        onCloseAlbumInfoSearch = viewModel::resetAlbumInfoSearch,
                                    )
                                }
                            }

                            composable<ArtistsRoute> {
                                ArtistsScreen(
                                    artists = artists,
                                    bottomContentPadding = contentBottomPadding,
                                    onOpenArtist = onOpenArtist,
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
                                    val onArtistPlayAll = remember(artist.songs, viewModel) {
                                        { viewModel.playQueue(artist.songs, shuffle = false) }
                                    }
                                    val onArtistShuffleAll = remember(artist.songs, viewModel) {
                                        { viewModel.playQueue(artist.songs, shuffle = true) }
                                    }
                                    val onArtistSongClick = remember(artist.songs, viewModel) {
                                        { song: Song -> viewModel.playSong(song, artist.songs) }
                                    }
                                    ArtistDetailScreen(
                                        artist = artist,
                                        currentSongId = playbackState.currentSong?.id,
                                        isPlaying = playbackState.isPlaying,
                                        favoriteIds = favoriteIds,
                                        bottomContentPadding = contentBottomPadding,
                                        onBack = onNavigateBack,
                                        onPlayAll = onArtistPlayAll,
                                        onShuffleAll = onArtistShuffleAll,
                                        onSongClick = onArtistSongClick,
                                        onToggleFavorite = viewModel::toggleFavorite,
                                        onPlayNext = viewModel::playNext,
                                        onAddToQueue = viewModel::addToQueue,
                                        onAddToPlaylist = onAddToPlaylistRequest,
                                    )
                                }
                            }

                            composable<PlaylistsRoute> {
                                PlaylistsScreen(
                                    playlists = playlists,
                                    allSongs = allSongs,
                                    favoriteCount = favoriteSongs.size,
                                    bottomContentPadding = contentBottomPadding,
                                    onCreatePlaylist = onCreatePlaylist,
                                    onRenamePlaylist = viewModel::renamePlaylist,
                                    onDeletePlaylist = viewModel::deletePlaylist,
                                    onOpenFavorites = onOpenFavorites,
                                    onOpenPlaylist = onOpenPlaylist,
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
                                    val onPlaylistPlayAll = remember(playlistSongs, viewModel) {
                                        { viewModel.playQueue(playlistSongs, shuffle = false) }
                                    }
                                    val onPlaylistShuffleAll = remember(playlistSongs, viewModel) {
                                        { viewModel.playQueue(playlistSongs, shuffle = true) }
                                    }
                                    val onPlaylistSongClick = remember(playlistSongs, viewModel) {
                                        { song: Song -> viewModel.playSong(song, playlistSongs) }
                                    }
                                    val onAddSongsToPlaylist = remember(playlist.id, viewModel) {
                                        { songIds: List<String> ->
                                            viewModel.addSongsToPlaylist(playlist.id, songIds)
                                        }
                                    }
                                    val onRemoveSongFromPlaylist = remember(playlist.id, viewModel) {
                                        { songId: String ->
                                            viewModel.removeSongFromPlaylist(playlist.id, songId)
                                        }
                                    }
                                    val onRenameThisPlaylist = remember(playlist.id, viewModel) {
                                        { newName: String ->
                                            viewModel.renamePlaylist(playlist.id, newName)
                                        }
                                    }
                                    val onDeleteThisPlaylist = remember(playlist.id, viewModel, navController) {
                                        {
                                            viewModel.deletePlaylist(playlist.id)
                                            navController.popBackStack()
                                            Unit
                                        }
                                    }
                                    PlaylistDetailScreen(
                                        playlist = playlist,
                                        playlistSongs = playlistSongs,
                                        allLibrarySongs = allSongs,
                                        currentSongId = playbackState.currentSong?.id,
                                        isPlaying = playbackState.isPlaying,
                                        favoriteIds = favoriteIds,
                                        bottomContentPadding = contentBottomPadding,
                                        onBack = onNavigateBack,
                                        onPlayAll = onPlaylistPlayAll,
                                        onShuffleAll = onPlaylistShuffleAll,
                                        onSongClick = onPlaylistSongClick,
                                        onToggleFavorite = viewModel::toggleFavorite,
                                        onAddSongs = onAddSongsToPlaylist,
                                        onRemoveSong = onRemoveSongFromPlaylist,
                                        onPlayNext = viewModel::playNext,
                                        onAddToQueue = viewModel::addToQueue,
                                        onAddToOtherPlaylist = onAddToPlaylistRequest,
                                        onRenamePlaylist = onRenameThisPlaylist,
                                        onDeletePlaylist = onDeleteThisPlaylist,
                                    )
                                }
                            }

                            composable<FavoritesRoute> {
                                val onFavoriteSongClick = remember(favoriteSongs, viewModel) {
                                    { song: Song -> viewModel.playSong(song, favoriteSongs) }
                                }
                                val onFavoritePlayAll = remember(favoriteSongs, viewModel) {
                                    { viewModel.playQueue(favoriteSongs, shuffle = false) }
                                }
                                val onFavoriteShuffleAll = remember(favoriteSongs, viewModel) {
                                    { viewModel.playQueue(favoriteSongs, shuffle = true) }
                                }
                                FavoritesScreen(
                                    favoriteSongs = favoriteSongs,
                                    currentSongId = playbackState.currentSong?.id,
                                    isPlaying = playbackState.isPlaying,
                                    bottomContentPadding = contentBottomPadding,
                                    onBack = onNavigateBack,
                                    onSongClick = onFavoriteSongClick,
                                    onPlayAll = onFavoritePlayAll,
                                    onShuffleAll = onFavoriteShuffleAll,
                                    onToggleFavorite = viewModel::toggleFavorite,
                                    onPlayNext = viewModel::playNext,
                                    onAddToQueue = viewModel::addToQueue,
                                    onAddToPlaylist = onAddToPlaylistRequest,
                                )
                            }
                            }
                        }

                        if (!useNavigationRail && !isSearchScreen) {
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                AnimatedVisibility(
                                    visible = playbackState.currentSong != null,
                                    enter = Motion.barEnter,
                                    exit = Motion.barExit,
                                ) {
                                    playbackState.currentSong?.let { activeSong ->
                                        MiniPlayerBar(
                                            song = activeSong,
                                            isPlaying = playbackState.isPlaying,
                                            positionStateFlow = viewModel.playbackPositionState,
                                            onClick = onOpenNowPlaying,
                                            onTogglePlayPause = viewModel::togglePlayPause,
                                            onSkipNext = viewModel::skipNext,
                                            onSkipPrevious = viewModel::skipPrevious,
                                        )
                                    }
                                }

                                FloatingNavBar(
                                    items = tabs.map { tab ->
                                        val selected = isTabSelected(tab.route)
                                        FloatingNavItem(
                                            label = tab.label,
                                            icon = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            selected = selected,
                                            testTag = tab.testTag,
                                            onClick = { navigateToTab(tab.route) },
                                        )
                                    },
                                )
                            }
                        }
                    }

                    if (useNavigationRail && !isSearchScreen) {
                        AnimatedVisibility(
                            visible = playbackState.currentSong != null,
                            enter = Motion.barEnter,
                            exit = Motion.barExit,
                        ) {
                            playbackState.currentSong?.let { activeSong ->
                                MiniPlayerBar(
                                    song = activeSong,
                                    isPlaying = playbackState.isPlaying,
                                    positionStateFlow = viewModel.playbackPositionState,
                                    onClick = onOpenNowPlaying,
                                    onTogglePlayPause = viewModel::togglePlayPause,
                                    onSkipNext = viewModel::skipNext,
                                    onSkipPrevious = viewModel::skipPrevious,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Dim layer behind Now Playing: fades in and out with it, and lightens while the card
        // is dragged down. Lives here (not inside Now Playing) so it can never stay stuck.
        LaunchedEffect(showNowPlaying) {
            if (showNowPlaying) nowPlayingDrag.floatValue = 0f
        }
        AnimatedVisibility(
            visible = showNowPlaying && playbackState.currentSong != null,
            enter = fadeIn(tween(durationMillis = 320, easing = Motion.Standard)),
            exit = fadeOut(tween(durationMillis = 240, easing = Motion.Standard)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = 1f - nowPlayingDrag.floatValue }
                    .background(Color.Black.copy(alpha = 0.6f)),
            )
        }

        // Full-screen Now Playing overlay
        AnimatedVisibility(
            visible = showNowPlaying && playbackState.currentSong != null,
            enter = Motion.sheetEnter,
            exit = Motion.sheetExit,
        ) {
            val nowPlayingSheetProgress = rememberSheetProgress()
            DisposableEffect(nowPlayingSheetProgress) {
                nowPlayingSheet.value = nowPlayingSheetProgress
                onDispose { nowPlayingSheet.value = null }
            }
            val currentSong = playbackState.currentSong
            if (currentSong != null) {
                val onToggleCurrentFavorite = remember(currentSong.id, viewModel) {
                    { viewModel.toggleFavorite(currentSong.id) }
                }
                NowPlayingScreen(
                    sheetProgress = { nowPlayingSheetProgress.value },
                    onDragProgress = { nowPlayingDrag.floatValue = it },
                    playbackState = playbackState,
                    positionStateFlow = viewModel.playbackPositionState,
                    lyricsState = lyricsState,
                    isFavorite = favoriteIds.contains(currentSong.id),
                    equalizerEnabled = equalizerState.enabled,
                    onCollapse = onCollapseNowPlaying,
                    onTogglePlayPause = viewModel::togglePlayPause,
                    onSeekTo = viewModel::seekTo,
                    onSkipNext = viewModel::skipNext,
                    onSkipPrevious = viewModel::skipPrevious,
                    onToggleShuffle = viewModel::toggleShuffle,
                    onCycleRepeat = viewModel::cycleRepeatMode,
                    onToggleFavorite = onToggleCurrentFavorite,
                    onAddToPlaylist = onAddToPlaylistRequest,
                    onSelectSleepTimer = viewModel::setSleepTimer,
                    onPlaybackSpeedChange = viewModel::setPlaybackSpeed,
                    onOpenEqualizer = onOpenEqualizer,
                    onJumpToQueueIndex = viewModel::jumpToQueueIndex,
                    onMoveQueueItem = viewModel::moveQueueItem,
                    onRemoveQueueItem = viewModel::removeQueueItem,
                    openLyricsRequestCount = openLyricsRequestCount,
                    fadeSeconds = fadeSeconds,
                    normalizeVolume = normalizeVolume,
                    onFadeSecondsChange = viewModel::setFadeSeconds,
                    onNormalizeVolumeChange = viewModel::setNormalizeVolume,
                    lyricsOffsetMs = lyricsOffsetMs,
                    onLyricsOffsetChange = viewModel::setLyricsOffset,
                    lyricsSearchState = lyricsSearchState,
                    onSearchLyrics = viewModel::searchLyrics,
                    onChooseLyrics = viewModel::chooseLyrics,
                    onEditSongInfo = onEditSongInfo,
                    onSkipToPreviousTrack = viewModel::skipToPreviousTrack,
                    onPitchChange = viewModel::setPlaybackPitch,
                    onSaveQueue = viewModel::saveQueueAsPlaylist,
                    onClearQueue = {
                        onCollapseNowPlaying()
                        viewModel.clearQueue()
                    },
                    onClearUpcoming = viewModel::clearUpcoming,
                    onGoToAlbum = { song ->
                        val match = albums.firstOrNull { album -> album.songs.any { it.id == song.id } }
                            ?: albums.firstOrNull { album -> album.name.equals(song.album, ignoreCase = true) }
                        if (match != null) {
                            onCollapseNowPlaying()
                            navController.navigate(AlbumDetailRoute(match.key))
                        }
                    },
                    onGoToArtist = { song ->
                        val match = artists.firstOrNull { artist -> artist.songs.any { it.id == song.id } }
                            ?: artists.firstOrNull { artist -> artist.name.equals(song.artist, ignoreCase = true) }
                        if (match != null) {
                            onCollapseNowPlaying()
                            navController.navigate(ArtistDetailRoute(match.key))
                        }
                    },
                    onGoToAlbumArtist = { song ->
                        val name = song.albumArtist ?: song.artist
                        onCollapseNowPlaying()
                        val artist = artists.firstOrNull { it.name.equals(name, ignoreCase = true) }
                        if (artist != null) {
                            navController.navigate(ArtistDetailRoute(artist.key))
                        } else {
                            navController.navigate(SearchRoute(query = name, tab = SearchTab.ALBUM_ARTISTS.name))
                        }
                    },
                    onGoToFolder = { song ->
                        onCollapseNowPlaying()
                        viewModel.openFolder(songFolderKey(song))
                        navigateToTab(SongsRoute)
                    },
                    onSaveLyrics = viewModel::saveEditedLyrics,
                    onLoadLyricsText = viewModel::loadLyricsText,
                    sleepTimerRemainingFlow = viewModel.sleepTimerRemaining,
                    onDeleteSong = { song ->
                        songPendingDelete = song
                        viewModel.requestDeleteSong(song) { sender ->
                            deleteLauncher.launch(IntentSenderRequest.Builder(sender).build())
                        }
                    },
                )
            }
        }

        // Full-screen Equalizer overlay opened from Now Playing menu
        AnimatedVisibility(
            visible = showEqualizer,
            enter = Motion.panelEnter,
            exit = Motion.panelExit,
        ) {
            EqualizerScreen(
                state = equalizerState,
                onBack = onCloseEqualizer,
                onToggleEnabled = viewModel::setEqualizerEnabled,
                onSelectPreset = viewModel::selectEqualizerPreset,
                onBandLevelChange = viewModel::setEqualizerBandLevel,
                onBassBoostChange = viewModel::setBassBoostStrength,
                onReset = viewModel::resetEqualizer,
            )
        }

        songToAddToPlaylist?.let { targetSong ->
            val onDismissSheet = remember { { songToAddToPlaylist = null } }
            val onSelectPlaylist = remember(targetSong.id, viewModel) {
                { playlist: Playlist ->
                    viewModel.addSongToPlaylist(playlist.id, targetSong.id)
                }
            }
            val onCreateNewPlaylistForSong = remember(targetSong.id, viewModel) {
                { newName: String ->
                    viewModel.createPlaylist(newName, initialSongId = targetSong.id)
                }
            }
            AddSongToPlaylistSheet(
                song = targetSong,
                playlists = playlists,
                onDismiss = onDismissSheet,
                onSelectPlaylist = onSelectPlaylist,
                onCreateNewPlaylist = onCreateNewPlaylistForSong,
            )
        }

        menuSong?.let { target ->
            val removeCb = menuRemoveFromPlaylist
            SongMenuSheet(
                song = target,
                actions = SongMenuActions(
                    onPlayNext = { viewModel.playNext(target) },
                    onAddToQueue = { viewModel.addToQueue(target) },
                    isFavorite = favoriteIds.contains(target.id),
                    onToggleFavorite = { viewModel.toggleFavorite(target.id) },
                    onEqualizer = onOpenEqualizer,
                    onSpeedAndPitch = { speedSheetOpen = true },
                    onAudioSettings = { audioSheetOpen = true },
                    onSaveQueue = if (playbackState.queue.isNotEmpty()) {
                        { saveQueueDialogOpen = true }
                    } else {
                        null
                    },
                    onClearQueue = if (playbackState.queue.isNotEmpty()) {
                        { viewModel.clearQueue() }
                    } else {
                        null
                    },
                    onGoToAlbum = {
                        val match = albums.firstOrNull { album -> album.songs.any { it.id == target.id } }
                            ?: albums.firstOrNull { album -> album.name.equals(target.album, ignoreCase = true) }
                        if (match != null) navController.navigate(AlbumDetailRoute(match.key))
                    },
                    onGoToArtist = {
                        val match = artists.firstOrNull { artist -> artist.songs.any { it.id == target.id } }
                            ?: artists.firstOrNull { artist -> artist.name.equals(target.artist, ignoreCase = true) }
                        if (match != null) navController.navigate(ArtistDetailRoute(match.key))
                    },
                    onGoToAlbumArtist = {
                        val name = target.albumArtist ?: target.artist
                        val artist = artists.firstOrNull { it.name.equals(name, ignoreCase = true) }
                        if (artist != null) {
                            navController.navigate(ArtistDetailRoute(artist.key))
                        } else {
                            navController.navigate(SearchRoute(query = name, tab = SearchTab.ALBUM_ARTISTS.name))
                        }
                    },
                    onGoToFolder = {
                        viewModel.openFolder(songFolderKey(target))
                        navigateToTab(SongsRoute)
                    },
                    onAddToPlaylist = { songToAddToPlaylist = target },
                    onRemoveFromPlaylist = removeCb?.let { cb -> { cb(target.id) } },
                    onTagEditor = { onEditSongInfo(target) },
                    onEditLyrics = {
                        viewModel.loadLyricsText(target.id) { text ->
                            editLyricsInitialText = text
                            editLyricsSong = target
                        }
                    },
                    onLyricsTools = { lyricsToolsSong = target },
                    onDetails = { detailsSong = target },
                    onShareClip = {
                        viewModel.loadLyricsText(target.id) { raw ->
                            val parsed = LrcParser.parse(raw)
                            clipShareSynced = parsed
                            clipSharePlain = if (parsed.isEmpty() && raw.isNotBlank()) {
                                raw.lines().map { it.trim() }.filter { it.isNotEmpty() }
                            } else {
                                emptyList()
                            }
                            clipShareSong = target
                        }
                    },
                    onShare = {
                        val send = if (target.isSample) {
                            Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "Listening to ${target.title} by ${target.artist} — ${target.album}")
                            }
                        } else {
                            Intent(Intent.ACTION_SEND).apply {
                                type = "audio/*"
                                putExtra(Intent.EXTRA_STREAM, target.uri)
                                putExtra(Intent.EXTRA_TEXT, "${target.title} — ${target.artist}")
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                        }
                        runCatching { context.startActivity(Intent.createChooser(send, "Share song")) }
                    },
                    onDelete = if (!target.isSample) {
                        {
                            songPendingDelete = target
                            viewModel.requestDeleteSong(target) { sender ->
                                deleteLauncher.launch(IntentSenderRequest.Builder(sender).build())
                            }
                        }
                    } else {
                        null
                    },
                ),
                onDismiss = {
                    menuSong = null
                    menuRemoveFromPlaylist = null
                },
            )
        }

        if (speedSheetOpen) {
            SpeedPitchSheet(
                speed = playbackState.playbackSpeed,
                pitch = playbackState.playbackPitch,
                onSpeedChange = viewModel::setPlaybackSpeed,
                onPitchChange = viewModel::setPlaybackPitch,
                onDismiss = { speedSheetOpen = false },
            )
        }

        if (audioSheetOpen) {
            AudioSettingsSheet(
                fadeSeconds = fadeSeconds,
                normalizeVolume = normalizeVolume,
                onFadeSecondsChange = viewModel::setFadeSeconds,
                onNormalizeVolumeChange = viewModel::setNormalizeVolume,
                onDismiss = { audioSheetOpen = false },
            )
        }

        if (saveQueueDialogOpen) {
            SaveQueueDialog(
                songCount = playbackState.queue.size,
                onSave = viewModel::saveQueueAsPlaylist,
                onDismiss = { saveQueueDialogOpen = false },
            )
        }

        lyricsToolsSong?.let { target ->
            LyricsToolsSheet(
                song = target,
                offsetMs = viewModel.lyricsOffsetForSong(target.id),
                searchState = lyricsSearchState,
                onOffsetChange = { offset -> viewModel.setLyricsOffsetForSong(target.id, offset) },
                onSearch = viewModel::searchLyrics,
                onChoose = { candidate -> viewModel.chooseLyricsForSong(target.id, candidate) },
                onDismiss = { lyricsToolsSong = null },
            )
        }

        editLyricsSong?.let { target ->
            EditLyricsSheet(
                song = target,
                initialText = editLyricsInitialText,
                onSave = { text -> viewModel.saveEditedLyrics(target.id, text) },
                onDismiss = { editLyricsSong = null },
            )
        }

        detailsSong?.let { target ->
            SongDetailsDialog(
                song = target,
                onDismiss = { detailsSong = null },
            )
        }

        clipShareSong?.let { target ->
            val coverColor = rememberArtworkColor(target)
            val isCurrent = target.id == playbackState.currentSong?.id
            ClipShareSheet(
                song = target,
                durationMs = if (isCurrent) {
                    viewModel.playbackPositionState.value.durationMs.takeIf { it > 0L } ?: target.durationMs
                } else {
                    target.durationMs
                },
                startHintMs = if (isCurrent) viewModel.playbackPositionState.value.currentPositionMs else 0L,
                coverColor = coverColor,
                lyricLineAt = { ms ->
                    LrcParser.findActiveLineIndex(clipShareSynced, ms + 400L)
                        .takeIf { it >= 0 }
                        ?.let { clipShareSynced[it].text }
                },
                onPauseMain = { if (playbackState.isPlaying) viewModel.togglePlayPause() },
                syncedLines = clipShareSynced,
                plainLines = clipSharePlain,
                onDismiss = { clipShareSong = null },
            )
        }
    }
}

private fun isAudioPermissionGranted(context: Context, permission: String): Boolean {
    return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}
