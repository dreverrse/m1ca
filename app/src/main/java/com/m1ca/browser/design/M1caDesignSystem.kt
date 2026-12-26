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
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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

@Immutable
data class M1caPalette(
    val isDark: Boolean,
    val canvas: Color,
    val canvasTopSky: Color,
    val canvasDeep: Color,
    val elevatedSurface: Color,
    val smokeGlass: Color,
    val smokeGlassStrong: Color,
    val smokeGlassSubtle: Color,
    val capsuleGlass: Color,
    val glassBorder: Color,
    val glassBorderStrong: Color,
    val glassBorderSubtle: Color,
    val specularHighlight: Color,
    val pureWhite: Color,
    val onWhite: Color,
    val pureSurfaceWhite: Color,
    val whiteGlassFill: Color,
    val skyBlue: Color,
    val skyBlueSoft: Color,
    val skyBlueLight: Color,
    val skyBlueFill: Color,
    val skyBlueBorder: Color,
    val emerald: Color,
    val emeraldFill: Color,
    val amber: Color,
    val danger: Color,
    val dangerFill: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val studioBackdropBrush: Brush,
    val glassSheenTop: Color,
    val ambientShadow: Color,
    val spotShadow: Color,
    val dockSurface: Color,
    val dockTopHighlight: Color,
    val dockBottomTint: Color,
    val dockBorder: Color,
    val dockActiveIcon: Color,
    val dockInactiveIcon: Color,
    val dockActiveDot: Color,
    val searchOverlayScrim: Color
)

/**
 * Light Mode — Blue & White Studio Liquid Glass (matched directly to the m1ca logo).
 */
val LightM1caPalette = M1caPalette(
    isDark = false,
    canvas = Color(0xFFF1F7FF),
    canvasTopSky = Color(0xFFD6E8FF),
    canvasDeep = Color(0xFFE4EFFD),
    elevatedSurface = Color(0xFFFFFFFF),
    smokeGlass = Color(0xCCFFFFFF),
    smokeGlassStrong = Color(0xEBFFFFFF),
    smokeGlassSubtle = Color(0x99FFFFFF),
    capsuleGlass = Color(0xB8FFFFFF),
    glassBorder = Color(0x242563EB),
    glassBorderStrong = Color(0x4D2563EB),
    glassBorderSubtle = Color(0x162563EB),
    specularHighlight = Color(0xE0FFFFFF),
    pureWhite = Color(0xFF2563EB),
    onWhite = Color(0xFFFFFFFF),
    pureSurfaceWhite = Color(0xFFFFFFFF),
    whiteGlassFill = Color(0x162563EB),
    skyBlue = Color(0xFF2563EB),
    skyBlueSoft = Color(0xFF1D4ED8),
    skyBlueLight = Color(0xFF60A5FA),
    skyBlueFill = Color(0x1A2563EB),
    skyBlueBorder = Color(0x4A2563EB),
    emerald = Color(0xFF059669),
    emeraldFill = Color(0x1C059669),
    amber = Color(0xFFD97706),
    danger = Color(0xFFDC2626),
    dangerFill = Color(0x18DC2626),
    textPrimary = Color(0xFF071226),
    textSecondary = Color(0xFF475B78),
    textMuted = Color(0xFF7B8FA8),
    studioBackdropBrush = Brush.verticalGradient(
        colors = listOf(
            Color(0xFFD4E7FF),
            Color(0xFFEAF3FF),
            Color(0xFFF7FAFF),
            Color(0xFFFFFFFF)
        )
    ),
    glassSheenTop = Color(0x88FFFFFF),
    ambientShadow = Color(0x302563EB),
    spotShadow = Color(0x261E40AF),
    dockSurface = Color(0xE0F6FAFF),
    dockTopHighlight = Color(0xAAFFFFFF),
    dockBottomTint = Color(0x44CBE2FF),
    dockBorder = Color(0xF0FFFFFF),
    dockActiveIcon = Color(0xFF2563EB),
    dockInactiveIcon = Color(0x8A071226),
    dockActiveDot = Color(0xFF2563EB),
    searchOverlayScrim = Color(0xD8EBF4FF)
)

/**
 * Dark Mode — Midnight Navy Blue & Ice Glass (night counterpart of the m1ca logo + iPhone dark dock).
 */
val DarkM1caPalette = M1caPalette(
    isDark = true,
    canvas = Color(0xFF070F1E),
    canvasTopSky = Color(0xFF0D1C36),
    canvasDeep = Color(0xFF0D1729),
    elevatedSurface = Color(0xFF111F38),
    smokeGlass = Color(0xCC111D33),
    smokeGlassStrong = Color(0xEB152440),
    smokeGlassSubtle = Color(0x99101B30),
    capsuleGlass = Color(0xCC15233D),
    glassBorder = Color(0x2960A5FA),
    glassBorderStrong = Color(0x5460A5FA),
    glassBorderSubtle = Color(0x1A93C5FD),
    specularHighlight = Color(0x38FFFFFF),
    pureWhite = Color(0xFF3B82F6),
    onWhite = Color(0xFFFFFFFF),
    pureSurfaceWhite = Color(0xFFFFFFFF),
    whiteGlassFill = Color(0x1E60A5FA),
    skyBlue = Color(0xFF60A5FA),
    skyBlueSoft = Color(0xFF93C5FD),
    skyBlueLight = Color(0xFFBFDBFE),
    skyBlueFill = Color(0x2260A5FA),
    skyBlueBorder = Color(0x5260A5FA),
    emerald = Color(0xFF34D399),
    emeraldFill = Color(0x2034D399),
    amber = Color(0xFFFBBF24),
    danger = Color(0xFFF87171),
    dangerFill = Color(0x22F87171),
    textPrimary = Color(0xFFF3F8FF),
    textSecondary = Color(0xFF9EB3CF),
    textMuted = Color(0xFF6E84A3),
    studioBackdropBrush = Brush.verticalGradient(
        colors = listOf(
            Color(0xFF0D1B35),
            Color(0xFF091326),
            Color(0xFF060D1B),
            Color(0xFF050A14)
        )
    ),
    glassSheenTop = Color(0x1EFFFFFF),
    ambientShadow = Color(0x70000000),
    spotShadow = Color(0x55000000),
    dockSurface = Color(0xDC111928),
    dockTopHighlight = Color(0x26FFFFFF),
    dockBottomTint = Color(0x223B82F6),
    dockBorder = Color(0x36FFFFFF),
    dockActiveIcon = Color(0xFFFFFFFF),
    dockInactiveIcon = Color(0x88C4D4EB),
    dockActiveDot = Color(0xFFFFFFFF),
    searchOverlayScrim = Color(0xDC070D19)
)

/**
 * Reactive m1ca Color Tokens — instantly updates every screen when Light ↔ Dark mode toggles.
 */
object M1caColors {
    var activePalette by mutableStateOf(LightM1caPalette)
        private set

    fun setDarkMode(dark: Boolean) {
        val target = if (dark) DarkM1caPalette else LightM1caPalette
        if (activePalette !== target) activePalette = target
    }

    val isDark: Boolean get() = activePalette.isDark
    val Canvas: Color get() = activePalette.canvas
    val CanvasTopSky: Color get() = activePalette.canvasTopSky
    val CanvasDeep: Color get() = activePalette.canvasDeep
    val ElevatedSurface: Color get() = activePalette.elevatedSurface
    val SmokeGlass: Color get() = activePalette.smokeGlass
    val SmokeGlassStrong: Color get() = activePalette.smokeGlassStrong
    val SmokeGlassSubtle: Color get() = activePalette.smokeGlassSubtle
    val CapsuleGlass: Color get() = activePalette.capsuleGlass
    val GlassBorder: Color get() = activePalette.glassBorder
    val GlassBorderStrong: Color get() = activePalette.glassBorderStrong
    val GlassBorderSubtle: Color get() = activePalette.glassBorderSubtle
    val SpecularHighlight: Color get() = activePalette.specularHighlight
    val PureWhite: Color get() = activePalette.pureWhite
    val OnWhite: Color get() = activePalette.onWhite
    val PureSurfaceWhite: Color get() = activePalette.pureSurfaceWhite
    val WhiteGlassFill: Color get() = activePalette.whiteGlassFill
    val SkyBlue: Color get() = activePalette.skyBlue
    val SkyBlueSoft: Color get() = activePalette.skyBlueSoft
    val SkyBlueLight: Color get() = activePalette.skyBlueLight
    val SkyBlueFill: Color get() = activePalette.skyBlueFill
    val SkyBlueBorder: Color get() = activePalette.skyBlueBorder
    val Emerald: Color get() = activePalette.emerald
    val EmeraldFill: Color get() = activePalette.emeraldFill
    val Amber: Color get() = activePalette.amber
    val Danger: Color get() = activePalette.danger
    val DangerFill: Color get() = activePalette.dangerFill
    val TextPrimary: Color get() = activePalette.textPrimary
    val TextSecondary: Color get() = activePalette.textSecondary
    val TextMuted: Color get() = activePalette.textMuted
    val StudioBackdropBrush: Brush get() = activePalette.studioBackdropBrush
    val DockSurface: Color get() = activePalette.dockSurface
    val DockTopHighlight: Color get() = activePalette.dockTopHighlight
    val DockBottomTint: Color get() = activePalette.dockBottomTint
    val DockBorder: Color get() = activePalette.dockBorder
    val DockActiveIcon: Color get() = activePalette.dockActiveIcon
    val DockInactiveIcon: Color get() = activePalette.dockInactiveIcon
    val DockActiveDot: Color get() = activePalette.dockActiveDot
    val SearchOverlayScrim: Color get() = activePalette.searchOverlayScrim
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
 * Zero-Glitch Adaptive Liquid Glass Box — crisp frosted sheen in both Light & Dark Mode at 60-120fps.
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
    val palette = M1caColors.activePalette
    val sheenBrush = remember(palette.isDark) {
        Brush.verticalGradient(
            colors = listOf(palette.glassSheenTop, Color.Transparent)
        )
    }
    Box(
        modifier = modifier
            .shadow(
                elevation = shadowElevation,
                shape = shape,
                ambientColor = palette.ambientShadow,
                spotColor = palette.spotShadow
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
    val palette = M1caColors.activePalette
    Image(
        painter = painterResource(id = R.drawable.m1ca_logo),
        contentDescription = "m1ca logo",
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(size)
            .shadow(10.dp, shape, ambientColor = palette.ambientShadow, spotColor = palette.spotShadow)
            .clip(shape)
            .border(1.dp, if (palette.isDark) Color(0x44FFFFFF) else Color.White.copy(alpha = 0.85f), shape)
    )
}

private fun buildM1caTypography(p: M1caPalette): Typography = Typography(
    displaySmall = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 27.sp,
        lineHeight = 33.sp,
        letterSpacing = (-0.6).sp,
        color = p.textPrimary
    ),
    headlineMedium = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.35).sp,
        color = p.textPrimary
    ),
    titleLarge = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.25).sp,
        color = p.textPrimary
    ),
    titleMedium = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.5.sp,
        lineHeight = 20.sp,
        letterSpacing = (-0.15).sp,
        color = p.textPrimary
    ),
    bodyLarge = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.5.sp,
        lineHeight = 21.sp,
        color = p.textPrimary
    ),
    bodyMedium = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.5.sp,
        color = p.textSecondary
    ),
    labelLarge = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.5.sp,
        lineHeight = 18.sp,
        color = p.textPrimary
    ),
    labelMedium = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 15.sp,
        color = p.textSecondary
    ),
    labelSmall = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 10.5.sp,
        lineHeight = 13.sp,
        letterSpacing = 0.2.sp,
        color = p.textMuted
    )
)

@Composable
fun M1caTheme(
    darkTheme: Boolean = M1caColors.isDark,
    content: @Composable () -> Unit
) {
    M1caColors.setDarkMode(darkTheme)
    val palette = M1caColors.activePalette
    val colorScheme = remember(darkTheme) {
        if (darkTheme) {
            darkColorScheme(
                primary = palette.skyBlue,
                onPrimary = Color.White,
                secondary = palette.skyBlueSoft,
                onSecondary = palette.textPrimary,
                background = palette.canvas,
                onBackground = palette.textPrimary,
                surface = palette.elevatedSurface,
                onSurface = palette.textPrimary,
                surfaceVariant = palette.smokeGlass,
                onSurfaceVariant = palette.textSecondary,
                outline = palette.glassBorder,
                error = palette.danger,
                onError = Color.White
            )
        } else {
            lightColorScheme(
                primary = palette.skyBlue,
                onPrimary = Color.White,
                secondary = palette.skyBlueLight,
                onSecondary = palette.textPrimary,
                background = palette.canvas,
                onBackground = palette.textPrimary,
                surface = palette.elevatedSurface,
                onSurface = palette.textPrimary,
                surfaceVariant = palette.smokeGlass,
                onSurfaceVariant = palette.textSecondary,
                outline = palette.glassBorder,
                error = palette.danger,
                onError = Color.White
            )
        }
    }
    val typography = remember(darkTheme) { buildM1caTypography(palette) }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = typography,
        content = content
    )
}
