package com.obsidian.browser.design

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Lightweight, bespoke 24dp minimalist vector icon library for Liquid Obsidian.
 * Avoids bundling multi-megabyte icon libraries while staying crisp at every DPI.
 */
object ObsidianIcons {

    private fun strokeIcon(
        name: String,
        strokeWidth: Float = 1.8f,
        block: PathBuilder.() -> Unit
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(
            fill = null,
            stroke = SolidColor(Color.White),
            strokeLineWidth = strokeWidth,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = block
        )
    }.build()

    private fun fillIcon(
        name: String,
        block: PathBuilder.() -> Unit
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(
            fill = SolidColor(Color.White),
            pathFillType = PathFillType.NonZero,
            pathBuilder = block
        )
    }.build()

    val Home: ImageVector by lazy {
        strokeIcon("Home") {
            moveTo(3f, 10.5f)
            lineTo(12f, 3f)
            lineTo(21f, 10.5f)
            moveTo(5.5f, 9f)
            verticalLineTo(19.5f)
            curveTo(5.5f, 20.3f, 6.2f, 21f, 7f, 21f)
            horizontalLineTo(17f)
            curveTo(17.8f, 21f, 18.5f, 20.3f, 18.5f, 19.5f)
            verticalLineTo(9f)
        }
    }

    val Explore: ImageVector by lazy {
        strokeIcon("Explore") {
            moveTo(12f, 3f)
            curveTo(17f, 3f, 21f, 7f, 21f, 12f)
            curveTo(21f, 17f, 17f, 21f, 12f, 21f)
            curveTo(7f, 21f, 3f, 17f, 3f, 12f)
            curveTo(3f, 7f, 7f, 3f, 12f, 3f)
            close()
            moveTo(15.6f, 8.4f)
            lineTo(13.8f, 13.8f)
            lineTo(8.4f, 15.6f)
            lineTo(10.2f, 10.2f)
            close()
        }
    }

    val Sparkle: ImageVector by lazy {
        strokeIcon("Sparkle") {
            moveTo(12f, 3f)
            lineTo(14.2f, 9.8f)
            lineTo(21f, 12f)
            lineTo(14.2f, 14.2f)
            lineTo(12f, 21f)
            lineTo(9.8f, 14.2f)
            lineTo(3f, 12f)
            lineTo(9.8f, 9.8f)
            close()
        }
    }

    val Library: ImageVector by lazy {
        strokeIcon("Library") {
            moveTo(4f, 5f)
            horizontalLineTo(8f)
            verticalLineTo(19f)
            horizontalLineTo(4f)
            close()
            moveTo(10f, 5f)
            horizontalLineTo(14f)
            verticalLineTo(19f)
            horizontalLineTo(10f)
            close()
            moveTo(16.5f, 5.5f)
            lineTo(20.2f, 18.5f)
        }
    }

    val Settings: ImageVector by lazy {
        strokeIcon("Settings") {
            moveTo(4f, 7f)
            horizontalLineTo(14f)
            moveTo(18f, 7f)
            horizontalLineTo(20f)
            moveTo(16f, 5f)
            curveTo(17.1f, 5f, 18f, 5.9f, 18f, 7f)
            curveTo(18f, 8.1f, 17.1f, 9f, 16f, 9f)
            curveTo(14.9f, 9f, 14f, 8.1f, 14f, 7f)
            curveTo(14f, 5.9f, 14.9f, 5f, 16f, 5f)
            close()
            moveTo(4f, 17f)
            horizontalLineTo(6f)
            moveTo(10f, 17f)
            horizontalLineTo(20f)
            moveTo(8f, 15f)
            curveTo(9.1f, 15f, 10f, 15.9f, 10f, 17f)
            curveTo(10f, 18.1f, 9.1f, 19f, 8f, 19f)
            curveTo(6.9f, 19f, 6f, 18.1f, 6f, 17f)
            curveTo(6f, 15.9f, 6.9f, 15f, 8f, 15f)
            close()
        }
    }

    val Shield: ImageVector by lazy {
        strokeIcon("Shield") {
            moveTo(12f, 3f)
            lineTo(19.5f, 6f)
            verticalLineTo(11.5f)
            curveTo(19.5f, 16.2f, 16.3f, 19.9f, 12f, 21.2f)
            curveTo(7.7f, 19.9f, 4.5f, 16.2f, 4.5f, 11.5f)
            verticalLineTo(6f)
            close()
            moveTo(9.2f, 12.1f)
            lineTo(11.1f, 14f)
            lineTo(15f, 10f)
        }
    }

    val Lock: ImageVector by lazy {
        strokeIcon("Lock") {
            moveTo(6f, 11f)
            horizontalLineTo(18f)
            verticalLineTo(20f)
            horizontalLineTo(6f)
            close()
            moveTo(8.5f, 11f)
            verticalLineTo(8f)
            curveTo(8.5f, 6.1f, 10.1f, 4.5f, 12f, 4.5f)
            curveTo(13.9f, 4.5f, 15.5f, 6.1f, 15.5f, 8f)
            verticalLineTo(11f)
        }
    }

    val LockOpen: ImageVector by lazy {
        strokeIcon("LockOpen") {
            moveTo(6f, 11f)
            horizontalLineTo(18f)
            verticalLineTo(20f)
            horizontalLineTo(6f)
            close()
            moveTo(8.5f, 11f)
            verticalLineTo(8f)
            curveTo(8.5f, 6.1f, 10.1f, 4.5f, 12f, 4.5f)
            curveTo(13.6f, 4.5f, 15f, 5.6f, 15.3f, 7f)
        }
    }

    val Search: ImageVector by lazy {
        strokeIcon("Search") {
            moveTo(11f, 4f)
            curveTo(14.9f, 4f, 18f, 7.1f, 18f, 11f)
            curveTo(18f, 14.9f, 14.9f, 18f, 11f, 18f)
            curveTo(7.1f, 18f, 4f, 14.9f, 4f, 11f)
            curveTo(4f, 7.1f, 7.1f, 4f, 11f, 4f)
            close()
            moveTo(16.2f, 16.2f)
            lineTo(20.5f, 20.5f)
        }
    }

    val Back: ImageVector by lazy {
        strokeIcon("Back") {
            moveTo(15f, 5f)
            lineTo(8f, 12f)
            lineTo(15f, 19f)
        }
    }

    val Forward: ImageVector by lazy {
        strokeIcon("Forward") {
            moveTo(9f, 5f)
            lineTo(16f, 12f)
            lineTo(9f, 19f)
        }
    }

    val Reload: ImageVector by lazy {
        strokeIcon("Reload") {
            moveTo(19.5f, 12f)
            curveTo(19.5f, 16.1f, 16.1f, 19.5f, 12f, 19.5f)
            curveTo(7.9f, 19.5f, 4.5f, 16.1f, 4.5f, 12f)
            curveTo(4.5f, 7.9f, 7.9f, 4.5f, 12f, 4.5f)
            curveTo(14.7f, 4.5f, 17f, 5.9f, 18.3f, 8f)
            moveTo(19f, 4.5f)
            verticalLineTo(8.5f)
            horizontalLineTo(15f)
        }
    }

    val Plus: ImageVector by lazy {
        strokeIcon("Plus") {
            moveTo(12f, 5f)
            verticalLineTo(19f)
            moveTo(5f, 12f)
            horizontalLineTo(19f)
        }
    }

    val Close: ImageVector by lazy {
        strokeIcon("Close") {
            moveTo(6f, 6f)
            lineTo(18f, 18f)
            moveTo(18f, 6f)
            lineTo(6f, 18f)
        }
    }

    val Burn: ImageVector by lazy {
        strokeIcon("Burn") {
            moveTo(12.5f, 3f)
            curveTo(13f, 6.2f, 10.5f, 8f, 10.5f, 10.5f)
            curveTo(10.5f, 11.8f, 11.4f, 12.8f, 12.5f, 12.8f)
            curveTo(13.8f, 12.8f, 14.5f, 11.6f, 14.7f, 10.2f)
            curveTo(16.8f, 11.8f, 18f, 13.8f, 18f, 16f)
            curveTo(18f, 19f, 15.3f, 21f, 12f, 21f)
            curveTo(8.7f, 21f, 6f, 19f, 6f, 15.8f)
            curveTo(6f, 11.8f, 9.2f, 8.2f, 12.5f, 3f)
            close()
        }
    }

    val Bookmark: ImageVector by lazy {
        strokeIcon("Bookmark") {
            moveTo(6.5f, 4f)
            horizontalLineTo(17.5f)
            verticalLineTo(20f)
            lineTo(12f, 16f)
            lineTo(6.5f, 20f)
            close()
        }
    }

    val BookmarkFilled: ImageVector by lazy {
        fillIcon("BookmarkFilled") {
            moveTo(6.5f, 4f)
            horizontalLineTo(17.5f)
            verticalLineTo(20f)
            lineTo(12f, 16f)
            lineTo(6.5f, 20f)
            close()
        }
    }

    val History: ImageVector by lazy {
        strokeIcon("History") {
            moveTo(4.5f, 12f)
            curveTo(4.5f, 16.1f, 7.9f, 19.5f, 12f, 19.5f)
            curveTo(16.1f, 19.5f, 19.5f, 16.1f, 19.5f, 12f)
            curveTo(19.5f, 7.9f, 16.1f, 4.5f, 12f, 4.5f)
            curveTo(9.3f, 4.5f, 6.9f, 6f, 5.6f, 8.2f)
            moveTo(5f, 4.5f)
            verticalLineTo(8.5f)
            horizontalLineTo(9f)
            moveTo(12f, 8.2f)
            verticalLineTo(12.2f)
            lineTo(14.8f, 13.8f)
        }
    }

    val Download: ImageVector by lazy {
        strokeIcon("Download") {
            moveTo(12f, 4f)
            verticalLineTo(15f)
            moveTo(7.5f, 11f)
            lineTo(12f, 15.5f)
            lineTo(16.5f, 11f)
            moveTo(5f, 19.5f)
            horizontalLineTo(19f)
        }
    }

    val Reader: ImageVector by lazy {
        strokeIcon("Reader") {
            moveTo(5f, 6f)
            horizontalLineTo(19f)
            moveTo(5f, 10f)
            horizontalLineTo(19f)
            moveTo(5f, 14f)
            horizontalLineTo(15f)
            moveTo(5f, 18f)
            horizontalLineTo(12f)
        }
    }

    val Send: ImageVector by lazy {
        strokeIcon("Send") {
            moveTo(20f, 4f)
            lineTo(11f, 13f)
            moveTo(20f, 4f)
            lineTo(14.2f, 20f)
            lineTo(11f, 13f)
            lineTo(4f, 9.8f)
            close()
        }
    }

    val Bolt: ImageVector by lazy {
        strokeIcon("Bolt") {
            moveTo(13.5f, 3f)
            lineTo(6f, 13.5f)
            horizontalLineTo(12f)
            lineTo(10.5f, 21f)
            lineTo(18f, 10.5f)
            horizontalLineTo(12f)
            close()
        }
    }

    val Globe: ImageVector by lazy {
        strokeIcon("Globe") {
            moveTo(12f, 3f)
            curveTo(17f, 3f, 21f, 7f, 21f, 12f)
            curveTo(21f, 17f, 17f, 21f, 12f, 21f)
            curveTo(7f, 21f, 3f, 17f, 3f, 12f)
            curveTo(3f, 7f, 7f, 3f, 12f, 3f)
            close()
            moveTo(3.5f, 12f)
            horizontalLineTo(20.5f)
            moveTo(12f, 3f)
            curveTo(14.8f, 6f, 14.8f, 18f, 12f, 21f)
            moveTo(12f, 3f)
            curveTo(9.2f, 6f, 9.2f, 18f, 12f, 21f)
        }
    }

    val Tasks: ImageVector by lazy {
        strokeIcon("Tasks") {
            moveTo(9f, 7f)
            horizontalLineTo(19f)
            moveTo(9f, 12f)
            horizontalLineTo(19f)
            moveTo(9f, 17f)
            horizontalLineTo(19f)
            moveTo(4.5f, 7f)
            lineTo(5.8f, 8.2f)
            lineTo(7.5f, 6f)
            moveTo(4.5f, 12f)
            lineTo(5.8f, 13.2f)
            lineTo(7.5f, 11f)
            moveTo(4.5f, 17f)
            lineTo(5.8f, 18.2f)
            lineTo(7.5f, 16f)
        }
    }

    val Tabs: ImageVector by lazy {
        strokeIcon("Tabs") {
            moveTo(5f, 8f)
            horizontalLineTo(16f)
            verticalLineTo(19f)
            horizontalLineTo(5f)
            close()
            moveTo(8f, 5f)
            horizontalLineTo(19f)
            verticalLineTo(16f)
        }
    }

    val Trash: ImageVector by lazy {
        strokeIcon("Trash") {
            moveTo(4.5f, 7f)
            horizontalLineTo(19.5f)
            moveTo(9f, 4.5f)
            horizontalLineTo(15f)
            moveTo(6.5f, 7f)
            lineTo(7.5f, 19.5f)
            horizontalLineTo(16.5f)
            lineTo(17.5f, 7f)
            moveTo(10f, 11f)
            verticalLineTo(16f)
            moveTo(14f, 11f)
            verticalLineTo(16f)
        }
    }

    val Copy: ImageVector by lazy {
        strokeIcon("Copy") {
            moveTo(9f, 9f)
            horizontalLineTo(19f)
            verticalLineTo(19f)
            horizontalLineTo(9f)
            close()
            moveTo(5f, 15f)
            verticalLineTo(5f)
            horizontalLineTo(15f)
        }
    }

    val Check: ImageVector by lazy {
        strokeIcon("Check") {
            moveTo(5f, 12.5f)
            lineTo(9.8f, 17f)
            lineTo(19f, 7.5f)
        }
    }

    val Crown: ImageVector by lazy {
        strokeIcon("Crown") {
            moveTo(4f, 17.5f)
            lineTo(5.5f, 8f)
            lineTo(9.8f, 11.5f)
            lineTo(12f, 6f)
            lineTo(14.2f, 11.5f)
            lineTo(18.5f, 8f)
            lineTo(20f, 17.5f)
            close()
        }
    }

    val More: ImageVector by lazy {
        fillIcon("More") {
            moveTo(12f, 5.5f)
            curveTo(12.8f, 5.5f, 13.5f, 6.2f, 13.5f, 7f)
            curveTo(13.5f, 7.8f, 12.8f, 8.5f, 12f, 8.5f)
            curveTo(11.2f, 8.5f, 10.5f, 7.8f, 10.5f, 7f)
            curveTo(10.5f, 6.2f, 11.2f, 5.5f, 12f, 5.5f)
            close()
            moveTo(12f, 10.5f)
            curveTo(12.8f, 10.5f, 13.5f, 11.2f, 13.5f, 12f)
            curveTo(13.5f, 12.8f, 12.8f, 13.5f, 12f, 13.5f)
            curveTo(11.2f, 13.5f, 10.5f, 12.8f, 10.5f, 12f)
            curveTo(10.5f, 11.2f, 11.2f, 10.5f, 12f, 10.5f)
            close()
            moveTo(12f, 15.5f)
            curveTo(12.8f, 15.5f, 13.5f, 16.2f, 13.5f, 17f)
            curveTo(13.5f, 17.8f, 12.8f, 18.5f, 12f, 18.5f)
            curveTo(11.2f, 18.5f, 10.5f, 17.8f, 10.5f, 17f)
            curveTo(10.5f, 16.2f, 11.2f, 15.5f, 12f, 15.5f)
            close()
        }
    }
}
