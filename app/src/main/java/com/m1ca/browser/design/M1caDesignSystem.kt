package com.m1ca.browser.design

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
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
 * Clean iPhone / iOS 18 Design System — 100% SOLID colors, ZERO gradients, ZERO visual noise.
 */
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
    val ambientShadow: Color,
    val spotShadow: Color,
    val dockSurface: Color,
    val dockBorder: Color,
    val dockActiveIcon: Color,
    val dockInactiveIcon: Color,
    val dockActiveDot: Color,
    val searchOverlayScrim: Color,
    val divider: Color
)

/**
 * Light Mode — Clean Solid iPhone White & iOS Grouped Gray (#F2F2F7 + #FFFFFF + #007AFF).
 */
val LightM1caPalette = M1caPalette(
    isDark = false,
    canvas = Color(0xFFF2F2F7),
    canvasTopSky = Color(0xFFF2F2F7),
    canvasDeep = Color(0xFFE5E5EA),
    elevatedSurface = Color(0xFFFFFFFF),
    smokeGlass = Color(0xFFFFFFFF),
    smokeGlassStrong = Color(0xFFFFFFFF),
    smokeGlassSubtle = Color(0xFFEBEBF0),
    capsuleGlass = Color(0xFFFFFFFF),
    glassBorder = Color(0x14000000),
    glassBorderStrong = Color(0x22000000),
    glassBorderSubtle = Color(0x0D000000),
    specularHighlight = Color(0xFFFFFFFF),
    pureWhite = Color(0xFF007AFF),
    onWhite = Color(0xFFFFFFFF),
    pureSurfaceWhite = Color(0xFFFFFFFF),
    whiteGlassFill = Color(0x14007AFF),
    skyBlue = Color(0xFF007AFF),
    skyBlueSoft = Color(0xFF0066D6),
    skyBlueLight = Color(0xFF5AC8FA),
    skyBlueFill = Color(0x16007AFF),
    skyBlueBorder = Color(0x36007AFF),
    emerald = Color(0xFF34C759),
    emeraldFill = Color(0x1A34C759),
    amber = Color(0xFFFF9500),
    danger = Color(0xFFFF3B30),
    dangerFill = Color(0x16FF3B30),
    textPrimary = Color(0xFF111111),
    textSecondary = Color(0xFF6E6E73),
    textMuted = Color(0xFF8E8E93),
    studioBackdropBrush = SolidColor(Color(0xFFF2F2F7)),
    ambientShadow = Color(0x16000000),
    spotShadow = Color(0x14000000),
    dockSurface = Color(0xFFFFFFFF),
    dockBorder = Color(0x18000000),
    dockActiveIcon = Color(0xFF007AFF),
    dockInactiveIcon = Color(0xFF8E8E93),
    dockActiveDot = Color(0xFF007AFF),
    searchOverlayScrim = Color(0xFFF2F2F7),
    divider = Color(0x16000000)
)

/**
 * Dark Mode — Clean Solid iPhone True OLED Black (#000000 + #1C1C1E + #0A84FF).
 */
val DarkM1caPalette = M1caPalette(
    isDark = true,
    canvas = Color(0xFF000000),
    canvasTopSky = Color(0xFF000000),
    canvasDeep = Color(0xFF2C2C2E),
    elevatedSurface = Color(0xFF1C1C1E),
    smokeGlass = Color(0xFF1C1C1E),
    smokeGlassStrong = Color(0xFF1C1C1E),
    smokeGlassSubtle = Color(0xFF2C2C2E),
    capsuleGlass = Color(0xFF1C1C1E),
    glassBorder = Color(0xFF2C2C2E),
    glassBorderStrong = Color(0xFF3A3A3C),
    glassBorderSubtle = Color(0xFF242426),
    specularHighlight = Color(0xFF3A3A3C),
    pureWhite = Color(0xFF0A84FF),
    onWhite = Color(0xFFFFFFFF),
    pureSurfaceWhite = Color(0xFFFFFFFF),
    whiteGlassFill = Color(0x200A84FF),
    skyBlue = Color(0xFF0A84FF),
    skyBlueSoft = Color(0xFF64D2FF),
    skyBlueLight = Color(0xFF64D2FF),
    skyBlueFill = Color(0x240A84FF),
    skyBlueBorder = Color(0x480A84FF),
    emerald = Color(0xFF30D158),
    emeraldFill = Color(0x2030D158),
    amber = Color(0xFFFF9F0A),
    danger = Color(0xFFFF453A),
    dangerFill = Color(0x20FF453A),
    textPrimary = Color(0xFFFFFFFF),
    textSecondary = Color(0xFF8E8E93),
    textMuted = Color(0xFF636366),
    studioBackdropBrush = SolidColor(Color(0xFF000000)),
    ambientShadow = Color(0x40000000),
    spotShadow = Color(0x33000000),
    dockSurface = Color(0xFF1C1C1E),
    dockBorder = Color(0xFF2C2C2E),
    dockActiveIcon = Color(0xFFFFFFFF),
    dockInactiveIcon = Color(0xFF636366),
    dockActiveDot = Color(0xFF0A84FF),
    searchOverlayScrim = Color(0xFF000000),
    divider = Color(0xFF2C2C2E)
)

object M1caColors {
    var activePalette by mutableStateOf(LightM1caPalette)
        private set

    var customPalette by mutableStateOf<M1caPalette?>(null)
        private set

    var customCornerRadiusDp by mutableStateOf(16)
        private set

    var customFontStyle by mutableStateOf("sans")
        private set

    fun setDarkMode(dark: Boolean) {
        if (customPalette != null) return
        val target = if (dark) DarkM1caPalette else LightM1caPalette
        if (activePalette !== target) activePalette = target
    }

    fun applyCustomPalette(palette: M1caPalette?, cornerRadiusDp: Int = 16, fontStyle: String = "sans", fallbackDark: Boolean = false) {
        customPalette = palette
        customCornerRadiusDp = cornerRadiusDp.coerceIn(10, 26)
        customFontStyle = fontStyle
        activePalette = palette ?: if (fallbackDark) DarkM1caPalette else LightM1caPalette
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
    val DockBorder: Color get() = activePalette.dockBorder
    val DockActiveIcon: Color get() = activePalette.dockActiveIcon
    val DockInactiveIcon: Color get() = activePalette.dockInactiveIcon
    val DockActiveDot: Color get() = activePalette.dockActiveDot
    val SearchOverlayScrim: Color get() = activePalette.searchOverlayScrim
    val Divider: Color get() = activePalette.divider
}

object M1caSpacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 20.dp
    val xxl = 28.dp
    val FloatingNavClearance = 98.dp
}

object M1caRadius {
    val sm = 12.dp
    val md = 16.dp
    val lg = 22.dp
    val sheet = 26.dp
    val capsule = 999.dp

    /**
     * Arc UI concentric corner radius helper:
     * inner radius = (outer radius - padding), floored to a clean minimum so nested
     * surfaces share a crisp visual curve.
     */
    fun concentric(outer: Dp, padding: Dp, minRadius: Dp = 6.dp): Dp =
        (outer - padding).coerceAtLeast(minRadius)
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
    pressedScale: Float = M1caMotionTokens.SCALE_MEDIUM,
    onClick: () -> Unit
): Modifier = composed {
    val reducedMotion = rememberReducedMotion()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reducedMotion) pressedScale else 1f,
        animationSpec = M1caMotionTokens.snappySpring(),
        label = "springPressScale"
    )
    this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .clickable(interactionSource = interaction, indication = null, enabled = enabled, onClick = onClick)
}

/**
 * Clean Solid iOS Surface Box — ZERO gradient, ZERO sheen, crisp hairline border.
 */
@Composable
fun SmokedGlassBox(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(M1caRadius.md),
    surfaceColor: Color = M1caColors.SmokeGlass,
    borderColor: Color = M1caColors.GlassBorder,
    shadowElevation: Dp = 0.dp,
    useBackdropBlur: Boolean = false,
    blurRadius: Dp = 0.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = M1caColors.activePalette
    val effectiveElevation = if (shadowElevation > 0.dp && !palette.isDark) shadowElevation.coerceAtMost(4.dp) else 0.dp
    Box(
        modifier = modifier
            .then(
                if (effectiveElevation > 0.dp) {
                    Modifier.shadow(
                        elevation = effectiveElevation,
                        shape = shape,
                        ambientColor = palette.ambientShadow,
                        spotColor = palette.spotShadow
                    )
                } else Modifier
            )
            .clip(shape)
            .background(surfaceColor)
            .border(0.75.dp, borderColor, shape),
        content = content
    )
}

/**
 * Pure Transparent Backgroundless m1ca Stepped-M Vector Emblem (no box, no background!).
 */
@Composable
fun M1caLogoMark(
    height: Dp = 36.dp,
    tint: Color = M1caColors.TextPrimary,
    modifier: Modifier = Modifier
) {
    val width = height * 1.62f
    Canvas(modifier = modifier.width(width).height(height)) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.04f, h * 0.94f)
            lineTo(w * 0.04f, h * 0.48f)
            lineTo(w * 0.21f, h * 0.48f)
            lineTo(w * 0.21f, h * 0.08f)
            lineTo(w * 0.37f, h * 0.08f)
            lineTo(w * 0.56f, h * 0.54f)
            lineTo(w * 0.56f, h * 0.08f)
            lineTo(w * 0.72f, h * 0.08f)
            lineTo(w * 0.96f, h * 0.66f)
            lineTo(w * 0.96f, h * 0.94f)
            lineTo(w * 0.80f, h * 0.94f)
            lineTo(w * 0.61f, h * 0.48f)
            lineTo(w * 0.61f, h * 0.94f)
            lineTo(w * 0.46f, h * 0.94f)
            lineTo(w * 0.28f, h * 0.52f)
            lineTo(w * 0.28f, h * 0.80f)
            lineTo(w * 0.20f, h * 0.94f)
            close()
        }
        val paint = Paint().apply {
            color = tint
            isAntiAlias = true
            pathEffect = PathEffect.cornerPathEffect(h * 0.09f)
        }
        drawIntoCanvas { canvas ->
            canvas.drawPath(path, paint)
        }
    }
}

/**
 * Drop-in logo helper — now renders the clean transparent m1ca emblem with zero background!
 */
@Composable
fun M1caLogoBadge(
    size: Dp = 44.dp,
    cornerRadius: Dp = 13.dp,
    modifier: Modifier = Modifier
) {
    M1caLogoMark(height = size * 0.72f, tint = M1caColors.TextPrimary, modifier = modifier)
}

private fun buildM1caTypography(p: M1caPalette, fontStyle: String): Typography {
    val uiFamily = when (fontStyle) {
        "serif" -> LoraSerifFamily
        "mono" -> JetBrainsMonoFamily
        else -> PlusJakartaFontFamily
    }
    return Typography(
        displaySmall = TextStyle(
            fontFamily = uiFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 27.sp,
            lineHeight = 33.sp,
            letterSpacing = (-0.6).sp,
            color = p.textPrimary
        ),
        headlineMedium = TextStyle(
            fontFamily = uiFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 22.sp,
            lineHeight = 28.sp,
            letterSpacing = (-0.4).sp,
            color = p.textPrimary
        ),
        titleLarge = TextStyle(
            fontFamily = uiFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 17.sp,
            lineHeight = 22.sp,
            letterSpacing = (-0.25).sp,
            color = p.textPrimary
        ),
        titleMedium = TextStyle(
            fontFamily = uiFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
            lineHeight = 20.sp,
            letterSpacing = (-0.15).sp,
            color = p.textPrimary
        ),
        bodyLarge = TextStyle(
            fontFamily = uiFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 15.sp,
            lineHeight = 21.sp,
            color = p.textPrimary
        ),
        bodyMedium = TextStyle(
            fontFamily = uiFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            color = p.textSecondary
        ),
        labelLarge = TextStyle(
            fontFamily = uiFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.5.sp,
            lineHeight = 18.sp,
            color = p.textPrimary
        ),
        labelMedium = TextStyle(
            fontFamily = uiFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            lineHeight = 15.sp,
            color = p.textSecondary
        ),
        labelSmall = TextStyle(
            fontFamily = uiFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp,
            lineHeight = 13.sp,
            letterSpacing = 0.15.sp,
            color = p.textMuted
        )
    )
}

@Composable
fun M1caTheme(
    darkTheme: Boolean = M1caColors.isDark,
    content: @Composable () -> Unit
) {
    if (M1caColors.customPalette == null) {
        M1caColors.setDarkMode(darkTheme)
    }
    val palette = M1caColors.activePalette
    val fontStyle = M1caColors.customFontStyle
    val colorScheme = remember(palette) {
        if (palette.isDark) {
            darkColorScheme(
                primary = palette.skyBlue,
                onPrimary = palette.onWhite,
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
                onPrimary = palette.onWhite,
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
    val typography = remember(palette, fontStyle) { buildM1caTypography(palette, fontStyle) }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = typography,
        content = content
    )
}
