package com.m1ca.browser.design

import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin

/**
 * Unified Motion Token Scale for m1ca — grounded in Transitions.dev, Transitions Polish,
 * Transitions DS, Arc UI, and BoardUI motion rules:
 * - Asymmetric open/close timings (opens invite, closes get out of the way)
 * - Smooth-out cubic bezier default: cubic-bezier(0.22, 1, 0.36, 1)
 * - Every animation respects Android's system reduced-motion setting (ANIMATOR_DURATION_SCALE == 0)
 */
object M1caMotionTokens {
    // Durations (ms) — aligned to Transitions.dev --duration-* scale
    const val DURATION_STAGGER = 40
    const val DURATION_MICRO = 80
    const val DURATION_QUICK = 150       // modal/dropdown close, text swap, hover
    const val DURATION_FAST = 250        // modal/dropdown open, tabs sliding, page slide, icon swap
    const val DURATION_MEDIUM = 350      // panel/toast close
    const val DURATION_SLOW = 400        // panel open, skeleton reveal
    const val DURATION_VERY_SLOW = 500   // emphasis moments, badge appear, success check

    // Easings — aligned to Transitions.dev --ease-* scale
    val EaseSmoothOut: Easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
    val EaseInOut: Easing = FastOutSlowInEasing
    val EaseOut: Easing = LinearOutSlowInEasing
    val EaseLinear: Easing = LinearEasing
    val EaseBounce: Easing = CubicBezierEasing(0.34f, 1.36f, 0.64f, 1f)
    val EaseBounceStrong: Easing = CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f)

    // Pre-scales (always settle to 1f)
    const val SCALE_LARGE = 0.96f        // modal open/close
    const val SCALE_MEDIUM = 0.97f       // dropdown/card press
    const val SCALE_SMALL = 0.98f        // tooltip/chip
    const val SCALE_TINY = 0.99f         // subtle close

    // Distances
    val DistMicro = 4.dp
    val DistSmall = 6.dp
    val DistBase = 8.dp
    val DistMedium = 12.dp
    val DistLarge = 30.dp

    // Arc UI spring presets
    fun <T> snappySpring() = spring<T>(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium)
    fun <T> smoothSpring() = spring<T>(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow)
    fun <T> morphSpring() = spring<T>(dampingRatio = 0.80f, stiffness = 420f)

    fun duration(ms: Int, reducedMotion: Boolean): Int = if (reducedMotion) 0 else ms

    // Asymmetric Enter/Exit pairs (open slower, close faster — never bounce a close)
    fun modalEnter(reducedMotion: Boolean = false): EnterTransition =
        if (reducedMotion) fadeIn(tween(1))
        else fadeIn(tween(DURATION_FAST, easing = EaseSmoothOut)) +
            scaleIn(tween(DURATION_FAST, easing = EaseSmoothOut), initialScale = SCALE_LARGE)

    fun modalExit(reducedMotion: Boolean = false): ExitTransition =
        if (reducedMotion) fadeOut(tween(1))
        else fadeOut(tween(DURATION_QUICK, easing = EaseSmoothOut)) +
            scaleOut(tween(DURATION_QUICK, easing = EaseSmoothOut), targetScale = SCALE_LARGE)

    fun dropdownEnter(reducedMotion: Boolean = false): EnterTransition =
        if (reducedMotion) fadeIn(tween(1))
        else fadeIn(tween(DURATION_FAST, easing = EaseSmoothOut)) +
            expandVertically(tween(DURATION_FAST, easing = EaseSmoothOut))

    fun dropdownExit(reducedMotion: Boolean = false): ExitTransition =
        if (reducedMotion) fadeOut(tween(1))
        else fadeOut(tween(DURATION_QUICK, easing = EaseSmoothOut)) +
            shrinkVertically(tween(DURATION_QUICK, easing = EaseSmoothOut))

    fun sheetEnter(reducedMotion: Boolean = false): EnterTransition =
        if (reducedMotion) fadeIn(tween(1))
        else fadeIn(tween(DURATION_FAST, easing = EaseSmoothOut)) +
            slideInVertically(tween(DURATION_MEDIUM, easing = EaseSmoothOut)) { it / 2 }

    fun sheetExit(reducedMotion: Boolean = false): ExitTransition =
        if (reducedMotion) fadeOut(tween(1))
        else fadeOut(tween(DURATION_QUICK, easing = EaseSmoothOut)) +
            slideOutVertically(tween(DURATION_QUICK, easing = EaseSmoothOut)) { it / 2 }

    fun panelEnter(reducedMotion: Boolean = false): EnterTransition =
        if (reducedMotion) fadeIn(tween(1))
        else fadeIn(tween(DURATION_FAST, easing = EaseSmoothOut)) +
            expandVertically(tween(DURATION_FAST, easing = EaseSmoothOut))

    fun panelExit(reducedMotion: Boolean = false): ExitTransition =
        if (reducedMotion) fadeOut(tween(1))
        else fadeOut(tween(DURATION_QUICK, easing = EaseSmoothOut)) +
            shrinkVertically(tween(DURATION_QUICK, easing = EaseSmoothOut))

    fun pageEnter(reducedMotion: Boolean = false): EnterTransition =
        if (reducedMotion) fadeIn(tween(1))
        else fadeIn(tween(DURATION_FAST, easing = EaseSmoothOut)) +
            slideInVertically(tween(DURATION_FAST, easing = EaseSmoothOut)) { it / 36 }

    fun pageExit(reducedMotion: Boolean = false): ExitTransition =
        if (reducedMotion) fadeOut(tween(1))
        else fadeOut(tween(DURATION_QUICK, easing = EaseSmoothOut))
}

/**
 * Reads Android's system reduced-motion preference (`ANIMATOR_DURATION_SCALE == 0f`).
 */
@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }.getOrDefault(false)
    }
}

/**
 * Replayable error shake modifier (Transitions.dev `12-error-state-shake.md`).
 * Increment [trigger] to play a crisp, bounded horizontal shake.
 */
fun Modifier.m1caErrorShake(trigger: Int): Modifier = composed {
    val reducedMotion = rememberReducedMotion()
    val offsetX = remember { Animatable(0f) }

    LaunchedEffect(trigger) {
        if (trigger <= 0 || reducedMotion) return@LaunchedEffect
        val segments = listOf(-8f, 8f, -6f, 6f, -3f, 0f)
        for (target in segments) {
            offsetX.animateTo(
                targetValue = target,
                animationSpec = tween(durationMillis = 55, easing = M1caMotionTokens.EaseSmoothOut)
            )
        }
    }

    this.graphicsLayer { translationX = offsetX.value * density }
}

/**
 * Transitions.dev `15-shimmer-text.md` — sweeps a calm highlight band across muted text
 * for active AI thinking / status lines. Falls back to calm muted text under reduced motion.
 */
@Composable
fun M1caShimmerText(
    text: String,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
    baseColor: Color = M1caColors.TextSecondary,
    highlightColor: Color = M1caColors.TextPrimary,
    modifier: Modifier = Modifier,
    maxLines: Int = 1
) {
    val reducedMotion = rememberReducedMotion()
    if (reducedMotion) {
        Text(
            text = text,
            style = style.copy(color = baseColor),
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            modifier = modifier
        )
        return
    }

    val transition = rememberInfiniteTransition(label = "m1caShimmerText")
    val phase by transition.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1650, easing = M1caMotionTokens.EaseLinear),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerPhase"
    )

    val brush = Brush.linearGradient(
        colorStops = arrayOf(
            (phase - 0.28f).coerceIn(0f, 1f) to baseColor,
            phase.coerceIn(0f, 1f) to highlightColor,
            (phase + 0.28f).coerceIn(0f, 1f) to baseColor
        ),
        start = Offset(0f, 0f),
        end = Offset(520f, 0f)
    )

    Text(
        text = text,
        style = style.copy(brush = brush),
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

/**
 * Transitions.dev `10-success-check.md` — stroke-drawn checkmark using PathMeasure
 * with 80ms intent beat and smooth-out draw.
 */
@Composable
fun M1caSuccessCheck(
    size: Dp = 14.dp,
    tint: Color = M1caColors.Emerald,
    modifier: Modifier = Modifier
) {
    val reducedMotion = rememberReducedMotion()
    val progress = remember { Animatable(if (reducedMotion) 1f else 0f) }

    LaunchedEffect(Unit) {
        if (!reducedMotion) {
            delay(M1caMotionTokens.DURATION_MICRO.toLong())
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(M1caMotionTokens.DURATION_FAST, easing = M1caMotionTokens.EaseSmoothOut)
            )
        }
    }

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val fullPath = Path().apply {
            moveTo(w * 0.18f, h * 0.52f)
            lineTo(w * 0.42f, h * 0.76f)
            lineTo(w * 0.84f, h * 0.26f)
        }
        val segment = Path()
        val measure = PathMeasure()
        measure.setPath(fullPath, false)
        measure.getSegment(0f, measure.length * progress.value, segment, true)
        drawPath(
            path = segment,
            color = tint,
            style = Stroke(
                width = (w * 0.15f).coerceAtLeast(1.8f),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
    }
}

/**
 * Transitions.dev `53-copy-to-clipboard.md` + affectUI `message-actions`:
 * Swaps copy icon into a stroke-drawn check and "Copied" confirmation in place,
 * then reverts quietly after 1.6s without changing layout height.
 */
@Composable
fun M1caAnimatedCopyButton(
    label: String,
    copiedLabel: String,
    onCopy: () -> Unit,
    modifier: Modifier = Modifier
) {
    var copied by remember { mutableStateOf(false) }
    val reducedMotion = rememberReducedMotion()

    LaunchedEffect(copied) {
        if (copied) {
            delay(1600L)
            copied = false
        }
    }

    val fgColor by animateColorAsState(
        targetValue = if (copied) M1caColors.Emerald else M1caColors.TextMuted,
        animationSpec = tween(M1caMotionTokens.duration(M1caMotionTokens.DURATION_QUICK, reducedMotion)),
        label = "copyTint"
    )

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(M1caRadius.capsule))
            .springClickable {
                onCopy()
                copied = true
            }
            .padding(horizontal = 7.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AnimatedContent(
            targetState = copied,
            transitionSpec = {
                if (reducedMotion) fadeIn(tween(1)).togetherWith(fadeOut(tween(1)))
                else (fadeIn(tween(M1caMotionTokens.DURATION_QUICK)) + scaleIn(tween(M1caMotionTokens.DURATION_QUICK), 0.85f))
                    .togetherWith(fadeOut(tween(100)) + scaleOut(tween(100), 0.85f))
            },
            label = "copyIconSwap"
        ) { isCopied ->
            if (isCopied) {
                M1caSuccessCheck(size = 13.dp, tint = M1caColors.Emerald)
            } else {
                IconsaxIcon(IconsaxGlyph.COPY, 13.dp, M1caColors.TextMuted)
            }
        }
        Spacer(Modifier.width(4.dp))
        Text(
            text = if (copied) copiedLabel else label,
            style = MaterialTheme.typography.labelSmall.copy(
                color = fgColor,
                fontWeight = if (copied) FontWeight.SemiBold else FontWeight.Medium
            ),
            maxLines = 1
        )
    }
}

/**
 * Transitions.dev `31-matrix-loader.md` — compact 4x4 dot matrix loader for buttons
 * and inline loading slots without spinning icon fatigue.
 */
@Composable
fun M1caMatrixLoader(
    size: Dp = 16.dp,
    tint: Color = M1caColors.SkyBlue,
    modifier: Modifier = Modifier
) {
    val reducedMotion = rememberReducedMotion()
    val transition = rememberInfiniteTransition(label = "matrixLoader")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = M1caMotionTokens.EaseLinear),
            repeatMode = RepeatMode.Restart
        ),
        label = "matrixPhase"
    )

    Canvas(modifier = modifier.size(size)) {
        val grid = 4
        val step = this.size.width / grid
        val radius = (step * 0.28f).coerceAtLeast(1.1f)
        for (row in 0 until grid) {
            for (col in 0 until grid) {
                val alpha = if (reducedMotion) {
                    if ((row + col) % 2 == 0) 0.85f else 0.35f
                } else {
                    val diag = (row + col) * 0.65f
                    val wave = (sin(phase - diag) + 1f) * 0.5f
                    0.22f + 0.78f * wave
                }
                drawCircle(
                    color = tint.copy(alpha = alpha),
                    radius = radius,
                    center = Offset(step * col + step * 0.5f, step * row + step * 0.5f)
                )
            }
        }
    }
}

/**
 * Transitions.dev `16-tabs-sliding.md` + Arc UI `segmented-control`:
 * 2 to 5 mutually exclusive views with a single shared pill indicator that glides
 * smoothly between segments using concentric corner radii.
 */
@Composable
fun <T> M1caSegmentedControl(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 32.dp
) {
    if (options.isEmpty()) return
    val reducedMotion = rememberReducedMotion()
    val selectedIdx = options.indexOfFirst { it.first == selected }.coerceAtLeast(0)
    val outerRadius = M1caRadius.capsule
    val trackPadding = 3.dp
    val innerRadius = M1caRadius.capsule

    BoxWithConstraints(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(outerRadius))
            .background(M1caColors.Canvas)
            .border(0.6.dp, M1caColors.GlassBorder, RoundedCornerShape(outerRadius))
            .padding(trackPadding)
    ) {
        val segWidth = maxWidth / options.size
        val pillOffsetX by animateDpAsState(
            targetValue = segWidth * selectedIdx,
            animationSpec = if (reducedMotion) tween(1) else M1caMotionTokens.morphSpring(),
            label = "segPillX"
        )

        // Sliding active pill
        Box(
            modifier = Modifier
                .offset(x = pillOffsetX)
                .width(segWidth)
                .fillMaxHeight()
                .clip(RoundedCornerShape(innerRadius))
                .background(M1caColors.SkyBlue)
        )

        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            options.forEach { (item, label) ->
                val isSelected = item == selected
                val textColor by animateColorAsState(
                    targetValue = if (isSelected) M1caColors.OnWhite else M1caColors.TextSecondary,
                    animationSpec = tween(M1caMotionTokens.duration(M1caMotionTokens.DURATION_QUICK, reducedMotion)),
                    label = "segTextColor"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(innerRadius))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onSelect(item) }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = textColor,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Transitions.dev `14-skeleton-reveal.md` — subtle pulsing skeleton bar for known layouts.
 */
@Composable
fun M1caSkeletonBar(
    modifier: Modifier = Modifier,
    height: Dp = 12.dp,
    cornerRadius: Dp = 6.dp
) {
    val reducedMotion = rememberReducedMotion()
    val alpha = if (reducedMotion) {
        0.55f
    } else {
        val transition = rememberInfiniteTransition(label = "skeletonPulse")
        val v by transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 0.75f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 950, easing = M1caMotionTokens.EaseInOut),
                repeatMode = RepeatMode.Reverse
            ),
            label = "skeletonAlpha"
        )
        v
    }

    Box(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(cornerRadius))
            .background(M1caColors.CanvasDeep.copy(alpha = alpha))
    )
}
