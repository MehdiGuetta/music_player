package com.example.ui.components

import androidx.compose.ui.res.painterResource
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.Image
import com.example.R
import androidx.core.graphics.ColorUtils
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.Font
import androidx.compose.foundation.horizontalScroll
import android.content.ActivityNotFoundException
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.data.model.Song
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Paste your Facebook App ID here (developers.facebook.com → My Apps → your app → App ID).
 * While it is empty, "Instagram" still works through Instagram's normal share screen; with it,
 * the card goes straight into a new Story like Spotify.
 */
const val FACEBOOK_APP_ID = "1668535558068374"

/** Most lines that fit nicely on a share card. */
const val MAX_SHARED_LYRIC_LINES = 6

private const val INSTAGRAM_PACKAGE = "com.instagram.android"
private const val WHATSAPP_PACKAGE = "com.whatsapp"

/** Bottom sheet with a preview of the lyrics card, a few color choices and the share targets. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LyricsShareSheet(
    song: Song,
    lines: List<String>,
    coverColor: Color?,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val graphicsLayer = rememberGraphicsLayer()

    // Colors taken from the cover itself (like Spotify), then black and off-white
    val swatches = rememberArtworkSwatches(song)
    val palette = remember(swatches, coverColor) {
        val fromCover = swatches.ifEmpty { listOfNotNull(coverColor) }.map { cardReadyColor(it) }
        (fromCover + listOf(Color(0xFF121214), Color(0xFFF1EFE9))).distinct()
    }
    var cardColor by remember(palette) { mutableStateOf(palette.first()) }
    val shownColor by animateColorAsState(
        targetValue = cardColor,
        animationSpec = tween(durationMillis = 320),
        label = "share_card_color",
    )
    var busy by remember { mutableStateOf(false) }

    fun withCardImage(action: suspend (Uri, Bitmap) -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                val bitmap = graphicsLayer.toImageBitmap().asAndroidBitmap()
                    .copy(Bitmap.Config.ARGB_8888, false)
                val uri = withContext(Dispatchers.IO) { saveCardToCache(context, bitmap) }
                action(uri, bitmap)
            } catch (e: Exception) {
                Toast.makeText(context, "Could not create the lyrics card", Toast.LENGTH_SHORT).show()
            } finally {
                busy = false
            }
        }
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
                .padding(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Text(
                "Share lyrics",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                modifier = Modifier.fillMaxWidth(),
            )

            // Preview on the same dark backdrop the Instagram Story gets; only the card is saved
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(
                        Brush.verticalGradient(listOf(darker(shownColor, 0.35f), darker(shownColor, 0.75f))),
                    )
                    .padding(vertical = 30.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .drawWithContent {
                            graphicsLayer.record { this@drawWithContent.drawContent() }
                            drawLayer(graphicsLayer)
                        }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            // Tap the card to try the next color, like Spotify
                            val i = palette.indexOf(cardColor)
                            cardColor = palette[(i + 1) % palette.size]
                        }
                        .testTag("lyrics_share_card"),
                ) {
                    LyricsShareCard(song = song, lines = lines, background = shownColor)
                }
            }
            Text(
                "Tap the card to change its color",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // Color choices
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                palette.forEach { color ->
                    val selected = color == cardColor
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(color)
                            .border(
                                width = if (selected) 3.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.onSurface else Color.White.copy(alpha = 0.2f),
                                shape = CircleShape,
                            )
                            .clickable { cardColor = color },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) {
                            Icon(
                                Icons.Rounded.Check,
                                contentDescription = null,
                                tint = readableOn(color),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            // Share targets
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                ShareTarget(
                    label = "Instagram",
                    icon = Icons.Rounded.AutoAwesome,
                    background = Brush.linearGradient(listOf(Color(0xFFFEDA75), Color(0xFFD62976), Color(0xFF4F5BD5))),
                    testTag = "share_instagram",
                ) {
                    withCardImage { uri, _ -> shareToInstagram(context, uri, cardColor) }
                }
                ShareTarget(
                    label = "WhatsApp",
                    icon = Icons.AutoMirrored.Rounded.Chat,
                    background = Brush.linearGradient(listOf(Color(0xFF25D366), Color(0xFF128C7E))),
                    testTag = "share_whatsapp",
                ) {
                    withCardImage { uri, _ -> shareImage(context, uri, song, WHATSAPP_PACKAGE) }
                }
                ShareTarget(
                    label = "Save",
                    icon = Icons.Rounded.Download,
                    background = Brush.linearGradient(listOf(Color(0xFF3A3A42), Color(0xFF26262B))),
                    testTag = "share_save",
                ) {
                    withCardImage { _, bitmap ->
                        val saved = withContext(Dispatchers.IO) { saveCardToGallery(context, bitmap) }
                        Toast.makeText(
                            context,
                            if (saved) "Saved to Pictures/Resonance" else "Could not save the image",
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                }
                ShareTarget(
                    label = "More",
                    icon = Icons.Rounded.Share,
                    background = Brush.linearGradient(listOf(Color(0xFF3A3A42), Color(0xFF26262B))),
                    testTag = "share_more",
                ) {
                    withCardImage { uri, _ -> shareImage(context, uri, song, null) }
                }
            }

            if (busy) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
            }
        }
    }
}

/**
 * Spotify-like card: flat cover color, small cover with song and artist, the lines in heavy
 * type (black on light colors, white on dark ones) and the app logo at the bottom.
 */
@Composable
fun LyricsShareCard(
    song: Song,
    lines: List<String>,
    background: Color,
    modifier: Modifier = Modifier,
) {
    val textColor = readableOn(background)
    Column(
        modifier = modifier
            .width(300.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(background)
            .padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = 20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AlbumArtwork(
                song = song,
                modifier = Modifier.size(44.dp),
                shape = RoundedCornerShape(6.dp),
                iconSize = 20.dp,
                artworkSize = 96.dp,
                crossfade = false,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    song.title,
                    color = textColor,
                    fontFamily = ShareCardFont,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp,
                    letterSpacing = (-0.2).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    song.artist,
                    color = textColor.copy(alpha = 0.72f),
                    fontFamily = ShareCardFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(modifier = Modifier.height(22.dp))
        lines.forEach { line ->
            Text(
                line,
                color = textColor,
                fontFamily = ShareCardFont,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 24.sp,
                lineHeight = 30.sp,
                letterSpacing = (-0.5).sp,
                modifier = Modifier.padding(bottom = 6.dp),
            )
        }
        Spacer(modifier = Modifier.height(22.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            // App logo (the launcher icon: lime disc with equalizer bars)
            Box(
                modifier = Modifier.size(22.dp),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_launcher_lime_foreground),
                    contentDescription = "Resonance logo",
                    // The icon file has adaptive-icon padding; draw it larger so the disc fills 22dp
                    modifier = Modifier.requiredSize(37.dp),
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                "Resonance",
                color = textColor,
                fontFamily = ShareCardFont,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
            )
        }
    }
}

/** Plus Jakarta Sans with real bold weights (static files), so the card text is truly heavy. */
private val ShareCardFont = FontFamily(
    Font(R.font.jakarta_semibold, FontWeight.SemiBold),
    Font(R.font.jakarta_bold, FontWeight.Bold),
    Font(R.font.jakarta_extrabold, FontWeight.ExtraBold),
)

/**
 * A cover color made ready for the card: same hue and nearly the same saturation (so it really
 * looks like the cover), only pulled out of the extremes so the text stays readable.
 */
private fun cardReadyColor(color: Color): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(color.toArgb(), hsl)
    if (hsl[1] > 0.1f) hsl[1] = hsl[1].coerceAtMost(0.9f)
    hsl[2] = hsl[2].coerceIn(0.22f, 0.66f)
    return Color(ColorUtils.HSLToColor(hsl))
}

/** The color darkened by [amount] (0..1), used for the Instagram Story background. */
private fun darker(color: Color, amount: Float): Color =
    Color.Black.copy(alpha = amount).compositeOver(color)

@Composable
private fun ShareTarget(
    label: String,
    icon: ImageVector,
    background: Brush,
    testTag: String,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(6.dp)
            .testTag(testTag),
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(background),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
    }
}

private fun readableOn(color: Color): Color = if (color.luminance() > 0.45f) Color(0xFF0A0A0C) else Color.White

// ---------- Files and intents ----------

private fun saveCardToCache(context: Context, bitmap: Bitmap): Uri {
    val dir = File(context.cacheDir, "shared_lyrics").apply { mkdirs() }
    // Keep the folder small: only the latest few cards
    dir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(4)?.forEach { it.delete() }
    val file = File(dir, "lyrics_${System.currentTimeMillis()}.png")
    FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}

private fun saveCardToGallery(context: Context, bitmap: Bitmap): Boolean = runCatching {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return@runCatching false
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, "resonance_lyrics_${System.currentTimeMillis()}.png")
        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Resonance")
    }
    val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        ?: return@runCatching false
    context.contentResolver.openOutputStream(uri)?.use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    true
}.getOrDefault(false)

/**
 * Straight into a new Instagram Story (card as a sticker on the card's color) when an App ID is
 * set; otherwise Instagram's own share screen (Story, Feed or Direct).
 */
private fun shareToInstagram(context: Context, uri: Uri, color: Color) {
    if (FACEBOOK_APP_ID.isNotBlank()) {
        fun hex(c: Color) = String.format("#%06X", 0xFFFFFF and c.toArgb())
        val storyIntent = Intent("com.instagram.share.ADD_TO_STORY").apply {
            putExtra("source_application", FACEBOOK_APP_ID)
            type = "image/png"
            putExtra("interactive_asset_uri", uri)
            // Darker gradient behind the card so it stands out (like Spotify)
            putExtra("top_background_color", hex(darker(color, 0.35f)))
            putExtra("bottom_background_color", hex(darker(color, 0.75f)))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.grantUriPermission(INSTAGRAM_PACKAGE, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        try {
            context.startActivity(storyIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        } catch (_: ActivityNotFoundException) {
            // Instagram missing or too old: fall through
        }
    }
    shareImage(context, uri, null, INSTAGRAM_PACKAGE)
}

/** Sends the card as an image, to one app (package) or through the system share sheet. */
private fun shareImage(context: Context, uri: Uri, song: Song?, targetPackage: String?) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        song?.let { putExtra(Intent.EXTRA_TEXT, "${it.title} — ${it.artist}") }
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    if (targetPackage != null) {
        try {
            context.startActivity(Intent(send).setPackage(targetPackage).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "App not installed, choose another", Toast.LENGTH_SHORT).show()
        }
    }
    context.startActivity(
        Intent.createChooser(send, "Share lyrics").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
}
