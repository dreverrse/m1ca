package com.obsidian.browser.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.obsidian.browser.design.FrostedGlassContainer
import com.obsidian.browser.design.ObsidianColors
import com.obsidian.browser.design.ObsidianRadius
import com.obsidian.browser.design.ObsidianSpacing

/**
 * 1. GlassCard — Balanced frosted glass surface card with subtle white border.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    cornerRadius: Dp = ObsidianRadius.md,
    contentPadding: PaddingValues = PaddingValues(ObsidianSpacing.lg),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val borderColor by animateColorAsState(
        targetValue = if (highlighted) ObsidianColors.IceBlueBorder else ObsidianColors.GlassBorder,
        animationSpec = tween(200),
        label = "glassCardBorder"
    )
    val surfaceColor = if (highlighted) {
        ObsidianColors.GlassSurfaceStrong
    } else {
        ObsidianColors.GlassSurface
    }
    val shape = RoundedCornerShape(cornerRadius)

    FrostedGlassContainer(
        modifier = modifier.then(
            if (onClick != null) Modifier.clip(shape).clickable(onClick = onClick) else Modifier
        ),
        shape = shape,
        surfaceColor = surfaceColor,
        borderColor = borderColor
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            content = content
        )
    }
}

/**
 * 2. GlassCapsule — Pill-shaped frosted glass container for chips, indicators, and segmented controls.
 */
@Composable
fun GlassCapsule(
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
    content: @Composable () -> Unit
) {
    val bg by animateColorAsState(
        targetValue = if (selected) ObsidianColors.IceBlueFill else ObsidianColors.GlassSurface,
        animationSpec = tween(180),
        label = "capsuleBg"
    )
    val border by animateColorAsState(
        targetValue = if (selected) ObsidianColors.IceBlueBorder else ObsidianColors.GlassBorder,
        animationSpec = tween(180),
        label = "capsuleBorder"
    )
    val shape = RoundedCornerShape(ObsidianRadius.capsule)

    FrostedGlassContainer(
        modifier = modifier.then(
            if (onClick != null) Modifier.clip(shape).clickable(onClick = onClick) else Modifier
        ),
        shape = shape,
        surfaceColor = bg,
        borderColor = border,
        shadowElevation = if (selected) 8.dp else 4.dp
    ) {
        Box(
            modifier = Modifier.padding(contentPadding),
            contentAlignment = Alignment.Center
        ) {
            content()
        }
    }
}

/**
 * 3. GlassButton — Interactive translucent or Ice Blue accented button.
 */
enum class GlassButtonVariant { Primary, Secondary, Danger }

@Composable
fun GlassButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    variant: GlassButtonVariant = GlassButtonVariant.Primary,
    enabled: Boolean = true
) {
    val shape = RoundedCornerShape(ObsidianRadius.capsule)
    val bg = when {
        !enabled -> ObsidianColors.GlassSurfaceSubtle
        variant == GlassButtonVariant.Primary -> ObsidianColors.IceBlueFill
        variant == GlassButtonVariant.Danger -> ObsidianColors.DangerRedFill
        else -> ObsidianColors.GlassSurface
    }
    val border = when {
        !enabled -> ObsidianColors.GlassBorderSubtle
        variant == GlassButtonVariant.Primary -> ObsidianColors.IceBlueBorder
        variant == GlassButtonVariant.Danger -> ObsidianColors.DangerRed.copy(alpha = 0.45f)
        else -> ObsidianColors.GlassBorder
    }
    val contentColor = when {
        !enabled -> ObsidianColors.TextMuted
        variant == GlassButtonVariant.Primary -> ObsidianColors.IceBlueBright
        variant == GlassButtonVariant.Danger -> ObsidianColors.DangerRed
        else -> ObsidianColors.TextPrimary
    }

    FrostedGlassContainer(
        modifier = modifier
            .clip(shape)
            .clickable(enabled = enabled, onClick = onClick),
        shape = shape,
        surfaceColor = bg,
        borderColor = border,
        shadowElevation = 6.dp
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 18.dp, vertical = 12.dp)
                .align(Alignment.Center),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(
                    color = contentColor,
                    fontWeight = FontWeight.SemiBold
                )
            )
        }
    }
}

/**
 * 4. GlassToggle — Minimalist frosted switch with Ice Blue active thumb & track.
 */
@Composable
fun GlassToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    subtitle: String? = null
) {
    val trackBg by animateColorAsState(
        targetValue = if (checked) ObsidianColors.IceBlueFill else ObsidianColors.GlassSurfaceSubtle,
        animationSpec = tween(180),
        label = "toggleTrack"
    )
    val trackBorder by animateColorAsState(
        targetValue = if (checked) ObsidianColors.IceBlueBorder else ObsidianColors.GlassBorder,
        animationSpec = tween(180),
        label = "toggleBorder"
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) ObsidianColors.IceBlue else ObsidianColors.TextSecondary,
        animationSpec = tween(180),
        label = "toggleThumb"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 20.dp else 2.dp,
        animationSpec = tween(180),
        label = "toggleOffset"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(ObsidianRadius.sm))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (title != null) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium)
                if (!subtitle.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(text = subtitle, style = MaterialTheme.typography.bodyMedium)
                }
            }
            Spacer(Modifier.width(12.dp))
        }

        Box(
            modifier = Modifier
                .width(44.dp)
                .height(26.dp)
                .clip(RoundedCornerShape(ObsidianRadius.capsule))
                .background(trackBg)
                .border(1.dp, trackBorder, RoundedCornerShape(ObsidianRadius.capsule))
                .padding(2.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(thumbColor)
            )
        }
    }
}
