package com.obsidian.browser.design

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * LIQUID OBSIDIAN Design Tokens.
 * Visual Rules:
 * - Deep black primary canvas (#050608)
 * - Balanced translucent frosted glass surfaces
 * - Subtle white glass borders & minimal top specular edge
 * - Ice Blue (#7DD3FC) strictly for interactive states and highlights
 * - No unnecessary gradients or neon glow
 */
object ObsidianColors {
    val DeepBlack = Color(0xFF050608)
    val VoidCanvas = Color(0xFF090C11)
    val ElevatedDark = Color(0xFF0E121A)

    // Translucent frosted glass layers
    val GlassSurface = Color(0xC2111621)
    val GlassSurfaceStrong = Color(0xE0111622)
    val GlassSurfaceSubtle = Color(0x8C121722)
    val GlassCapsuleSurface = Color(0xD9101520)

    // Subtle white glass borders & specular highlight
    val GlassBorder = Color(0x1EFFFFFF)
    val GlassBorderStrong = Color(0x2EFFFFFF)
    val GlassBorderSubtle = Color(0x12FFFFFF)
    val GlassHighlight = Color(0x12FFFFFF)

    // Ice Blue accent — interactive states & highlights only
    val IceBlue = Color(0xFF7DD3FC)
    val IceBlueBright = Color(0xFFBAE6FD)
    val IceBlueMuted = Color(0xFF38BDF8)
    val IceBlueFill = Color(0x217DD3FC)
    val IceBlueBorder = Color(0x527DD3FC)

    // Accessible high-contrast typography colors
    val TextPrimary = Color(0xFFF3F6FA)
    val TextSecondary = Color(0xFF9BA7B8)
    val TextMuted = Color(0xFF667387)

    // Restrained semantic indicators
    val SafeEmerald = Color(0xFF34D399)
    val SafeEmeraldFill = Color(0x1F34D399)
    val WarningAmber = Color(0xFFFBBF24)
    val DangerRed = Color(0xFFF87171)
    val DangerRedFill = Color(0x1FF87171)
}

object ObsidianSpacing {
    val xs: Dp = 4.dp
    val sm: Dp = 8.dp
    val md: Dp = 12.dp
    val lg: Dp = 16.dp
    val xl: Dp = 20.dp
    val xxl: Dp = 28.dp
    val FloatingNavClearance: Dp = 92.dp
}

object ObsidianRadius {
    val sm: Dp = 12.dp
    val md: Dp = 16.dp
    val lg: Dp = 22.dp
    val sheet: Dp = 28.dp
    val capsule: Dp = 999.dp
}

/**
 * Balanced frosted glass container with proper API-level blur fallback.
 * Keeps foreground text and controls 100% razor sharp while blurring only the frosted backdrop layer on API 31+.
 */
@Composable
fun FrostedGlassContainer(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(ObsidianRadius.md),
    surfaceColor: Color = ObsidianColors.GlassSurface,
    borderColor: Color = ObsidianColors.GlassBorder,
    shadowElevation: Dp = 10.dp,
    blurRadius: Dp = 16.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val specularBrush = Brush.verticalGradient(
        colors = listOf(
            ObsidianColors.GlassHighlight,
            Color.Transparent
        )
    )

    Box(
        modifier = modifier
            .shadow(
                elevation = shadowElevation,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.65f),
                spotColor = Color.Black.copy(alpha = 0.75f)
            )
            .clip(shape)
            .background(surfaceColor)
            .border(width = 1.dp, color = borderColor, shape = shape)
    ) {
        // Subtle frosted backdrop sheen — hardware-blurred on Android 12+ with clean translucent fallback on API 26–30
        val backdropModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Modifier
                .matchParentSize()
                .blur(blurRadius)
                .background(specularBrush)
        } else {
            Modifier
                .matchParentSize()
                .background(specularBrush)
        }
        Box(modifier = backdropModifier)
        content()
    }
}
