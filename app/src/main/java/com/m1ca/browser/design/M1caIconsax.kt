package com.m1ca.browser.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import com.m1ca.browser.R

object IconsaxGlyph {
    const val HOME: Char = '\ueab2'
    const val EXPLORE: Char = '\uea16'
    const val BRUSH: Char = '\ue97e'
    const val EDIT: Char = '\uea30'
    const val GALLERY: Char = '\uea74'
    const val PAPERCLIP: Char = '\ueb5f'
    const val MESSAGE: Char = '\ueb14'
    const val FLASH: Char = '\uea58'
    const val BOOK: Char = '\ue96a'
    const val BOOKMARK: Char = '\ue96c'
    const val SETTINGS: Char = '\uebde'
    const val SHIELD_TICK: Char = '\uebea'
    const val LOCK: Char = '\ueae4'
    const val UNLOCK: Char = '\uec51'
    const val SEARCH: Char = '\uebcc'
    const val ARROW_LEFT: Char = '\ue931'
    const val ARROW_RIGHT: Char = '\ue936'
    const val ARROW_UP: Char = '\ue93e'
    const val REFRESH: Char = '\ueba6'
    const val ADD: Char = '\ue908'
    const val CLOSE: Char = '\ue9c8'
    const val TRASH: Char = '\uec44'
    const val COPY: Char = '\ue9ea'
    const val TICK_CIRCLE: Char = '\uec32'
    const val CLOCK: Char = '\ue9c6'
    const val DOWNLOAD: Char = '\uea1e'
    const val DOCUMENT_TEXT: Char = '\uea26'
    const val TASK_SQUARE: Char = '\uec25'
    const val TABS: Char = '\uea33'
    const val SPLIT_VIEW: Char = '\uebb8'
    const val MORE: Char = '\ueb37'
    const val SEND: Char = '\uebda'
    const val EYE: Char = '\uea47'
    const val EYE_SLASH: Char = '\uea48'
    const val ACTIVITY: Char = '\ue907'
    const val BROOM: Char = '\ue97b'
    const val MONITOR: Char = '\ueb33'
    const val CODE: Char = '\ue9d8'
    const val LAYER: Char = '\ueacf'
    const val RADAR: Char = '\ueb8b'
    const val CPU: Char = '\ue9ee'
    const val GLOBAL: Char = '\uea86'
    const val SUN: Char = '\uec1d'
    const val CLOUD_SUNNY: Char = '\ue9d7'
    const val MOON: Char = '\ueb36'
    const val SHARE: Char = '\uebe5'
    const val VOLUME_HIGH: Char = '\uec6d'
    const val VOLUME_SLASH: Char = '\uec71'
    const val MAXIMIZE: Char = '\ueafa'
    const val NOTE_FAVORITE: Char = '\ueb51'
    const val CLIPBOARD: Char = '\ue9c4'
}

val IconsaxFontFamily: FontFamily = FontFamily(Font(resId = R.font.iconsax))

@Composable
fun IconsaxIcon(
    glyph: Char,
    size: Dp,
    tint: Color = M1caColors.TextPrimary,
    modifier: Modifier = Modifier
) {
    if (glyph == IconsaxGlyph.REFRESH) {
        // Crisp iOS-style vector Reload icon (always sharp & visible at every size/DPI)
        Canvas(modifier = modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            val strokeWidth = (w * 0.115f).coerceAtLeast(1.8f)
            val pad = strokeWidth * 1.15f
            drawArc(
                color = tint,
                startAngle = -50f,
                sweepAngle = 295f,
                useCenter = false,
                topLeft = Offset(pad, pad),
                size = Size(w - pad * 2f, h - pad * 2f),
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            // Arrowhead at top-right of the arc
            val tipX = w * 0.80f
            val tipY = h * 0.25f
            val arrow = Path().apply {
                moveTo(tipX - w * 0.20f, tipY + h * 0.02f)
                lineTo(tipX + w * 0.03f, tipY + h * 0.04f)
                lineTo(tipX + w * 0.01f, tipY - h * 0.18f)
            }
            drawPath(
                path = arrow,
                color = tint,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
        return
    }
    Text(
        text = glyph.toString(),
        style = TextStyle(
            fontFamily = IconsaxFontFamily,
            fontSize = size.value.sp,
            lineHeight = size.value.sp,
            color = tint,
            textAlign = TextAlign.Center
        ),
        maxLines = 1,
        modifier = modifier
    )
}
