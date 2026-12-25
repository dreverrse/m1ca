package com.m1ca.browser.design

import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.m1ca.browser.R

object M1caColors {
    val Canvas = Color(0xFF111214)
    val CanvasDeep = Color(0xFF0B0C0E)
    val ElevatedSurface = Color(0xFF181A1E)

    val SmokeGlass = Color(0xD41E2025)
    val SmokeGlassStrong = Color(0xEB191B20)
    val SmokeGlassSubtle = Color(0xA617191D)
    val CapsuleGlass = Color(0xE8181A1F)

    val GlassBorder = Color(0x22FFFFFF)
    val GlassBorderStrong = Color(0x36FFFFFF)
    val GlassBorderSubtle = Color(0x13FFFFFF)
    val SpecularHighlight = Color(0x16FFFFFF)

    val PureWhite = Color(0xFFFFFFFF)
    val OnWhite = Color(0xFF0C0D0F)
    val WhiteGlassFill = Color(0x1AFFFFFF)

    // Matching the new m1ca stepped-M logo sky-blue palette
    val SkyBlue = Color(0xFF5BA8FF)
    val SkyBlueSoft = Color(0xFF8CC5FF)
    val SkyBlueFill = Color(0x245BA8FF)
    val SkyBlueBorder = Color(0x525BA8FF)

    val Emerald = Color(0xFF22C55E)
    val EmeraldFill = Color(0x2022C55E)
    val Amber = Color(0xFFF59E0B)
    val Danger = Color(0xFFF87171)
    val DangerFill = Color(0x22F87171)

    val TextPrimary = Color(0xFFF5F6F8)
    val TextSecondary = Color(0xFFA0A6B2)
    val TextMuted = Color(0xFF696F7A)
}

object M1caSpacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 20.dp
    val xxl = 28.dp
    val FloatingNavClearance = 96.dp
}

object M1caRadius {
    val sm = 12.dp
    val md = 18.dp
    val lg = 24.dp
    val sheet = 28.dp
    val capsule = 999.dp
}

/**
 * Custom Gen-Z Typography Families:
 * - Plus Jakarta Sans (clean geometric UI)
 * - JetBrains Mono (URL bar, telemetry, X-Ray)
 * - Lora (editorial Reader Mode serif)
 */
@OptIn(ExperimentalTextApi::class)
val PlusJakartaFontFamily: FontFamily = FontFamily(
    Font(
        resId = R.font.plus_jakarta_sans,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(400))
    ),
    Font(
        resId = R.font.plus_jakarta_sans,
        weight = FontWeight.Medium,
        variationSettings = FontVariation.Settings(FontVariation.weight(500))
    ),
    Font(
        resId = R.font.plus_jakarta_sans,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(600))
    ),
    Font(
        resId = R.font.plus_jakarta_sans,
        weight = FontWeight.Bold,
        variationSettings = FontVariation.Settings(FontVariation.weight(700))
    )
)

@OptIn(ExperimentalTextApi::class)
val JetBrainsMonoFamily: FontFamily = FontFamily(
    Font(
        resId = R.font.jetbrains_mono,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(400))
    ),
    Font(
        resId = R.font.jetbrains_mono,
        weight = FontWeight.Medium,
        variationSettings = FontVariation.Settings(FontVariation.weight(500))
    ),
    Font(
        resId = R.font.jetbrains_mono,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(600))
    )
)

@OptIn(ExperimentalTextApi::class)
val LoraSerifFamily: FontFamily = FontFamily(
    Font(
        resId = R.font.lora_regular,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(400))
    ),
    Font(
        resId = R.font.lora_regular,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(600))
    )
)

/**
 * GPU-accelerated spring micro-scale press modifier for tactile 120fps interactions.
 */
fun Modifier.springClickable(
    enabled: Boolean = true,
    pressedScale: Float = 0.965f,
    onClick: () -> Unit
): Modifier = composed {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "springPressScale"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interaction,
            indication = null,
            enabled = enabled,
            onClick = onClick
        )
}

/**
 * Balanced smoked-glass surface optimized for 60–120fps:
 * - Static floating chrome enables hardware backdrop blur on Android 12+ with frosted fallback on API 26–30.
 * - Scrolling list items default to zero-blur translucent glass for locked 120fps scrolling.
 */
@Composable
fun SmokedGlassBox(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(M1caRadius.md),
    surfaceColor: Color = M1caColors.SmokeGlass,
    borderColor: Color = M1caColors.GlassBorder,
    shadowElevation: Dp = 10.dp,
    useBackdropBlur: Boolean = false,
    blurRadius: Dp = 18.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val rimBrush = remember {
        Brush.verticalGradient(colors = listOf(M1caColors.SpecularHighlight, Color.Transparent))
    }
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
            .border(1.dp, borderColor, shape)
    ) {
        val backdropModifier = if (useBackdropBlur && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Modifier.matchParentSize().blur(blurRadius).background(rimBrush)
        } else {
            Modifier.matchParentSize().background(rimBrush)
        }
        Box(modifier = backdropModifier)
        content()
    }
}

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
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.7).sp,
        color = M1caColors.TextPrimary
    ),
    headlineMedium = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 21.sp,
        lineHeight = 27.sp,
        letterSpacing = (-0.4).sp,
        color = M1caColors.TextPrimary
    ),
    titleLarge = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        lineHeight = 23.sp,
        letterSpacing = (-0.25).sp,
        color = M1caColors.TextPrimary
    ),
    titleMedium = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = (-0.15).sp,
        color = M1caColors.TextPrimary
    ),
    bodyLarge = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        color = M1caColors.TextPrimary
    ),
    bodyMedium = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp,
        color = M1caColors.TextSecondary
    ),
    labelLarge = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.5.sp,
        lineHeight = 18.sp,
        color = M1caColors.TextPrimary
    ),
    labelMedium = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 15.sp,
        color = M1caColors.TextSecondary
    ),
    labelSmall = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 10.5.sp,
        lineHeight = 13.sp,
        letterSpacing = 0.25.sp,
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
