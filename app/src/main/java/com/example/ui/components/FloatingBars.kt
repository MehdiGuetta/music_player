package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.ui.theme.BackgroundDark
import com.example.ui.theme.GlassBorder
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import com.example.ui.theme.GlassFill
import com.example.ui.theme.GlassHighlight

/** One destination in the floating navigation pill. */
data class FloatingNavItem(
    val label: String,
    val icon: ImageVector,
    val selected: Boolean,
    val testTag: String,
    val onClick: () -> Unit,
)

/**
 * Translucent "glass look" surface: translucent fill, soft top highlight, hairline border and
 * a shadow. It is not a real backdrop blur (that would need an extra library).
 */
fun Modifier.glassSurface(shape: Shape, hazeState: HazeState? = null): Modifier = this
    .shadow(elevation = 12.dp, shape = shape, clip = false, ambientColor = Color.Black, spotColor = Color.Black)
    .clip(shape)
    .let { clipped ->
        if (hazeState != null) {
            // Real blur of the content behind the bar (Android 12+); older phones get a tint only.
            clipped.hazeEffect(state = hazeState) {
                blurRadius = 24.dp
                backgroundColor = BackgroundDark
                tints = listOf(HazeTint(GlassFill))
            }
        } else {
            clipped.background(GlassFill)
        }
    }
    .background(
        Brush.verticalGradient(
            0f to GlassHighlight,
            1f to Color.Transparent,
        ),
    )
    .border(BorderStroke(1.dp, GlassBorder), shape)

/** Round glass backdrop for small icon buttons in headers. */
fun Modifier.glassCircle(): Modifier = this
    .clip(CircleShape)
    .background(GlassFill)
    .border(BorderStroke(1.dp, GlassBorder), CircleShape)

@Composable
fun FloatingNavBar(
    items: List<FloatingNavItem>,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
) {
    val shape = RoundedCornerShape(percent = 50)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
            .glassSurface(shape, hazeState)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        items.forEach { item ->
            FloatingNavButton(item)
        }
    }
}

@Composable
private fun FloatingNavButton(item: FloatingNavItem) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(if (item.selected) MaterialTheme.colorScheme.primary else Color.Transparent)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = item.onClick,
            )
            .semantics {
                contentDescription = item.label
                selected = item.selected
                role = Role.Tab
            }
            .testTag(item.testTag),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = item.icon,
            contentDescription = null,
            tint = if (item.selected) {
                MaterialTheme.colorScheme.onPrimary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.size(24.dp),
        )
    }
}
