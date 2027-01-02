package com.m1ca.browser.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.m1ca.browser.ai.GenUiAction
import com.m1ca.browser.ai.GenUiActionKind
import com.m1ca.browser.ai.GenUiMetric
import com.m1ca.browser.ai.GenUiSource
import com.m1ca.browser.ai.GenUiStepStatus
import com.m1ca.browser.ai.GenUiTone
import com.m1ca.browser.ai.GenUiToolStep
import com.m1ca.browser.ai.M1caGenUiBlock
import com.m1ca.browser.ai.M1caGenUiDoc
import com.m1ca.browser.design.IconsaxGlyph
import com.m1ca.browser.design.IconsaxIcon
import com.m1ca.browser.design.JetBrainsMonoFamily
import com.m1ca.browser.design.M1caAnimatedCopyButton
import com.m1ca.browser.design.M1caColors
import com.m1ca.browser.design.M1caMotionTokens
import com.m1ca.browser.design.M1caRadius
import com.m1ca.browser.design.M1caShimmerText
import com.m1ca.browser.design.M1caSuccessCheck
import com.m1ca.browser.design.rememberReducedMotion
import com.m1ca.browser.design.springClickable
import com.m1ca.browser.design.tr
import kotlinx.coroutines.delay
import java.util.Locale

/**
 * affectUI `thinking-state` + Libraries.dev `ThinkingOrb` + Transitions.dev `shimmer-text`:
 * - Single calm row with live elapsed clock (real time, never fabricated steps).
 * - Obeys "one eye-catching motion per area" and "quiet colors".
 */
@Composable
fun AgentThinkingPanel(
    label: String,
    orbState: M1caOrbState = M1caOrbState.BREATHING,
    modifier: Modifier = Modifier
) {
    var elapsedTenths by remember { mutableIntStateOf(0) }
    LaunchedEffect(label) {
        elapsedTenths = 0
        while (true) {
            delay(100L)
            elapsedTenths++
        }
    }
    val elapsedLabel = remember(elapsedTenths) {
        String.format(Locale.ROOT, "%.1fs", elapsedTenths / 10f)
    }
    val cardShape = RoundedCornerShape(M1caRadius.md)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(M1caColors.ElevatedSurface)
            .border(0.75.dp, M1caColors.GlassBorder, cardShape)
            .padding(horizontal = 13.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        M1caThinkingOrb(
            state = orbState,
            size = 20.dp,
            tint = M1caColors.SkyBlue
        )
        Spacer(Modifier.width(10.dp))
        M1caShimmerText(
            text = label.ifBlank { tr("Sedang berpikir…", "Thinking…") },
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = elapsedLabel,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = JetBrainsMonoFamily,
                color = M1caColors.TextMuted
            ),
            maxLines = 1
        )
    }
}

/**
 * affectUI `tool-call-card` / `agent-trail` — clean expandable step trail card.
 * Keeps summaries gray; color lives strictly on status dots/icons.
 */
@Composable
fun ToolTrailCard(
    title: String,
    steps: List<GenUiToolStep>,
    modifier: Modifier = Modifier,
    initiallyExpanded: Boolean = true
) {
    var expanded by remember { mutableStateOf(initiallyExpanded) }
    val reducedMotion = rememberReducedMotion()
    val cardShape = RoundedCornerShape(M1caRadius.md)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(M1caColors.ElevatedSurface)
            .border(0.75.dp, M1caColors.GlassBorder, cardShape)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                .padding(horizontal = 13.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconsaxIcon(IconsaxGlyph.ACTIVITY, 14.dp, M1caColors.SkyBlue)
            Spacer(Modifier.width(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${steps.size} ${if (steps.size == 1) "step" else "steps"}",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JetBrainsMonoFamily,
                    color = M1caColors.TextMuted
                )
            )
            Spacer(Modifier.width(6.dp))
            IconsaxIcon(
                glyph = if (expanded) IconsaxGlyph.ARROW_UP else IconsaxGlyph.ARROW_RIGHT,
                size = 11.dp,
                tint = M1caColors.TextMuted
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = M1caMotionTokens.dropdownEnter(reducedMotion),
            exit = M1caMotionTokens.dropdownExit(reducedMotion)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 13.dp, end = 13.dp, bottom = 11.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(0.6.dp)
                        .background(M1caColors.Divider)
                )
                steps.forEach { step ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier.padding(top = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            when (step.status) {
                                GenUiStepStatus.DONE -> M1caSuccessCheck(size = 13.dp, tint = M1caColors.Emerald)
                                GenUiStepStatus.RUNNING -> M1caThinkingOrb(state = M1caOrbState.WORKING, size = 14.dp)
                                GenUiStepStatus.ERROR -> IconsaxIcon(IconsaxGlyph.CLOSE, 13.dp, M1caColors.Danger)
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = step.label,
                                style = MaterialTheme.typography.bodyMedium.copy(color = M1caColors.TextPrimary)
                            )
                            if (step.detail.isNotBlank()) {
                                Text(
                                    text = step.detail,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        color = M1caColors.TextMuted
                                    ),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * affectUI `message-actions` + Transitions.dev `53-copy-to-clipboard`:
 * Quiet horizontal action bar under every assistant response with animated Copy -> Check,
 * Retry, Checkpoint Rewind, lightweight helpfulness toggle, and optional primary link action.
 */
@Composable
fun MessageActionsBar(
    onCopy: () -> Unit,
    onRetry: (() -> Unit)?,
    onRewind: (() -> Unit)?,
    actionLabel: String? = null,
    onOpenUrl: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var feedback by remember { mutableIntStateOf(0) } // 0 = none, 1 = helpful, -1 = not helpful
    val reducedMotion = rememberReducedMotion()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        M1caAnimatedCopyButton(
            label = tr("Salin", "Copy"),
            copiedLabel = tr("Tersalin", "Copied"),
            onCopy = onCopy
        )

        if (onRetry != null) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(M1caRadius.capsule))
                    .springClickable(onClick = onRetry)
                    .padding(horizontal = 7.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconsaxIcon(IconsaxGlyph.REFRESH, 12.dp, M1caColors.TextMuted)
                Spacer(Modifier.width(4.dp))
                Text(tr("Ulangi", "Retry"), style = MaterialTheme.typography.labelSmall)
            }
        }

        if (onRewind != null) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(M1caRadius.capsule))
                    .springClickable(onClick = onRewind)
                    .padding(horizontal = 7.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconsaxIcon(IconsaxGlyph.ARROW_LEFT, 12.dp, M1caColors.SkyBlue)
                Spacer(Modifier.width(4.dp))
                Text("Rewind", style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.SkyBlue))
            }
        }

        // Subtle helpfulness rating pill (affectUI rating pattern: tap sets, second tap clears)
        val goodColor by animateColorAsState(
            targetValue = if (feedback == 1) M1caColors.Emerald else M1caColors.TextMuted,
            animationSpec = tween(M1caMotionTokens.duration(M1caMotionTokens.DURATION_QUICK, reducedMotion)),
            label = "fbGood"
        )
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(M1caRadius.capsule))
                .springClickable { feedback = if (feedback == 1) 0 else 1 }
                .padding(horizontal = 6.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            IconsaxIcon(IconsaxGlyph.TICK_CIRCLE, 13.dp, goodColor)
        }

        if (!actionLabel.isNullOrBlank() && onOpenUrl != null) {
            GlassCapsule(
                selected = true,
                onClick = onOpenUrl,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp)
            ) {
                Text(actionLabel, style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.OnWhite))
            }
        }
    }
}

/**
 * OpenUI-style Generative UI native Jetpack Compose Renderer for m1ca.
 * Renders typed M1caGenUiBlock lists using m1ca semantic tokens, concentric radii,
 * BoardUI metric card clarity, and Arc UI restraint.
 */
@Composable
fun M1caGenUiRenderer(
    doc: M1caGenUiDoc,
    onOpenUrl: (String) -> Unit,
    onPromptAssistant: (String) -> Unit,
    onCopyText: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        doc.blocks.forEach { block ->
            when (block) {
                is M1caGenUiBlock.ProseBlock -> {
                    Text(
                        text = block.text,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            color = M1caColors.TextPrimary,
                            lineHeight = 23.sp
                        )
                    )
                }

                is M1caGenUiBlock.MetricRowBlock -> {
                    M1caAiGenerationReveal {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            block.metrics.take(3).forEach { metric ->
                                GenUiMetricCard(metric = metric, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                is M1caGenUiBlock.CalloutBlock -> {
                    GenUiCalloutCard(title = block.title, body = block.body, tone = block.tone)
                }

                is M1caGenUiBlock.ToolTrailBlock -> {
                    ToolTrailCard(title = block.title, steps = block.steps)
                }

                is M1caGenUiBlock.ChecklistBlock -> {
                    GenUiChecklistCard(title = block.title, items = block.items)
                }

                is M1caGenUiBlock.SourceListBlock -> {
                    GenUiSourceListCard(
                        title = block.title,
                        sources = block.sources,
                        onOpenUrl = onOpenUrl
                    )
                }

                is M1caGenUiBlock.TableBlock -> {
                    GenUiTableCard(title = block.title, headers = block.headers, rows = block.rows)
                }

                is M1caGenUiBlock.ActionRowBlock -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        block.actions.forEach { action ->
                            GenUiActionChip(
                                action = action,
                                onOpenUrl = onOpenUrl,
                                onPromptAssistant = onPromptAssistant,
                                onCopyText = onCopyText
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GenUiMetricCard(metric: GenUiMetric, modifier: Modifier = Modifier) {
    val accent = toneColor(metric.tone)
    val shape = RoundedCornerShape(M1caRadius.md)
    Column(
        modifier = modifier
            .clip(shape)
            .background(M1caColors.ElevatedSurface)
            .border(0.75.dp, M1caColors.GlassBorder, shape)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(
            text = metric.label,
            style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.TextSecondary),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = metric.value,
            style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = JetBrainsMonoFamily,
                color = accent,
                fontWeight = FontWeight.SemiBold
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (metric.note.isNotBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = metric.note,
                style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.TextMuted),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun GenUiCalloutCard(title: String, body: String, tone: GenUiTone) {
    val accent = toneColor(tone)
    val shape = RoundedCornerShape(M1caRadius.md)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(M1caColors.ElevatedSurface)
            .border(0.75.dp, accent.copy(alpha = 0.35f), shape)
            .padding(horizontal = 13.dp, vertical = 11.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(color = M1caColors.TextPrimary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (body.isNotBlank()) {
            Spacer(Modifier.height(5.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = M1caColors.TextPrimary,
                    lineHeight = 20.sp
                )
            )
        }
    }
}

@Composable
private fun GenUiChecklistCard(title: String, items: List<String>) {
    val checked = remember(items) { mutableStateMapOf<Int, Boolean>() }
    val shape = RoundedCornerShape(M1caRadius.md)
    val innerRadius = M1caRadius.concentric(M1caRadius.md, 6.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(M1caColors.ElevatedSurface)
            .border(0.75.dp, M1caColors.GlassBorder, shape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge.copy(color = M1caColors.TextPrimary)
        )
        items.forEachIndexed { idx, item ->
            val isDone = checked[idx] == true
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(innerRadius))
                    .clickable { checked[idx] = !isDone }
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(16.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(if (isDone) M1caColors.Emerald else M1caColors.Canvas)
                        .border(
                            0.75.dp,
                            if (isDone) M1caColors.Emerald else M1caColors.GlassBorderStrong,
                            RoundedCornerShape(5.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isDone) {
                        M1caSuccessCheck(size = 11.dp, tint = Color.White)
                    }
                }
                Spacer(Modifier.width(9.dp))
                Text(
                    text = item,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = if (isDone) M1caColors.TextMuted else M1caColors.TextPrimary,
                        textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None
                    ),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun GenUiSourceListCard(
    title: String,
    sources: List<GenUiSource>,
    onOpenUrl: (String) -> Unit
) {
    val shape = RoundedCornerShape(M1caRadius.md)
    val innerRadius = M1caRadius.concentric(M1caRadius.md, 6.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(M1caColors.ElevatedSurface)
            .border(0.75.dp, M1caColors.GlassBorder, shape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Text(text = title, style = MaterialTheme.typography.labelLarge)
        sources.forEach { src ->
            val hasUrl = src.url.startsWith("http://", true) || src.url.startsWith("https://", true)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(innerRadius))
                    .background(M1caColors.Canvas)
                    .then(if (hasUrl) Modifier.springClickable { onOpenUrl(src.url) } else Modifier)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconsaxIcon(IconsaxGlyph.GLOBAL, 14.dp, M1caColors.SkyBlue)
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = src.title,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (src.note.isNotBlank()) {
                        Text(
                            text = src.note,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (hasUrl) {
                    Spacer(Modifier.width(6.dp))
                    IconsaxIcon(IconsaxGlyph.ARROW_RIGHT, 12.dp, M1caColors.SkyBlue)
                }
            }
        }
    }
}

@Composable
private fun GenUiTableCard(title: String, headers: List<String>, rows: List<List<String>>) {
    val shape = RoundedCornerShape(M1caRadius.md)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(M1caColors.ElevatedSurface)
            .border(0.75.dp, M1caColors.GlassBorder, shape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (title.isNotBlank()) {
            Text(text = title, style = MaterialTheme.typography.labelLarge)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            headers.forEach { h ->
                Text(
                    text = h,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = M1caColors.TextSecondary,
                        fontWeight = FontWeight.SemiBold
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Box(modifier = Modifier.fillMaxWidth().height(0.6.dp).background(M1caColors.Divider))
        rows.forEach { row ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                headers.indices.forEach { idx ->
                    Text(
                        text = row.getOrNull(idx).orEmpty(),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = if (idx > 0) JetBrainsMonoFamily else MaterialTheme.typography.bodyMedium.fontFamily,
                            color = M1caColors.TextPrimary
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun GenUiActionChip(
    action: GenUiAction,
    onOpenUrl: (String) -> Unit,
    onPromptAssistant: (String) -> Unit,
    onCopyText: (String) -> Unit
) {
    GlassCapsule(
        selected = action.kind == GenUiActionKind.OPEN_URL,
        onClick = {
            when (action.kind) {
                GenUiActionKind.OPEN_URL -> onOpenUrl(action.payload)
                GenUiActionKind.PROMPT_ASSISTANT -> onPromptAssistant(action.payload)
                GenUiActionKind.COPY_TEXT -> onCopyText(action.payload)
            }
        },
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text = action.label,
            style = MaterialTheme.typography.labelSmall.copy(
                color = if (action.kind == GenUiActionKind.OPEN_URL) M1caColors.OnWhite else M1caColors.TextPrimary,
                fontWeight = FontWeight.Medium
            ),
            maxLines = 1
        )
    }
}

private fun toneColor(tone: GenUiTone): Color = when (tone) {
    GenUiTone.POSITIVE -> M1caColors.Emerald
    GenUiTone.WARNING -> M1caColors.Amber
    GenUiTone.DANGER -> M1caColors.Danger
    GenUiTone.INFO -> M1caColors.SkyBlue
    GenUiTone.NEUTRAL -> M1caColors.TextPrimary
}
