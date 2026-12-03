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
import androidx.compose.runtime.remember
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
    val modelData: Any? = song?.fallbackDrawableResId ?: song?.artworkUri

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
                    .crossfade(crossfade)
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .build()
            }
            val painter = rememberAsyncImagePainter(model = imageRequest)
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
