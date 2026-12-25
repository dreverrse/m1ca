package com.m1ca.browser.design

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import com.m1ca.browser.R

/**
 * Authentic Iconsax glyph set sourced directly from
 * https://github.com/luisDanielRoviraContreras/flutter_iconsax (fonts/iconsax.ttf).
 */
object IconsaxGlyph {
    const val HOME: Char = '\ueab2'              // home_2
    const val EXPLORE: Char = '\uea16'           // discover_1
    const val MAGIC_STAR: Char = '\ueaed'        // magic_star
    const val MAGIC_PEN: Char = '\ueaec'         // magicpen
    const val FLASH: Char = '\uea58'             // flash_1
    const val BOOK: Char = '\ue96a'              // book_1
    const val BOOKMARK: Char = '\ue96c'          // bookmark_2
    const val SETTINGS: Char = '\uebde'          // setting_2
    const val SHIELD_TICK: Char = '\uebea'       // shield_tick
    const val LOCK: Char = '\ueae4'              // lock_1
    const val UNLOCK: Char = '\uec51'            // unlock
    const val SEARCH: Char = '\uebcc'            // search_normal_1
    const val ARROW_LEFT: Char = '\ue931'        // arrow_left_2
    const val ARROW_RIGHT: Char = '\ue936'       // arrow_right_3
    const val ARROW_UP: Char = '\ue93e'          // arrow_up
    const val REFRESH: Char = '\ueba6'           // refresh_2
    const val ADD: Char = '\ue908'               // add
    const val CLOSE: Char = '\ue9c8'             // close_circle
    const val TRASH: Char = '\uec44'             // trash
    const val COPY: Char = '\ue9ea'              // copy
    const val TICK_CIRCLE: Char = '\uec32'       // tick_circle
    const val CROWN: Char = '\ue9f4'             // crown_1
    const val CLOCK: Char = '\ue9c6'             // clock
    const val DOWNLOAD: Char = '\uea1e'          // document_download
    const val DOCUMENT_TEXT: Char = '\uea26'     // document_text
    const val TASK_SQUARE: Char = '\uec25'       // task_square
    const val TABS: Char = '\uea33'              // element_3
    const val SPLIT_VIEW: Char = '\uebb8'        // row_vertical
    const val MORE: Char = '\ueb37'              // more
    const val SEND: Char = '\uebda'              // send_2
    const val EYE: Char = '\uea47'               // eye
    const val ACTIVITY: Char = '\ue907'          // activity
    const val CHART: Char = '\ue9b8'             // chart_2
    const val BROOM: Char = '\ue97b'             // broom
    const val MONITOR: Char = '\ueb33'           // monitor
    const val CODE: Char = '\ue9d8'              // code
    const val LAYER: Char = '\ueacf'             // layer
    const val RADAR: Char = '\ueb8b'             // radar_2
    const val CPU: Char = '\ue9ee'               // cpu
    const val GLOBAL: Char = '\uea86'            // global
}

val IconsaxFontFamily: FontFamily = FontFamily(
    Font(resId = R.font.iconsax)
)

@Composable
fun IconsaxIcon(
    glyph: Char,
    size: Dp,
    tint: Color = M1caColors.TextPrimary,
    modifier: Modifier = Modifier
) {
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
