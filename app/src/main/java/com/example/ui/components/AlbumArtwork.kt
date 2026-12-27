package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImagePainter
import coil.compose.rememberAsyncImagePainter
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Precision
import com.example.data.model.Song

@Composable
fun AlbumArtwork(
    song: Song?,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(4.dp),
    iconSize: Dp = 20.dp,
    artworkSize: Dp = 44.dp,
    crossfade: Boolean = false,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val targetSizePx = remember(density, artworkSize) {
        with(density) { artworkSize.roundToPx().coerceAtLeast(1) }
    }
    val embeddedModel: Any? = song?.fallbackDrawableResId ?: song?.artworkUri
    val onlineArtwork = LocalOnlineArtwork.current
    val onlineUrl = remember(onlineArtwork, song) { onlineArtworkUrl(onlineArtwork, song) }
    val requestOnlineArtwork = LocalRequestOnlineArtwork.current
    // Falls back to a cover found online when the file has no embedded artwork.
    // Covers already known to be missing are not asked for again (each failed lookup made Android
    // search the file for a picture, which kept the image loader busy while scrolling)
    var embeddedFailed by remember(embeddedModel) {
        mutableStateOf(embeddedModel == null || embeddedModel in MissingArtworkCache)
    }
    val modelData: Any? = if (embeddedFailed && onlineUrl != null) onlineUrl else embeddedModel
    LaunchedEffect(embeddedFailed, onlineUrl, song?.id) {
        if (embeddedFailed && onlineUrl == null && song != null) {
            requestOnlineArtwork(song)
        }
    }

    Box(
        modifier = modifier.clip(shape),
        contentAlignment = Alignment.Center,
    ) {
        if (modelData != null) {
            val imageRequest = remember(context, modelData, targetSizePx, crossfade) {
                ImageRequest.Builder(context)
                    .data(modelData)
                    .size(targetSizePx, targetSizePx)
                    .precision(Precision.INEXACT)
                    // Covers fade in softly instead of popping (Coil skips this for cached images)
                    .crossfade(if (crossfade) 250 else 140)
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    // Show the small cover already in memory while the bigger one loads
                    .placeholderMemoryCacheKey(modelData.toString())
                    .build()
            }
            val painter = rememberAsyncImagePainter(model = imageRequest)
            val painterState = painter.state
            LaunchedEffect(painterState, modelData) {
                if (painterState is AsyncImagePainter.State.Error && modelData == embeddedModel) {
                    embeddedModel?.let { MissingArtworkCache.add(it) }
                    embeddedFailed = true
                }
            }
            if (painter.state !is AsyncImagePainter.State.Success) {
                FallbackArtworkBox(iconSize = iconSize)
            }
            Image(
                painter = painter,
                contentDescription = song?.let { "${it.title} album art" } ?: "Album art",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            FallbackArtworkBox(iconSize = iconSize)
        }
    }
}

/** Artwork sources that failed to load this session (album has no cover). */
private val MissingArtworkCache: MutableSet<Any> = java.util.Collections.synchronizedSet(HashSet())

@Composable
private fun FallbackArtworkBox(iconSize: Dp) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(iconSize),
        )
    }
}
