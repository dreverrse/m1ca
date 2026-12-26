package com.m1ca.browser.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.m1ca.browser.privacy.SearchEngine
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Custom Solid iOS-Style Vector Weather Icons (Clear Day/Night, Partly Cloudy, Cloudy, Rain, Mist, Storm).
 */
@Composable
fun WeatherConditionIcon(
    weatherCode: Int,
    isDay: Boolean = true,
    size: Dp = 28.dp,
    modifier: Modifier = Modifier
) {
    val isDark = M1caColors.isDark
    val cloudColor = if (isDark) Color(0xFFE5E5EA) else Color(0xFF8E9AAF)
    val cloudFrontColor = if (isDark) Color(0xFFFFFFFF) else Color(0xFFB8C4D4)
    val sunColor = Color(0xFFFFB300)
    val rainColor = if (isDark) Color(0xFF0A84FF) else Color(0xFF007AFF)
    val boltColor = Color(0xFFFFCC00)
    val moonColor = if (isDark) Color(0xFFFFD60A) else Color(0xFF5856D6)

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        fun drawSun(cx: Float, cy: Float, radius: Float, drawRays: Boolean = true) {
            drawCircle(color = sunColor, radius = radius, center = Offset(cx, cy))
            if (drawRays) {
                val rayCount = 8
                val inner = radius * 1.32f
                val outer = radius * 1.72f
                for (i in 0 until rayCount) {
                    val angle = (i * 2.0 * PI / rayCount)
                    drawLine(
                        color = sunColor,
                        start = Offset(cx + (cos(angle) * inner).toFloat(), cy + (sin(angle) * inner).toFloat()),
                        end = Offset(cx + (cos(angle) * outer).toFloat(), cy + (sin(angle) * outer).toFloat()),
                        strokeWidth = w * 0.075f,
                        cap = StrokeCap.Round
                    )
                }
            }
        }

        fun drawCloud(offsetX: Float, offsetY: Float, scale: Float, color: Color) {
            val cw = w * scale
            val ch = h * scale
            drawCircle(color = color, radius = cw * 0.24f, center = Offset(offsetX + cw * 0.34f, offsetY + ch * 0.56f))
            drawCircle(color = color, radius = cw * 0.30f, center = Offset(offsetX + cw * 0.55f, offsetY + ch * 0.44f))
            drawCircle(color = color, radius = cw * 0.22f, center = Offset(offsetX + cw * 0.76f, offsetY + ch * 0.58f))
            drawRoundRect(
                color = color,
                topLeft = Offset(offsetX + cw * 0.14f, offsetY + ch * 0.54f),
                size = Size(cw * 0.76f, ch * 0.28f),
                cornerRadius = CornerRadius(ch * 0.14f, ch * 0.14f)
            )
        }

        when (weatherCode) {
            0 -> {
                if (isDay) {
                    drawSun(w * 0.50f, h * 0.50f, w * 0.24f, drawRays = true)
                } else {
                    // Clean Crescent Moon + Star
                    drawCircle(color = moonColor, radius = w * 0.30f, center = Offset(w * 0.46f, h * 0.52f))
                    drawCircle(
                        color = if (isDark) Color(0xFF1C1C1E) else Color(0xFFFFFFFF),
                        radius = w * 0.24f,
                        center = Offset(w * 0.58f, h * 0.44f)
                    )
                    drawCircle(color = sunColor, radius = w * 0.055f, center = Offset(w * 0.76f, h * 0.28f))
                }
            }
            1, 2 -> {
                if (isDay) {
                    drawSun(w * 0.64f, h * 0.32f, w * 0.19f, drawRays = true)
                } else {
                    drawCircle(color = moonColor, radius = w * 0.19f, center = Offset(w * 0.66f, h * 0.32f))
                }
                drawCloud(w * 0.02f, h * 0.22f, 0.84f, cloudFrontColor)
            }
            3 -> {
                drawCloud(w * 0.16f, h * 0.12f, 0.74f, cloudColor)
                drawCloud(w * 0.02f, h * 0.26f, 0.82f, cloudFrontColor)
            }
            45, 48 -> {
                drawCloud(w * 0.08f, h * 0.06f, 0.80f, cloudFrontColor)
                val sw = h * 0.075f
                drawLine(cloudColor, Offset(w * 0.18f, h * 0.76f), Offset(w * 0.82f, h * 0.76f), sw, StrokeCap.Round)
                drawLine(cloudColor, Offset(w * 0.26f, h * 0.90f), Offset(w * 0.74f, h * 0.90f), sw, StrokeCap.Round)
            }
            51, 53, 55, 61, 63, 65, 80, 81, 82 -> {
                drawCloud(w * 0.06f, h * 0.04f, 0.84f, cloudFrontColor)
                val sw = w * 0.075f
                drawLine(rainColor, Offset(w * 0.32f, h * 0.74f), Offset(w * 0.25f, h * 0.92f), sw, StrokeCap.Round)
                drawLine(rainColor, Offset(w * 0.52f, h * 0.74f), Offset(w * 0.45f, h * 0.92f), sw, StrokeCap.Round)
                drawLine(rainColor, Offset(w * 0.72f, h * 0.74f), Offset(w * 0.65f, h * 0.92f), sw, StrokeCap.Round)
            }
            95, 96, 99 -> {
                drawCloud(w * 0.06f, h * 0.02f, 0.84f, cloudColor)
                val bolt = Path().apply {
                    moveTo(w * 0.54f, h * 0.60f)
                    lineTo(w * 0.38f, h * 0.80f)
                    lineTo(w * 0.50f, h * 0.80f)
                    lineTo(w * 0.44f, h * 0.98f)
                    lineTo(w * 0.66f, h * 0.74f)
                    lineTo(w * 0.53f, h * 0.74f)
                    close()
                }
                drawPath(bolt, color = boltColor)
            }
            else -> {
                drawSun(w * 0.62f, h * 0.34f, w * 0.18f, drawRays = false)
                drawCloud(w * 0.04f, h * 0.22f, 0.82f, cloudFrontColor)
            }
        }
    }
}

/**
 * Clickable Search Engine Logo Badge — renders crisp solid brand icon for every supported engine.
 */
@Composable
fun SearchEngineBadge(engine: SearchEngine, size: Dp = 28.dp) {
    when (engine) {
        SearchEngine.GOOGLE -> GoogleLogoBadge(size = size, circular = true)
        SearchEngine.DUCKDUCKGO -> DuckDuckGoLogoBadge(size = size, circular = true)
        SearchEngine.BRAVE -> MonogramEngineBadge("B", Color(0xFFFB542B), Color.White, size)
        SearchEngine.STARTPAGE -> MonogramEngineBadge("S", Color(0xFF2563EB), Color.White, size)
        SearchEngine.QWANT -> MonogramEngineBadge("Q", Color(0xFF5C46E6), Color.White, size)
        SearchEngine.MOJEEK -> MonogramEngineBadge("M", Color(0xFF2E9E5B), Color.White, size)
    }
}

@Composable
private fun MonogramEngineBadge(letter: String, bg: Color, fg: Color, size: Dp) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(bg),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = letter,
            style = TextStyle(
                fontFamily = PlusJakartaFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.48f).sp,
                color = fg
            )
        )
    }
}

@Composable
fun GoogleLogoBadge(size: Dp = 44.dp, circular: Boolean = false) {
    val shape = if (circular) CircleShape else RoundedCornerShape(13.dp)
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(Color.White)
            .border(0.6.dp, M1caColors.GlassBorder, shape),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size * 0.56f)) {
            val stroke = Stroke(width = this.size.width * 0.21f, cap = StrokeCap.Butt)
            val inset = stroke.width / 2f
            val arcSize = Size(this.size.width - stroke.width, this.size.height - stroke.width)
            val topLeft = Offset(inset, inset)

            drawArc(Color(0xFFEA4335), startAngle = 215f, sweepAngle = 100f, useCenter = false, topLeft = topLeft, size = arcSize, style = stroke)
            drawArc(Color(0xFFFBBC05), startAngle = 140f, sweepAngle = 78f, useCenter = false, topLeft = topLeft, size = arcSize, style = stroke)
            drawArc(Color(0xFF34A853), startAngle = 42f, sweepAngle = 102f, useCenter = false, topLeft = topLeft, size = arcSize, style = stroke)
            drawArc(Color(0xFF4285F4), startAngle = -8f, sweepAngle = 55f, useCenter = false, topLeft = topLeft, size = arcSize, style = stroke)
            drawLine(
                color = Color(0xFF4285F4),
                start = Offset(this.size.width * 0.52f, this.size.height * 0.5f),
                end = Offset(this.size.width * 0.96f, this.size.height * 0.5f),
                strokeWidth = stroke.width
            )
        }
    }
}

@Composable
fun YouTubeLogoBadge(size: Dp = 44.dp) {
    val shape = RoundedCornerShape(13.dp)
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(Color(0xFFFF0000)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size * 0.52f)) {
            val w = this.size.width
            val h = this.size.height
            val tri = Path().apply {
                moveTo(w * 0.34f, h * 0.22f)
                lineTo(w * 0.34f, h * 0.78f)
                lineTo(w * 0.80f, h * 0.50f)
                close()
            }
            drawPath(tri, color = Color.White)
        }
    }
}

@Composable
fun WikipediaLogoBadge(size: Dp = 44.dp) {
    val shape = RoundedCornerShape(13.dp)
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(Color(0xFFFFFFFF))
            .border(0.6.dp, M1caColors.GlassBorder, shape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "W",
            style = TextStyle(
                fontFamily = LoraSerifFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 21.sp,
                color = Color(0xFF111111)
            )
        )
    }
}

@Composable
fun GitHubLogoBadge(size: Dp = 44.dp) {
    val shape = RoundedCornerShape(13.dp)
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(Color(0xFF24292F)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size * 0.58f)) {
            val w = this.size.width
            val h = this.size.height
            drawCircle(color = Color.White, radius = w * 0.33f, center = Offset(w * 0.5f, h * 0.52f))
            val leftEar = Path().apply {
                moveTo(w * 0.22f, h * 0.42f); lineTo(w * 0.24f, h * 0.16f); lineTo(w * 0.42f, h * 0.28f); close()
            }
            val rightEar = Path().apply {
                moveTo(w * 0.78f, h * 0.42f); lineTo(w * 0.76f, h * 0.16f); lineTo(w * 0.58f, h * 0.28f); close()
            }
            drawPath(leftEar, Color.White)
            drawPath(rightEar, Color.White)
            drawCircle(color = Color(0xFF24292F), radius = w * 0.055f, center = Offset(w * 0.39f, h * 0.52f))
            drawCircle(color = Color(0xFF24292F), radius = w * 0.055f, center = Offset(w * 0.61f, h * 0.52f))
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(w * 0.34f, h * 0.74f),
                size = Size(w * 0.32f, h * 0.22f),
                cornerRadius = CornerRadius(w * 0.12f, w * 0.12f)
            )
        }
    }
}

@Composable
fun DuckDuckGoLogoBadge(size: Dp = 44.dp, circular: Boolean = false) {
    val shape = if (circular) CircleShape else RoundedCornerShape(13.dp)
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(Color(0xFFDE5833)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size * 0.58f)) {
            val w = this.size.width
            val h = this.size.height
            drawCircle(color = Color.White, radius = w * 0.30f, center = Offset(w * 0.44f, h * 0.42f))
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(w * 0.26f, h * 0.52f),
                size = Size(w * 0.36f, h * 0.40f),
                cornerRadius = CornerRadius(w * 0.16f, w * 0.16f)
            )
            drawRoundRect(
                color = Color(0xFFFBBF24),
                topLeft = Offset(w * 0.58f, h * 0.38f),
                size = Size(w * 0.32f, h * 0.16f),
                cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
            )
            drawCircle(color = Color(0xFF1F2937), radius = w * 0.055f, center = Offset(w * 0.50f, h * 0.38f))
            drawRoundRect(
                color = Color(0xFF22C55E),
                topLeft = Offset(w * 0.30f, h * 0.72f),
                size = Size(w * 0.30f, h * 0.12f),
                cornerRadius = CornerRadius(w * 0.06f, w * 0.06f)
            )
        }
    }
}

@Composable
fun ToolIconBadge(glyph: Char, tint: Color, bg: Color, size: Dp = 44.dp) {
    val shape = RoundedCornerShape(13.dp)
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(bg)
            .border(0.6.dp, M1caColors.GlassBorder, shape),
        contentAlignment = Alignment.Center
    ) {
        IconsaxIcon(glyph = glyph, size = 20.dp, tint = tint)
    }
}
