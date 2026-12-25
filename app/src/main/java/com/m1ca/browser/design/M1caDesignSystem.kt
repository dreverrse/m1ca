package com.m1ca.browser.design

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
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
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

/**
 * m1ca Blue & White Liquid Glass Design System — matched directly to the m1ca logo:
 * - Luminous sky-blue to pure ice-white studio gradient canvas
 * - Milky frosted white glass cards with crisp specular borders & soft blue ambient shadows
 * - Deep Midnight Navy (#071226) ink & Electric m1ca Blue (#2563EB) interactive accents
 */
object M1caColors {
    // Luminous blue-white canvas matching the m1ca logo backdrop
    val Canvas = Color(0xFFF1F7FF)
    val CanvasTopSky = Color(0xFFD6E8FF)
    val CanvasDeep = Color(0xFFE4EFFD)
    val ElevatedSurface = Color(0xFFFFFFFF)

    // Translucent frosted white glass surfaces
    val SmokeGlass = Color(0xCCFFFFFF)
    val SmokeGlassStrong = Color(0xEBFFFFFF)
    val SmokeGlassSubtle = Color(0x99FFFFFF)
    val CapsuleGlass = Color(0xB8FFFFFF)

    // Subtle frosted rim borders
    val GlassBorder = Color(0x242563EB)
    val GlassBorderStrong = Color(0x4D2563EB)
    val GlassBorderSubtle = Color(0x162563EB)
    val SpecularHighlight = Color(0xE0FFFFFF)

    // Primary interactive buttons & active pills (Vibrant m1ca Blue + crisp White text)
    val PureWhite = Color(0xFF2563EB)          // Primary active fill (m1ca Blue)
    val OnWhite = Color(0xFFFFFFFF)            // Crisp Pure White on m1ca Blue
    val PureSurfaceWhite = Color(0xFFFFFFFF)
    val WhiteGlassFill = Color(0x162563EB)

    // Sky & Azure Accents (directly sampled from m1ca logo)
    val SkyBlue = Color(0xFF2563EB)
    val SkyBlueSoft = Color(0xFF1D4ED8)
    val SkyBlueLight = Color(0xFF60A5FA)
    val SkyBlueFill = Color(0x1A2563EB)
    val SkyBlueBorder = Color(0x4A2563EB)

    // High-contrast semantic status colors on light glass
    val Emerald = Color(0xFF059669)
    val EmeraldFill = Color(0x1C059669)
    val Amber = Color(0xFFD97706)
    val Danger = Color(0xFFDC2626)
    val DangerFill = Color(0x18DC2626)

    // Midnight Navy Ink (exact color of the stepped M in m1ca logo)
    val TextPrimary = Color(0xFF071226)
    val TextSecondary = Color(0xFF475B78)
    val TextMuted = Color(0xFF7B8FA8)

    val StudioBackdropBrush = Brush.verticalGradient(
        colors = listOf(
            Color(0xFFD4E7FF),
            Color(0xFFEAF3FF),
            Color(0xFFF7FAFF),
            Color(0xFFFFFFFF)
        )
    )
}

object M1caSpacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 20.dp
    val xxl = 28.dp
    val FloatingNavClearance = 104.dp
}

object M1caRadius {
    val sm = 12.dp
    val md = 18.dp
    val lg = 24.dp
    val sheet = 28.dp
    val capsule = 999.dp
}

@OptIn(ExperimentalTextApi::class)
val PlusJakartaFontFamily: FontFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700)))
)

@OptIn(ExperimentalTextApi::class)
val JetBrainsMonoFamily: FontFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
    Font(R.font.jetbrains_mono, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
    Font(R.font.jetbrains_mono, FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600)))
)

@OptIn(ExperimentalTextApi::class)
val LoraSerifFamily: FontFamily = FontFamily(
    Font(R.font.lora_regular, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
    Font(R.font.lora_regular, FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600)))
)

fun Modifier.springClickable(
    enabled: Boolean = true,
    pressedScale: Float = 0.965f,
    onClick: () -> Unit
): Modifier = composed {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
        label = "springPressScale"
    )
    this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .clickable(interactionSource = interaction, indication = null, enabled = enabled, onClick = onClick)
}

/**
 * Luminous Blue-White Frosted Glass Box with soft blue ambient shadow and crisp white top sheen.
 */
@Composable
fun SmokedGlassBox(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(M1caRadius.md),
    surfaceColor: Color = M1caColors.SmokeGlass,
    borderColor: Color = M1caColors.GlassBorder,
    shadowElevation: Dp = 8.dp,
    useBackdropBlur: Boolean = false,
    blurRadius: Dp = 18.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val sheenBrush = remember {
        Brush.verticalGradient(
            colors = listOf(Color(0x99FFFFFF), Color(0x00FFFFFF))
        )
    }
    Box(
        modifier = modifier
            .shadow(
                elevation = shadowElevation,
                shape = shape,
                ambientColor = Color(0x332563EB),
                spotColor = Color(0x291E40AF)
            )
            .clip(shape)
            .background(surfaceColor)
            .border(1.dp, borderColor, shape)
    ) {
        Box(modifier = Modifier.matchParentSize().background(sheenBrush))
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
            .shadow(10.dp, shape, ambientColor = Color(0x442563EB), spotColor = Color(0x331D4ED8))
            .clip(shape)
            .border(1.dp, Color.White.copy(alpha = 0.85f), shape)
    )
}

private val M1caColorScheme = lightColorScheme(
    primary = M1caColors.SkyBlue,
    onPrimary = Color.White,
    secondary = M1caColors.SkyBlueLight,
    onSecondary = M1caColors.TextPrimary,
    background = M1caColors.Canvas,
    onBackground = M1caColors.TextPrimary,
    surface = M1caColors.ElevatedSurface,
    onSurface = M1caColors.TextPrimary,
    surfaceVariant = M1caColors.SmokeGlass,
    onSurfaceVariant = M1caColors.TextSecondary,
    outline = M1caColors.GlassBorder,
    error = M1caColors.Danger,
    onError = Color.White
)

val M1caTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 27.sp,
        lineHeight = 33.sp,
        letterSpacing = (-0.6).sp,
        color = M1caColors.TextPrimary
    ),
    headlineMedium = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.35).sp,
        color = M1caColors.TextPrimary
    ),
    titleLarge = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.25).sp,
        color = M1caColors.TextPrimary
    ),
    titleMedium = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.5.sp,
        lineHeight = 20.sp,
        letterSpacing = (-0.15).sp,
        color = M1caColors.TextPrimary
    ),
    bodyLarge = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.5.sp,
        lineHeight = 21.sp,
        color = M1caColors.TextPrimary
    ),
    bodyMedium = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.5.sp,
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
        letterSpacing = 0.2.sp,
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
