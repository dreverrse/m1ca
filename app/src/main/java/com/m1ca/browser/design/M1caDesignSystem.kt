package com.m1ca.browser.design

import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.m1ca.browser.R

/**
 * m1ca Design Tokens — faithfully matched to the smoked charcoal frosted-glass reference aesthetic.
 */
object M1caColors {
    // Matte obsidian-charcoal primary canvas (exact match to design reference #111214)
    val Canvas = Color(0xFF111214)
    val CanvasDeep = Color(0xFF0C0D0F)
    val ElevatedSurface = Color(0xFF191B1F)

    // Smoked frosted glass layers
    val SmokeGlass = Color(0xD4202226)
    val SmokeGlassStrong = Color(0xEB1B1D21)
    val SmokeGlassSubtle = Color(0xA6191B1F)
    val CapsuleGlass = Color(0xE61A1C20)

    // Crisp translucent white glass borders & top rim specular highlight
    val GlassBorder = Color(0x24FFFFFF)
    val GlassBorderStrong = Color(0x36FFFFFF)
    val GlassBorderSubtle = Color(0x14FFFFFF)
    val SpecularHighlight = Color(0x18FFFFFF)

    // Pure white primary buttons & crisp highlights (exact match to reference CTA pills)
    val PureWhite = Color(0xFFFFFFFF)
    val OnWhite = Color(0xFF0D0E10)
    val WhiteGlassFill = Color(0x1AFFFFFF)

    // Atmospheric sky blue (from m1ca logo & Pro header) & emerald analytics pulse
    val SkyBlue = Color(0xFF4FA8FF)
    val SkyBlueSoft = Color(0xFF7CC2FF)
    val SkyBlueFill = Color(0x244FA8FF)
    val SkyBlueBorder = Color(0x524FA8FF)

    val Emerald = Color(0xFF22C55E)
    val EmeraldFill = Color(0x2022C55E)
    val Amber = Color(0xFFF59E0B)
    val Danger = Color(0xFFF87171)
    val DangerFill = Color(0x22F87171)

    // Clean high-contrast typography colors
    val TextPrimary = Color(0xFFF5F6F8)
    val TextSecondary = Color(0xFFA0A5B0)
    val TextMuted = Color(0xFF6B707B)
}

object M1caSpacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 20.dp
    val xxl = 28.dp
    val FloatingNavClearance = 94.dp
}

object M1caRadius {
    val sm = 12.dp
    val md = 18.dp
    val lg = 24.dp
    val sheet = 28.dp
    val capsule = 999.dp
}

/**
 * Balanced smoked-glass surface with hardware backdrop blur on Android 12+ and smooth frosted fallback on API 26–30.
 * Foreground content stays 100% razor sharp.
 */
@Composable
fun SmokedGlassBox(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(M1caRadius.md),
    surfaceColor: Color = M1caColors.SmokeGlass,
    borderColor: Color = M1caColors.GlassBorder,
    shadowElevation: Dp = 14.dp,
    blurRadius: Dp = 18.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val rimBrush = Brush.verticalGradient(
        colors = listOf(M1caColors.SpecularHighlight, Color.Transparent)
    )
    Box(
        modifier = modifier
            .shadow(
                elevation = shadowElevation,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.7f),
                spotColor = Color.Black.copy(alpha = 0.8f)
            )
            .clip(shape)
            .background(surfaceColor)
            .border(1.dp, borderColor, shape)
    ) {
        val backdropModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Modifier.matchParentSize().blur(blurRadius).background(rimBrush)
        } else {
            Modifier.matchParentSize().background(rimBrush)
        }
        Box(modifier = backdropModifier)
        content()
    }
}

/**
 * Official m1ca squircle logo badge rendered from the user's supplied logo asset.
 */
@Composable
fun M1caLogoBadge(
    size: Dp = 44.dp,
    cornerRadius: Dp = 13.dp,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(cornerRadius)
    Image(
        painter = painterResource(id = R.drawable.m1ca_logo),
        contentDescription = "m1ca logo",
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(size)
            .shadow(10.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(shape)
            .border(1.dp, M1caColors.GlassBorderStrong, shape)
    )
}

private val M1caColorScheme = darkColorScheme(
    primary = M1caColors.PureWhite,
    onPrimary = M1caColors.OnWhite,
    secondary = M1caColors.SkyBlue,
    onSecondary = M1caColors.OnWhite,
    background = M1caColors.Canvas,
    onBackground = M1caColors.TextPrimary,
    surface = M1caColors.ElevatedSurface,
    onSurface = M1caColors.TextPrimary,
    surfaceVariant = M1caColors.SmokeGlass,
    onSurfaceVariant = M1caColors.TextSecondary,
    outline = M1caColors.GlassBorder,
    error = M1caColors.Danger,
    onError = M1caColors.OnWhite
)

val M1caTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 29.sp,
        lineHeight = 35.sp,
        letterSpacing = (-0.6).sp,
        color = M1caColors.TextPrimary
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.3).sp,
        color = M1caColors.TextPrimary
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.2).sp,
        color = M1caColors.TextPrimary
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        color = M1caColors.TextPrimary
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        color = M1caColors.TextPrimary
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp,
        color = M1caColors.TextSecondary
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        color = M1caColors.TextPrimary
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 15.sp,
        color = M1caColors.TextSecondary
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 13.sp,
        letterSpacing = 0.35.sp,
        color = M1caColors.TextMuted
    )
)

@Composable
fun M1caTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = M1caColorScheme,
        typography = M1caTypography,
        content = content
    )
}
