package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.playback.EqualizerBand
import com.example.playback.EqualizerUiState
import com.example.ui.theme.TimecodeTextStyle
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun EqualizerScreen(
    state: EqualizerUiState,
    onBack: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectPreset: (Int) -> Unit,
    onBandLevelChange: (bandIndex: Int, levelMb: Int) -> Unit,
    onBassBoostChange: (Int) -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    val activePresetLabel = when {
        state.selectedPresetIndex in state.presets.indices -> state.presets[state.selectedPresetIndex]
        else -> "Custom"
    }

    val statusSubtitle = when {
        !state.isSupported -> "Audio effects unavailable on device"
        state.enabled -> "Active • $activePresetLabel"
        else -> "Bypassed • $activePresetLabel"
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("equalizer_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to Now Playing",
                    )
                }

                Spacer(modifier = Modifier.width(4.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Equalizer",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = statusSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (state.enabled && state.isSupported) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                IconButton(
                    onClick = onReset,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("equalizer_reset_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = "Reset equalizer to flat",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Spacer(modifier = Modifier.width(4.dp))

                Switch(
                    checked = state.enabled,
                    onCheckedChange = onToggleEnabled,
                    modifier = Modifier
                        .padding(end = 4.dp)
                        .testTag("equalizer_enable_switch"),
                )
            }

            // Main scrollable content
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                // Frequency response curve visualizer
                FrequencyResponseCard(
                    bands = state.bands,
                    minMb = state.minBandLevelMb,
                    maxMb = state.maxBandLevelMb,
                    enabled = state.enabled,
                )

                // Presets
                if (state.presets.isNotEmpty() || state.selectedPresetIndex == -1) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Presets",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = activePresetLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(end = 8.dp),
                            modifier = Modifier.testTag("equalizer_presets_row"),
                        ) {
                            item(key = "preset_custom") {
                                val isCustomSelected = state.selectedPresetIndex == -1
                                FilterChip(
                                    selected = isCustomSelected,
                                    onClick = { /* Custom becomes active when bands are adjusted */ },
                                    label = { Text("Custom") },
                                    leadingIcon = if (isCustomSelected) {
                                        {
                                            Icon(
                                                imageVector = Icons.Rounded.Equalizer,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    ),
                                    modifier = Modifier.testTag("equalizer_preset_custom"),
                                )
                            }

                            itemsIndexed(
                                items = state.presets,
                                key = { idx, name -> "preset_${idx}_$name" },
                            ) { idx, name ->
                                val selected = state.selectedPresetIndex == idx
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectPreset(idx) },
                                    label = { Text(name) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    ),
                                    modifier = Modifier.testTag("equalizer_preset_$idx"),
                                )
                            }
                        }
                    }
                }

                // Per-band vertical sliders
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Frequency Bands",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "${formatDecibels(state.minBandLevelMb)} to ${formatDecibels(state.maxBandLevelMb)} dB",
                                style = TimecodeTextStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        val bands = state.bands
                        val bandModifier = if (bands.size <= 6) {
                            Modifier.fillMaxWidth()
                        } else {
                            Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        }

                        Row(
                            modifier = bandModifier,
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            bands.forEach { band ->
                                val itemModifier = if (bands.size <= 6) {
                                    Modifier.weight(1f)
                                } else {
                                    Modifier.width(64.dp)
                                }
                                EqualizerBandColumn(
                                    band = band,
                                    minMb = state.minBandLevelMb,
                                    maxMb = state.maxBandLevelMb,
                                    eqEnabled = state.enabled,
                                    onLevelChange = { newMb ->
                                        onBandLevelChange(band.index, newMb)
                                    },
                                    modifier = itemModifier,
                                )
                            }
                        }
                    }
                }

                // Bass boost slider card
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (state.enabled && state.bassBoostStrength > 0) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHighest
                                    },
                                    modifier = Modifier.size(38.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Speaker,
                                            contentDescription = null,
                                            tint = if (state.enabled && state.bassBoostStrength > 0) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = "Bass Boost",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = if (!state.bassBoostSupported && state.isAttached) {
                                            "Not supported on current output"
                                        } else {
                                            "Low-frequency enhancement"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            Text(
                                text = "${(state.bassBoostStrength / 10f).roundToInt()}%",
                                style = TimecodeTextStyle.copy(fontWeight = FontWeight.SemiBold),
                                color = if (state.enabled && state.bassBoostStrength > 0) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.testTag("equalizer_bass_boost_value"),
                            )
                        }

                        Slider(
                            value = state.bassBoostStrength.toFloat(),
                            onValueChange = { onBassBoostChange(it.roundToInt()) },
                            valueRange = 0f..1000f,
                            colors = SliderDefaults.colors(
                                thumbColor = if (state.enabled) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                activeTrackColor = if (state.enabled) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                },
                                inactiveTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f),
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("equalizer_bass_boost_slider"),
                        )
                    }
                }

                // Session status footer
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = if (state.isAttached) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(18.dp),
                        )
                        val sessionNote = when {
                            !state.isSupported ->
                                "Hardware equalizer effect could not be initialized on this device."
                            state.isAttached && state.audioSessionId > 0 ->
                                "Attached to ExoPlayer audio session #${state.audioSessionId}"
                            else ->
                                "Settings are saved and will attach automatically when playback starts."
                        }
                        Text(
                            text = sessionNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun FrequencyResponseCard(
    bands: List<EqualizerBand>,
    minMb: Int,
    maxMb: Int,
    enabled: Boolean,
) {
    val activeAlpha by animateFloatAsState(
        targetValue = if (enabled) 1f else 0.42f,
        animationSpec = spring(),
        label = "eqCurveAlpha",
    )
    val curveColor by animateColorAsState(
        targetValue = if (enabled) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        label = "eqCurveColor",
    )
    val gridColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)
    val zeroLineColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.24f)
    val dotCenterColor = MaterialTheme.colorScheme.surface

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(136.dp)
                .padding(horizontal = 18.dp, vertical = 16.dp),
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 32.dp),
            ) {
                val width = size.width
                val height = size.height
                if (width <= 0f || height <= 0f || bands.isEmpty()) return@Canvas

                val range = (maxMb - minMb).coerceAtLeast(1).toFloat()
                val zeroFraction = ((0 - minMb) / range).coerceIn(0f, 1f)
                val zeroY = height * (1f - zeroFraction)

                // Grid lines: top (+max), zero (0 dB), bottom (-min)
                drawLine(
                    color = gridColor,
                    start = Offset(0f, 0f),
                    end = Offset(width, 0f),
                    strokeWidth = 1.dp.toPx(),
                )
                drawLine(
                    color = zeroLineColor,
                    start = Offset(0f, zeroY),
                    end = Offset(width, zeroY),
                    strokeWidth = 1.2.dp.toPx(),
                )
                drawLine(
                    color = gridColor,
                    start = Offset(0f, height),
                    end = Offset(width, height),
                    strokeWidth = 1.dp.toPx(),
                )

                val points = bands.mapIndexed { idx, band ->
                    val x = if (bands.size == 1) {
                        width / 2f
                    } else {
                        (idx.toFloat() / (bands.size - 1)) * width
                    }
                    val fraction = ((band.levelMb - minMb) / range).coerceIn(0f, 1f)
                    val y = height * (1f - fraction)
                    Offset(x, y)
                }

                val linePath = Path().apply {
                    moveTo(points.first().x, points.first().y)
                    for (i in 0 until points.lastIndex) {
                        val p0 = points[i]
                        val p1 = points[i + 1]
                        val midX = (p0.x + p1.x) / 2f
                        cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                    }
                }

                val fillPath = Path().apply {
                    addPath(linePath)
                    lineTo(points.last().x, height)
                    lineTo(points.first().x, height)
                    close()
                }

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            curveColor.copy(alpha = 0.28f * activeAlpha),
                            Color.Transparent,
                        ),
                    ),
                )

                drawPath(
                    path = linePath,
                    color = curveColor.copy(alpha = activeAlpha),
                    style = Stroke(
                        width = 3.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )

                points.forEach { pt ->
                    drawCircle(
                        color = curveColor.copy(alpha = activeAlpha),
                        radius = 5.dp.toPx(),
                        center = pt,
                    )
                    drawCircle(
                        color = dotCenterColor,
                        radius = 2.2.dp.toPx(),
                        center = pt,
                    )
                }
            }

            // Left dB axis labels
            Column(
                modifier = Modifier
                    .height(104.dp)
                    .align(Alignment.CenterStart),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "+${(maxMb / 100)}",
                    style = TimecodeTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "0",
                    style = TimecodeTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "${(minMb / 100)}",
                    style = TimecodeTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun EqualizerBandColumn(
    band: EqualizerBand,
    minMb: Int,
    maxMb: Int,
    eqEnabled: Boolean,
    onLevelChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val freqLabel = remember(band.centerFreqHz) { formatFrequencyLabel(band.centerFreqHz) }
    val dbLabel = formatDecibels(band.levelMb)

    Column(
        modifier = modifier.padding(horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = dbLabel,
            style = TimecodeTextStyle.copy(
                fontWeight = if (band.levelMb != 0) FontWeight.SemiBold else FontWeight.Normal,
            ),
            color = when {
                !eqEnabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                band.levelMb != 0 -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            },
            textAlign = TextAlign.Center,
            maxLines = 1,
        )

        VerticalEqSlider(
            valueMb = band.levelMb,
            minMb = minMb,
            maxMb = maxMb,
            eqEnabled = eqEnabled,
            contentLabel = "$freqLabel band",
            onValueChange = onLevelChange,
            modifier = Modifier
                .height(188.dp)
                .testTag("equalizer_band_slider_${band.index}"),
        )

        Text(
            text = freqLabel,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

@Composable
private fun VerticalEqSlider(
    valueMb: Int,
    minMb: Int,
    maxMb: Int,
    eqEnabled: Boolean,
    contentLabel: String,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var heightPx by remember { mutableIntStateOf(1) }
    val latestOnValueChange by rememberUpdatedState(onValueChange)

    val activeColor by animateColorAsState(
        targetValue = if (eqEnabled) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        label = "verticalSliderColor",
    )
    val trackBgColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
    val centerTickColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
    val thumbInnerColor = MaterialTheme.colorScheme.surface

    val range = (maxMb - minMb).coerceAtLeast(1)
    val fraction = ((valueMb - minMb).toFloat() / range).coerceIn(0f, 1f)
    val zeroFraction = ((0 - minMb).toFloat() / range).coerceIn(0f, 1f)

    fun yOffsetToLevelMb(yPx: Float): Int {
        val h = heightPx.coerceAtLeast(1).toFloat()
        val frac = (1f - (yPx / h)).coerceIn(0f, 1f)
        return (minMb + frac * range).roundToInt().coerceIn(minMb, maxMb)
    }

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .onSizeChanged { heightPx = it.height }
            .semantics(mergeDescendants = true) {
                contentDescription = contentLabel
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = valueMb.toFloat(),
                    range = minMb.toFloat()..maxMb.toFloat(),
                )
                setProgress { targetValue ->
                    latestOnValueChange(targetValue.roundToInt().coerceIn(minMb, maxMb))
                    true
                }
            }
            .pointerInput(minMb, maxMb) {
                detectTapGestures { offset ->
                    latestOnValueChange(yOffsetToLevelMb(offset.y))
                }
            }
            .pointerInput(minMb, maxMb) {
                detectVerticalDragGestures { change, _ ->
                    change.consume()
                    latestOnValueChange(yOffsetToLevelMb(change.position.y))
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val centerX = size.width / 2f
            val trackWidth = 6.dp.toPx()
            val trackRadius = trackWidth / 2f
            val thumbRadius = 10.dp.toPx()
            val usableTop = thumbRadius
            val usableBottom = (size.height - thumbRadius).coerceAtLeast(usableTop + 1f)
            val usableHeight = usableBottom - usableTop

            // Full track pill
            drawRoundRect(
                color = trackBgColor,
                topLeft = Offset(centerX - trackRadius, usableTop),
                size = Size(trackWidth, usableHeight),
                cornerRadius = CornerRadius(trackRadius, trackRadius),
            )

            // Center 0 dB tick mark
            val zeroY = usableBottom - zeroFraction * usableHeight
            drawLine(
                color = centerTickColor,
                start = Offset(centerX - 10.dp.toPx(), zeroY),
                end = Offset(centerX + 10.dp.toPx(), zeroY),
                strokeWidth = 1.5.dp.toPx(),
                cap = StrokeCap.Round,
            )

            // Active fill between 0 dB center and thumb
            val thumbY = usableBottom - fraction * usableHeight
            val fillTop = minOf(zeroY, thumbY)
            val fillHeight = kotlin.math.abs(thumbY - zeroY)
            if (fillHeight > 0.5f) {
                drawRoundRect(
                    color = activeColor,
                    topLeft = Offset(centerX - trackRadius, fillTop),
                    size = Size(trackWidth, fillHeight),
                    cornerRadius = CornerRadius(trackRadius, trackRadius),
                )
            }

            // Thumb halo & circle
            drawCircle(
                color = activeColor.copy(alpha = 0.20f),
                radius = thumbRadius + 5.dp.toPx(),
                center = Offset(centerX, thumbY),
            )
            drawCircle(
                color = activeColor,
                radius = thumbRadius,
                center = Offset(centerX, thumbY),
            )
            drawCircle(
                color = thumbInnerColor,
                radius = 3.5.dp.toPx(),
                center = Offset(centerX, thumbY),
            )
        }
    }
}

private fun formatFrequencyLabel(hz: Int): String {
    if (hz <= 0) return "—"
    return if (hz >= 1000) {
        val khz = hz / 1000.0
        if (khz % 1.0 == 0.0) {
            "${khz.toInt()} kHz"
        } else {
            String.format(Locale.US, "%.1f kHz", khz)
        }
    } else {
        "$hz Hz"
    }
}

private fun formatDecibels(mb: Int): String {
    val db = mb / 100.0
    return if (mb > 0) {
        String.format(Locale.US, "+%.1f", db)
    } else {
        String.format(Locale.US, "%.1f", db)
    }
}
