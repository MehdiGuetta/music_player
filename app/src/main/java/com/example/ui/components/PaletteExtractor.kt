package com.example.ui.components

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.palette.graphics.Palette
import com.example.data.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class AlbumTintPalette(
    val dominant: Color,
    val vibrant: Color,
)

@Composable
fun rememberAlbumTintPalette(song: Song?): AlbumTintPalette {
    val context = LocalContext.current
    val fallbackPrimary = MaterialTheme.colorScheme.primary
    val fallbackContainer = MaterialTheme.colorScheme.primaryContainer

    var targetDominant by remember { mutableStateOf(fallbackContainer) }
    var targetVibrant by remember { mutableStateOf(fallbackPrimary) }

    LaunchedEffect(song?.id, song?.artworkUri, song?.fallbackDrawableResId) {
        if (song == null) {
            targetDominant = fallbackContainer
            targetVibrant = fallbackPrimary
            return@LaunchedEffect
        }
        val extracted = withContext(Dispatchers.IO) {
            extractPaletteColors(context, song.artworkUri, song.fallbackDrawableResId)
        }
        if (extracted != null) {
            targetDominant = extracted.first
            targetVibrant = extracted.second
        } else {
            targetDominant = fallbackContainer
            targetVibrant = fallbackPrimary
        }
    }

    val animatedDominant by animateColorAsState(
        targetValue = targetDominant,
        animationSpec = tween(durationMillis = 550),
        label = "albumDominantColor",
    )
    val animatedVibrant by animateColorAsState(
        targetValue = targetVibrant,
        animationSpec = tween(durationMillis = 550),
        label = "albumVibrantColor",
    )

    return AlbumTintPalette(
        dominant = animatedDominant,
        vibrant = animatedVibrant,
    )
}

private fun extractPaletteColors(
    context: android.content.Context,
    artworkUri: Uri?,
    fallbackDrawableResId: Int?,
): Pair<Color, Color>? {
    val bitmap = runCatching {
        when {
            fallbackDrawableResId != null -> {
                BitmapFactory.decodeResource(context.resources, fallbackDrawableResId)
            }
            artworkUri != null -> {
                context.contentResolver.openInputStream(artworkUri)?.use { stream ->
                    val options = BitmapFactory.Options().apply { inSampleSize = 4 }
                    BitmapFactory.decodeStream(stream, null, options)
                }
            }
            else -> null
        }
    }.getOrNull() ?: return null

    val palette = Palette.from(bitmap).generate()
    val dominantRgb = palette.getDarkVibrantColor(
        palette.getDominantColor(
            palette.getMutedColor(0)
        )
    )
    val vibrantRgb = palette.getVibrantColor(
        palette.getLightVibrantColor(dominantRgb)
    )
    if (dominantRgb == 0 && vibrantRgb == 0) return null
    val resolvedDom = if (dominantRgb != 0) Color(dominantRgb) else Color(vibrantRgb)
    val resolvedVib = if (vibrantRgb != 0) Color(vibrantRgb) else resolvedDom
    return resolvedDom to resolvedVib
}
