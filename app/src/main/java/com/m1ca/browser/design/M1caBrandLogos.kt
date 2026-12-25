package com.m1ca.browser.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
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

/**
 * Crisp, zero-bloat brand logo badges for Home Top Sites (Google, YouTube, Wikipedia, GitHub, DuckDuckGo).
 */
@Composable
fun GoogleLogoBadge(size: Dp = 40.dp) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(Color.White),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size * 0.56f)) {
            val stroke = Stroke(width = this.size.width * 0.21f, cap = StrokeCap.Butt)
            val inset = stroke.width / 2f
            val arcSize = Size(this.size.width - stroke.width, this.size.height - stroke.width)
            val topLeft = Offset(inset, inset)

            // Red top arc
            drawArc(Color(0xFFEA4335), startAngle = 215f, sweepAngle = 100f, useCenter = false, topLeft = topLeft, size = arcSize, style = stroke)
            // Yellow left arc
            drawArc(Color(0xFFFBBC05), startAngle = 140f, sweepAngle = 78f, useCenter = false, topLeft = topLeft, size = arcSize, style = stroke)
            // Green bottom arc
            drawArc(Color(0xFF34A853), startAngle = 42f, sweepAngle = 102f, useCenter = false, topLeft = topLeft, size = arcSize, style = stroke)
            // Blue right arc
            drawArc(Color(0xFF4285F4), startAngle = -8f, sweepAngle = 55f, useCenter = false, topLeft = topLeft, size = arcSize, style = stroke)
            // Blue horizontal crossbar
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
fun YouTubeLogoBadge(size: Dp = 40.dp) {
    val shape = RoundedCornerShape(12.dp)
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
fun WikipediaLogoBadge(size: Dp = 40.dp) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(Color(0xFFF3F4F6)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "W",
            style = TextStyle(
                fontFamily = LoraSerifFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 20.sp,
                color = Color(0xFF111214)
            )
        )
    }
}

@Composable
fun GitHubLogoBadge(size: Dp = 40.dp) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(Color(0xFF24292F))
            .border(1.dp, Color(0x28FFFFFF), shape),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size * 0.58f)) {
            val w = this.size.width
            val h = this.size.height
            // Clean minimalist GitHub cat-head silhouette
            drawCircle(color = Color.White, radius = w * 0.33f, center = Offset(w * 0.5f, h * 0.52f))
            val leftEar = Path().apply {
                moveTo(w * 0.22f, h * 0.42f)
                lineTo(w * 0.24f, h * 0.16f)
                lineTo(w * 0.42f, h * 0.28f)
                close()
            }
            val rightEar = Path().apply {
                moveTo(w * 0.78f, h * 0.42f)
                lineTo(w * 0.76f, h * 0.16f)
                lineTo(w * 0.58f, h * 0.28f)
                close()
            }
            drawPath(leftEar, Color.White)
            drawPath(rightEar, Color.White)
            // Subtle dark face eyes
            drawCircle(color = Color(0xFF24292F), radius = w * 0.055f, center = Offset(w * 0.39f, h * 0.52f))
            drawCircle(color = Color(0xFF24292F), radius = w * 0.055f, center = Offset(w * 0.61f, h * 0.52f))
            // Body base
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
fun DuckDuckGoLogoBadge(size: Dp = 40.dp) {
    val shape = RoundedCornerShape(12.dp)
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
            // Duck head
            drawCircle(color = Color.White, radius = w * 0.30f, center = Offset(w * 0.44f, h * 0.42f))
            // Neck/chest
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(w * 0.26f, h * 0.52f),
                size = Size(w * 0.36f, h * 0.40f),
                cornerRadius = CornerRadius(w * 0.16f, w * 0.16f)
            )
            // Amber bill
            drawRoundRect(
                color = Color(0xFFFBBF24),
                topLeft = Offset(w * 0.58f, h * 0.38f),
                size = Size(w * 0.32f, h * 0.16f),
                cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
            )
            // Eye
            drawCircle(color = Color(0xFF1F2937), radius = w * 0.055f, center = Offset(w * 0.50f, h * 0.38f))
            // Green bow tie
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
fun ToolIconBadge(glyph: Char, tint: Color, bg: Color, size: Dp = 40.dp) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(bg)
            .border(1.dp, M1caColors.GlassBorder, shape),
        contentAlignment = Alignment.Center
    ) {
        IconsaxIcon(glyph = glyph, size = 19.dp, tint = tint)
    }
}
