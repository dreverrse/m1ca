package com.m1ca.browser.ui.components

import android.graphics.Matrix
import android.graphics.SweepGradient
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.m1ca.browser.design.M1caColors
import com.m1ca.browser.design.M1caMotionTokens
import com.m1ca.browser.design.rememberReducedMotion
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Libraries.dev `thinking-orbs` states — each state maps to its own distinct 3D dotted motion:
 * - WORKING: particles on tilted orbits (generic agent work / tool call)
 * - SEARCHING: scanning meridian sweeps a dotted globe (web / research / X-Ray)
 * - SOLVING: bands scramble in quarter turns then click back (code / Rust analysis)
 * - LISTENING: waveform rolls through latitude rings (voice / TTS)
 * - CONNECTING: constellation wires itself with traveling packets
 * - WEAVING: three strands plait around the sphere (planning steps)
 * - COMPOSING: undulating multi-band sash (drafting text / themes)
 * - BREATHING: calm face-on ring morphing (idle "Thinking...")
 * - SHAPING: dotted outline morphing geometry (UI/theme styling)
 */
enum class M1caOrbState(val accessibilityLabel: String) {
    WORKING("Working"),
    SEARCHING("Searching"),
    SOLVING("Solving"),
    LISTENING("Listening"),
    CONNECTING("Connecting"),
    WEAVING("Planning"),
    COMPOSING("Composing"),
    BREATHING("Thinking"),
    SHAPING("Styling")
}

/**
 * Native Jetpack Compose Canvas port of Libraries.dev `ThinkingOrb`.
 * Follows Libraries.dev placement rules:
 * - Use tuned sizes `20.dp` (inline beside status text) or `56.dp`–`64.dp` (avatar/centerpiece).
 * - Never show for waits under 2 seconds.
 * - Freezes cleanly to one static frame under reduced motion or when [paused] is true.
 */
@Composable
fun M1caThinkingOrb(
    state: M1caOrbState = M1caOrbState.BREATHING,
    size: Dp = 20.dp,
    paused: Boolean = false,
    tint: Color = M1caColors.SkyBlue,
    modifier: Modifier = Modifier
) {
    val reducedMotion = rememberReducedMotion()
    val animate = !paused && !reducedMotion

    val phase = if (animate) {
        val transition = rememberInfiniteTransition(label = "m1caThinkingOrb")
        val p by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2800, easing = M1caMotionTokens.EaseLinear),
                repeatMode = RepeatMode.Restart
            ),
            label = "orbPhase"
        )
        p
    } else {
        0.65f
    }

    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = state.accessibilityLabel }
    ) {
        val cx = this.size.width * 0.5f
        val cy = this.size.height * 0.5f
        val radius = this.size.minDimension * 0.42f
        val isCompact = size <= 24.dp
        val baseDotR = (this.size.minDimension * if (isCompact) 0.055f else 0.032f).coerceAtLeast(1.15f)

        when (state) {
            M1caOrbState.WORKING -> {
                val orbits = if (isCompact) 3 else 4
                val dotsPerOrbit = if (isCompact) 8 else 14
                for (o in 0 until orbits) {
                    val tilt = (o.toFloat() / orbits) * PI.toFloat()
                    for (i in 0 until dotsPerOrbit) {
                        val a = phase + (i.toFloat() / dotsPerOrbit) * (2.0 * PI).toFloat() + o * 0.9f
                        val x0 = cos(a) * radius
                        val y0 = sin(a) * radius * 0.42f
                        val rx = x0 * cos(tilt) - y0 * sin(tilt)
                        val ry = x0 * sin(tilt) + y0 * cos(tilt)
                        val depth = (sin(a) + 1f) * 0.5f
                        drawCircle(
                            color = tint.copy(alpha = 0.25f + 0.75f * depth),
                            radius = baseDotR * (0.65f + 0.55f * depth),
                            center = Offset(cx + rx, cy + ry)
                        )
                    }
                }
            }

            M1caOrbState.SEARCHING -> {
                val rings = if (isCompact) 4 else 6
                val cols = if (isCompact) 8 else 12
                val scanAngle = phase
                for (r in 1..rings) {
                    val lat = ((r.toFloat() / (rings + 1)) - 0.5f) * PI.toFloat()
                    val ringR = cos(lat) * radius
                    val y = sin(lat) * radius
                    for (c in 0 until cols) {
                        val lon = (c.toFloat() / cols) * (2.0 * PI).toFloat() + phase * 0.35f
                        val x = cos(lon) * ringR
                        val z = sin(lon)
                        if (z < -0.25f) continue
                        val distToScan = abs(sin((lon - scanAngle) * 0.5f))
                        val boost = (1f - distToScan * 2.4f).coerceIn(0f, 1f)
                        val alpha = (0.20f + 0.35f * ((z + 1f) * 0.5f) + 0.45f * boost).coerceIn(0.15f, 1f)
                        drawCircle(
                            color = tint.copy(alpha = alpha),
                            radius = baseDotR * (0.75f + 0.65f * boost),
                            center = Offset(cx + x, cy + y)
                        )
                    }
                }
            }

            M1caOrbState.SOLVING -> {
                val rows = if (isCompact) 3 else 5
                val stepTurn = (sin(phase * 2f) * 0.5f + 0.5f) * (PI / 2.0).toFloat()
                for (r in 0 until rows) {
                    val y = ((r.toFloat() / (rows - 1).coerceAtLeast(1)) - 0.5f) * radius * 1.45f
                    val bandR = kotlin.math.sqrt((radius * radius - y * y).coerceAtLeast(1f))
                    val dir = if (r % 2 == 0) 1f else -1f
                    val dots = if (isCompact) 6 else 10
                    for (i in 0 until dots) {
                        val a = (i.toFloat() / dots) * (2.0 * PI).toFloat() + stepTurn * dir
                        val x = cos(a) * bandR
                        val depth = (sin(a) + 1f) * 0.5f
                        drawCircle(
                            color = tint.copy(alpha = 0.22f + 0.78f * depth),
                            radius = baseDotR * (0.7f + 0.45f * depth),
                            center = Offset(cx + x, cy + y)
                        )
                    }
                }
            }

            M1caOrbState.LISTENING -> {
                val bars = if (isCompact) 5 else 9
                for (i in 0 until bars) {
                    val t = (i.toFloat() / (bars - 1)) * 2f - 1f
                    val x = cx + t * radius * 0.92f
                    val envelope = cos(t * PI.toFloat() * 0.45f).coerceAtLeast(0.2f)
                    val amp = (0.35f + 0.65f * abs(sin(phase * 1.8f + i * 0.75f))) * envelope
                    val dots = if (isCompact) 3 else 5
                    for (d in 0 until dots) {
                        val dy = ((d.toFloat() / (dots - 1).coerceAtLeast(1)) - 0.5f) * 2f * radius * amp
                        drawCircle(
                            color = tint.copy(alpha = 0.35f + 0.65f * amp),
                            radius = baseDotR * (0.8f + 0.35f * amp),
                            center = Offset(x, cy + dy)
                        )
                    }
                }
            }

            M1caOrbState.CONNECTING -> {
                val count = if (isCompact) 6 else 9
                val pts = List(count) { i ->
                    val a = (i.toFloat() / count) * (2.0 * PI).toFloat() + phase * 0.3f
                    val rMul = if (i % 2 == 0) 0.88f else 0.46f
                    Offset(cx + cos(a) * radius * rMul, cy + sin(a) * radius * rMul)
                }
                for (i in pts.indices) {
                    val next = pts[(i + 1) % pts.size]
                    val pulse = (sin(phase * 2f - i * 0.8f) + 1f) * 0.5f
                    drawLine(
                        color = tint.copy(alpha = 0.14f + 0.32f * pulse),
                        start = pts[i],
                        end = next,
                        strokeWidth = baseDotR * 0.55f
                    )
                    drawCircle(
                        color = tint.copy(alpha = 0.45f + 0.55f * pulse),
                        radius = baseDotR * (0.85f + 0.45f * pulse),
                        center = pts[i]
                    )
                }
            }

            M1caOrbState.WEAVING, M1caOrbState.COMPOSING -> {
                val strands = 3
                val count = if (isCompact) 10 else 16
                for (s in 0 until strands) {
                    val sPhase = s * (2.0 * PI / strands).toFloat()
                    for (i in 0 until count) {
                        val t = (i.toFloat() / count) * (2.0 * PI).toFloat()
                        val a = t + phase + sPhase
                        val wobble = sin(t * 2f + phase * 1.5f + sPhase) * radius * 0.24f
                        val r = radius * 0.78f + wobble
                        val x = cx + cos(a) * r
                        val y = cy + sin(a) * r * (if (state == M1caOrbState.COMPOSING) 0.65f else 0.92f)
                        val depth = (cos(t + phase) + 1f) * 0.5f
                        drawCircle(
                            color = tint.copy(alpha = 0.24f + 0.76f * depth),
                            radius = baseDotR * (0.7f + 0.5f * depth),
                            center = Offset(x, y)
                        )
                    }
                }
            }

            M1caOrbState.SHAPING, M1caOrbState.BREATHING -> {
                val count = if (isCompact) 12 else 20
                val breathe = 0.84f + 0.16f * sin(phase)
                for (i in 0 until count) {
                    val a = (i.toFloat() / count) * (2.0 * PI).toFloat() + phase * 0.25f
                    val morph = if (state == M1caOrbState.SHAPING) {
                        val poly = 1f + 0.14f * cos(3f * a + phase)
                        radius * breathe * poly
                    } else {
                        radius * breathe
                    }
                    val alpha = 0.35f + 0.65f * ((sin(a - phase) + 1f) * 0.5f)
                    drawCircle(
                        color = tint.copy(alpha = alpha),
                        radius = baseDotR * (0.85f + 0.35f * alpha),
                        center = Offset(cx + cos(a) * morph, cy + sin(a) * morph)
                    )
                }
            }
        }
    }
}

enum class M1caBorderBeamVariant {
    /** Full-border traveling beam (`md` — active AI composer / working card > 3s). */
    ROTATE,
    /** Bottom-edge traveling glow (`line` — search bar / input actively loading). */
    LINE,
    /** Soft inner breathing pulse (`pulse-inner` — pending approval / CTA). */
    PULSE_INNER,
    /** Soft outer breathing halo (`pulse-outside` — highlighted idle input/card). */
    PULSE_OUTSIDE
}

/**
 * Native Jetpack Compose port of Libraries.dev `BorderBeam`:
 * - Zero draw layers when inactive (`active == false` and faded out) or under reduced motion.
 * - Smooth 600ms fade-in, 500ms fade-out matching `01-border-beam.md`.
 * - Adapts opacity & palette automatically to Light/Dark theme.
 */
@Composable
fun M1caBorderBeam(
    active: Boolean,
    modifier: Modifier = Modifier,
    variant: M1caBorderBeamVariant = M1caBorderBeamVariant.ROTATE,
    cornerRadius: Dp = 24.dp,
    strength: Float = 0.85f,
    accentColor: Color = M1caColors.SkyBlue,
    secondaryColor: Color = M1caColors.SkyBlueLight,
    content: @Composable BoxScope.() -> Unit
) {
    val reducedMotion = rememberReducedMotion()
    val effectiveActive = active && !reducedMotion

    val beamAlpha by animateFloatAsState(
        targetValue = if (effectiveActive) strength.coerceIn(0f, 1f) else 0f,
        animationSpec = tween(
            durationMillis = if (effectiveActive) 600 else 500,
            easing = M1caMotionTokens.EaseSmoothOut
        ),
        label = "borderBeamAlpha"
    )

    val phase = if (beamAlpha > 0.01f) {
        val transition = rememberInfiniteTransition(label = "m1caBorderBeam")
        val p by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = when (variant) {
                        M1caBorderBeamVariant.ROTATE -> 2400
                        M1caBorderBeamVariant.LINE -> 1800
                        M1caBorderBeamVariant.PULSE_INNER, M1caBorderBeamVariant.PULSE_OUTSIDE -> 2200
                    },
                    easing = M1caMotionTokens.EaseLinear
                ),
                repeatMode = RepeatMode.Restart
            ),
            label = "beamPhase"
        )
        p
    } else {
        0f
    }

    val isDark = M1caColors.isDark
    val themeGain = if (isDark) 1f else 0.78f
    val shape = RoundedCornerShape(cornerRadius)

    Box(
        modifier = modifier
            .then(if (variant != M1caBorderBeamVariant.PULSE_OUTSIDE) Modifier.clip(shape) else Modifier)
            .drawWithContent {
                drawContent()
                if (beamAlpha <= 0.01f) return@drawWithContent

                val crPx = cornerRadius.toPx().coerceAtMost(size.minDimension * 0.5f)
                val alpha = (beamAlpha * themeGain).coerceIn(0f, 1f)

                when (variant) {
                    M1caBorderBeamVariant.ROTATE -> {
                        val angle = phase * 360f
                        val colors = intArrayOf(
                            Color.Transparent.toArgb(),
                            Color.Transparent.toArgb(),
                            accentColor.copy(alpha = 0.55f * alpha).toArgb(),
                            secondaryColor.copy(alpha = 0.95f * alpha).toArgb(),
                            Color.White.copy(alpha = if (isDark) 0.85f * alpha else 0.5f * alpha).toArgb(),
                            Color.Transparent.toArgb()
                        )
                        val stops = floatArrayOf(0.00f, 0.62f, 0.78f, 0.90f, 0.96f, 1.00f)
                        val shader = SweepGradient(center.x, center.y, colors, stops).apply {
                            setLocalMatrix(Matrix().apply { setRotate(angle, center.x, center.y) })
                        }
                        val strokePx = 1.8.dp.toPx()
                        val inset = strokePx * 0.5f
                        drawRoundRect(
                            brush = ShaderBrush(shader),
                            topLeft = Offset(inset, inset),
                            size = Size(size.width - strokePx, size.height - strokePx),
                            cornerRadius = CornerRadius(crPx, crPx),
                            style = Stroke(width = strokePx)
                        )
                    }

                    M1caBorderBeamVariant.LINE -> {
                        val span = size.width * 0.42f
                        val headX = -span + (size.width + span * 2f) * phase
                        val lineBrush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                accentColor.copy(alpha = 0.75f * alpha),
                                secondaryColor.copy(alpha = 0.95f * alpha),
                                Color.Transparent
                            ),
                            start = Offset(headX - span * 0.5f, size.height),
                            end = Offset(headX + span * 0.5f, size.height)
                        )
                        drawLine(
                            brush = lineBrush,
                            start = Offset(crPx * 0.5f, size.height - 1.dp.toPx()),
                            end = Offset(size.width - crPx * 0.5f, size.height - 1.dp.toPx()),
                            strokeWidth = 2.dp.toPx()
                        )
                    }

                    M1caBorderBeamVariant.PULSE_INNER, M1caBorderBeamVariant.PULSE_OUTSIDE -> {
                        val breathe = 0.35f + 0.65f * ((sin(phase * 2.0 * PI).toFloat() + 1f) * 0.5f)
                        val strokeW = if (variant == M1caBorderBeamVariant.PULSE_OUTSIDE) 2.2.dp.toPx() else 1.5.dp.toPx()
                        drawRoundRect(
                            color = accentColor.copy(alpha = 0.65f * breathe * alpha),
                            topLeft = Offset(strokeW * 0.5f, strokeW * 0.5f),
                            size = Size(size.width - strokeW, size.height - strokeW),
                            cornerRadius = CornerRadius(crPx, crPx),
                            style = Stroke(width = strokeW)
                        )
                    }
                }
            },
        content = content
    )
}

/**
 * Native Compose port of Libraries.dev `VoiceGlow` — subtle horizontal audio-reactive
 * glow strip for voice / TTS playback states.
 */
@Composable
fun M1caVoiceGlow(
    active: Boolean,
    modifier: Modifier = Modifier,
    tint: Color = M1caColors.SkyBlue
) {
    val reducedMotion = rememberReducedMotion()
    val alpha by animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = tween(M1caMotionTokens.duration(M1caMotionTokens.DURATION_FAST, reducedMotion)),
        label = "voiceGlowAlpha"
    )
    if (alpha <= 0.01f) return

    val phase = if (!reducedMotion) {
        val transition = rememberInfiniteTransition(label = "voiceGlow")
        val p by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1400, easing = M1caMotionTokens.EaseLinear),
                repeatMode = RepeatMode.Restart
            ),
            label = "voicePhase"
        )
        p
    } else 0f

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(4.dp)
    ) {
        val bars = 18
        val step = size.width / bars
        for (i in 0 until bars) {
            val t = i.toFloat() / bars
            val wave = if (reducedMotion) 0.65f else (0.35f + 0.65f * abs(sin(phase + t * 5.2f)))
            drawRoundRect(
                color = tint.copy(alpha = 0.28f + 0.62f * wave * alpha),
                topLeft = Offset(i * step + step * 0.15f, (size.height * (1f - wave)) * 0.5f),
                size = Size(step * 0.7f, (size.height * wave).coerceAtLeast(1.5f)),
                cornerRadius = CornerRadius(99f, 99f)
            )
        }
    }
}

/**
 * Transitions UI Generation (`transitions-ui-generation`) — subtle dotted scan-line
 * entrance for freshly generated AI cards. Plays once on first appearance and skips
 * completely under reduced motion.
 */
@Composable
fun M1caAiGenerationReveal(
    modifier: Modifier = Modifier,
    accentColor: Color = M1caColors.SkyBlue,
    content: @Composable BoxScope.() -> Unit
) {
    val reducedMotion = rememberReducedMotion()
    val scanProgress = remember { Animatable(if (reducedMotion) 1f else 0f) }

    LaunchedEffect(Unit) {
        if (!reducedMotion) {
            scanProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = M1caMotionTokens.DURATION_SLOW,
                    easing = M1caMotionTokens.EaseSmoothOut
                )
            )
        }
    }

    Box(
        modifier = modifier.drawWithContent {
            drawContent()
            val p = scanProgress.value
            if (p in 0.01f..0.98f) {
                val y = size.height * p
                val fade = (1f - p).coerceIn(0f, 1f)
                drawLine(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            accentColor.copy(alpha = 0.55f * fade),
                            Color.Transparent
                        )
                    ),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.6.dp.toPx()
                )
            }
        },
        content = content
    )
}
