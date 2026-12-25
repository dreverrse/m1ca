package com.m1ca.browser.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.m1ca.browser.design.IconsaxGlyph
import com.m1ca.browser.design.IconsaxIcon
import com.m1ca.browser.design.M1caColors
import com.m1ca.browser.design.M1caRadius
import com.m1ca.browser.design.M1caSpacing
import com.m1ca.browser.design.SmokedGlassBox

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    cornerRadius: Dp = M1caRadius.md,
    contentPadding: PaddingValues = PaddingValues(M1caSpacing.lg),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val border by animateColorAsState(
        targetValue = if (highlighted) M1caColors.GlassBorderStrong else M1caColors.GlassBorder,
        animationSpec = tween(180),
        label = "cardBorder"
    )
    val shape = RoundedCornerShape(cornerRadius)
    SmokedGlassBox(
        modifier = modifier.then(if (onClick != null) Modifier.clip(shape).clickable(onClick = onClick) else Modifier),
        shape = shape,
        surfaceColor = if (highlighted) M1caColors.SmokeGlassStrong else M1caColors.SmokeGlass,
        borderColor = border
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun GlassCapsule(
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 13.dp, vertical = 7.dp),
    content: @Composable () -> Unit
) {
    val bg by animateColorAsState(
        targetValue = if (selected) M1caColors.PureWhite else M1caColors.SmokeGlassSubtle,
        animationSpec = tween(170),
        label = "capBg"
    )
    val border by animateColorAsState(
        targetValue = if (selected) M1caColors.PureWhite else M1caColors.GlassBorder,
        animationSpec = tween(170),
        label = "capBorder"
    )
    val shape = RoundedCornerShape(M1caRadius.capsule)
    SmokedGlassBox(
        modifier = modifier.then(if (onClick != null) Modifier.clip(shape).clickable(onClick = onClick) else Modifier),
        shape = shape,
        surfaceColor = bg,
        borderColor = border,
        shadowElevation = if (selected) 8.dp else 4.dp
    ) {
        Box(modifier = Modifier.padding(contentPadding), contentAlignment = Alignment.Center) {
            content()
        }
    }
}

enum class GlassButtonVariant { PrimaryWhite, SecondaryGlass, Danger }

/**
 * Primary button matches the signature pure-white high-contrast pill from the reference screenshots.
 */
@Composable
fun GlassButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    glyph: Char? = null,
    variant: GlassButtonVariant = GlassButtonVariant.PrimaryWhite,
    enabled: Boolean = true
) {
    val shape = RoundedCornerShape(M1caRadius.capsule)
    val bg = when {
        !enabled -> M1caColors.SmokeGlassSubtle
        variant == GlassButtonVariant.PrimaryWhite -> M1caColors.PureWhite
        variant == GlassButtonVariant.Danger -> M1caColors.DangerFill
        else -> M1caColors.SmokeGlass
    }
    val border = when {
        !enabled -> M1caColors.GlassBorderSubtle
        variant == GlassButtonVariant.PrimaryWhite -> M1caColors.PureWhite
        variant == GlassButtonVariant.Danger -> M1caColors.Danger.copy(alpha = 0.45f)
        else -> M1caColors.GlassBorderStrong
    }
    val fg = when {
        !enabled -> M1caColors.TextMuted
        variant == GlassButtonVariant.PrimaryWhite -> M1caColors.OnWhite
        variant == GlassButtonVariant.Danger -> M1caColors.Danger
        else -> M1caColors.TextPrimary
    }

    SmokedGlassBox(
        modifier = modifier
            .clip(shape)
            .clickable(enabled = enabled, onClick = onClick),
        shape = shape,
        surfaceColor = bg,
        borderColor = border,
        shadowElevation = if (variant == GlassButtonVariant.PrimaryWhite) 12.dp else 6.dp
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 20.dp, vertical = 14.dp)
                .align(Alignment.Center),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (glyph != null) {
                IconsaxIcon(glyph = glyph, size = 17.dp, tint = fg)
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(
                    color = fg,
                    fontWeight = FontWeight.SemiBold
                )
            )
        }
    }
}

@Composable
fun GlassToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    subtitle: String? = null
) {
    val trackBg by animateColorAsState(
        targetValue = if (checked) M1caColors.PureWhite else M1caColors.SmokeGlassSubtle,
        animationSpec = tween(170),
        label = "toggleTrack"
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) M1caColors.OnWhite else M1caColors.TextSecondary,
        animationSpec = tween(170),
        label = "toggleThumb"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 20.dp else 2.dp,
        animationSpec = tween(170),
        label = "toggleOffset"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(M1caRadius.sm))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (title != null) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium)
                if (!subtitle.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(text = subtitle, style = MaterialTheme.typography.bodyMedium)
                }
            }
            Spacer(Modifier.width(12.dp))
        }

        Box(
            modifier = Modifier
                .width(44.dp)
                .height(26.dp)
                .clip(RoundedCornerShape(M1caRadius.capsule))
                .background(trackBg)
                .border(1.dp, if (checked) M1caColors.PureWhite else M1caColors.GlassBorder, RoundedCornerShape(M1caRadius.capsule))
                .padding(2.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(thumbColor)
            )
        }
    }
}

/**
 * Signature floating smoked-glass composer modeled directly after the reference prompt card:
 * Top text area + bottom bar with '+' frosted circle, mode/engine pill ('Google >' / 'Auto >'),
 * and crisp pure-white circular '↑' send button.
 */
@Composable
fun M1caFloatingComposer(
    value: String,
    onValueChange: (String) -> Unit,
    onSubmit: () -> Unit,
    modeLabel: String,
    onModeClick: () -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Search Google, enter URL, or ask m1ca AI…",
    onAttachClick: (() -> Unit)? = null,
    readOnly: Boolean = false,
    onClick: (() -> Unit)? = null,
    isBusy: Boolean = false
) {
    val shape = RoundedCornerShape(M1caRadius.lg)
    val canSubmit = value.isNotBlank() && !isBusy

    SmokedGlassBox(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clip(shape).clickable(onClick = onClick) else Modifier),
        shape = shape,
        surfaceColor = M1caColors.SmokeGlass,
        borderColor = M1caColors.GlassBorderStrong,
        shadowElevation = 18.dp,
        blurRadius = 22.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                if (readOnly) {
                    Text(
                        text = value.ifEmpty { placeholder },
                        style = MaterialTheme.typography.bodyLarge.copy(
                            color = if (value.isEmpty()) M1caColors.TextSecondary else M1caColors.TextPrimary
                        ),
                        maxLines = 2
                    )
                } else {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyLarge.copy(color = M1caColors.TextMuted),
                            maxLines = 2
                        )
                    }
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        maxLines = 3,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = M1caColors.TextPrimary),
                        cursorBrush = SolidColor(M1caColors.PureWhite),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { if (canSubmit) onSubmit() }),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (onAttachClick != null) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(M1caColors.WhiteGlassFill)
                                .border(1.dp, M1caColors.GlassBorder, CircleShape)
                                .clickable(onClick = onAttachClick),
                            contentAlignment = Alignment.Center
                        ) {
                            IconsaxIcon(IconsaxGlyph.ADD, size = 15.dp, tint = M1caColors.TextPrimary)
                        }
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(M1caRadius.capsule))
                            .background(M1caColors.CanvasDeep.copy(alpha = 0.65f))
                            .border(1.dp, M1caColors.GlassBorder, RoundedCornerShape(M1caRadius.capsule))
                            .clickable(onClick = onModeClick)
                            .padding(horizontal = 11.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = modeLabel,
                            style = MaterialTheme.typography.labelMedium.copy(color = M1caColors.TextPrimary)
                        )
                        Spacer(Modifier.width(4.dp))
                        IconsaxIcon(IconsaxGlyph.ARROW_RIGHT, size = 11.dp, tint = M1caColors.TextSecondary)
                    }
                }

                // Signature pure white circle with upward arrow from reference screenshot
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(if (canSubmit || readOnly) M1caColors.PureWhite else M1caColors.WhiteGlassFill)
                        .clickable(enabled = canSubmit || onClick != null) {
                            if (readOnly && onClick != null) onClick() else onSubmit()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    IconsaxIcon(
                        glyph = IconsaxGlyph.ARROW_UP,
                        size = 16.dp,
                        tint = if (canSubmit || readOnly) M1caColors.OnWhite else M1caColors.TextMuted
                    )
                }
            }
        }
    }
}

@Composable
fun GlassSearchBar(
    value: String,
    onValueChange: (String) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Search Google or type URL…"
) {
    val shape = RoundedCornerShape(M1caRadius.capsule)
    SmokedGlassBox(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        surfaceColor = M1caColors.SmokeGlassStrong,
        borderColor = if (value.isNotEmpty()) M1caColors.GlassBorderStrong else M1caColors.GlassBorder
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconsaxIcon(IconsaxGlyph.SEARCH, size = 17.dp, tint = M1caColors.TextSecondary)
            Spacer(Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (value.isEmpty()) {
                    Text(placeholder, style = MaterialTheme.typography.bodyMedium.copy(color = M1caColors.TextMuted), maxLines = 1)
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = M1caColors.TextPrimary),
                    cursorBrush = SolidColor(M1caColors.PureWhite),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { onSubmit() }),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (value.isNotEmpty()) {
                IconsaxIcon(
                    IconsaxGlyph.CLOSE,
                    size = 16.dp,
                    tint = M1caColors.TextSecondary,
                    modifier = Modifier.clickable { onValueChange("") }
                )
            }
        }
    }
}

@Composable
fun AIMessageBubble(
    text: String,
    isUser: Boolean,
    modifier: Modifier = Modifier,
    metaLabel: String? = null,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        val shape = RoundedCornerShape(
            topStart = M1caRadius.md,
            topEnd = M1caRadius.md,
            bottomStart = if (isUser) M1caRadius.md else 6.dp,
            bottomEnd = if (isUser) 6.dp else M1caRadius.md
        )
        SmokedGlassBox(
            modifier = Modifier.widthIn(max = 315.dp),
            shape = shape,
            surfaceColor = if (isUser) M1caColors.PureWhite else M1caColors.SmokeGlass,
            borderColor = if (isUser) M1caColors.PureWhite else M1caColors.GlassBorder
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)) {
                if (!metaLabel.isNullOrBlank()) {
                    Text(
                        text = metaLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = if (isUser) M1caColors.OnWhite.copy(alpha = 0.65f) else M1caColors.SkyBlueSoft
                        )
                    )
                    Spacer(Modifier.height(4.dp))
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = if (isUser) M1caColors.OnWhite else M1caColors.TextPrimary
                    )
                )
                if (!actionLabel.isNullOrBlank() && onActionClick != null) {
                    Spacer(Modifier.height(10.dp))
                    GlassCapsule(selected = true, onClick = onActionClick) {
                        Text(
                            text = actionLabel,
                            style = MaterialTheme.typography.labelMedium.copy(color = M1caColors.OnWhite)
                        )
                    }
                }
            }
        }
    }
}

enum class M1caNavTab(val label: String, val glyph: Char) {
    HOME("Home", IconsaxGlyph.HOME),
    EXPLORE("Explore", IconsaxGlyph.EXPLORE),
    AGENT("Agent", IconsaxGlyph.MAGIC_STAR),
    LIBRARY("Library", IconsaxGlyph.BOOK),
    SETTINGS("Settings", IconsaxGlyph.SETTINGS)
}

/**
 * Clean floating smoked-glass capsule navigation using Iconsax icons.
 */
@Composable
fun FloatingNavigation(
    activeTab: M1caNavTab,
    onSelect: (M1caNavTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val capsuleShape = RoundedCornerShape(M1caRadius.capsule)
    SmokedGlassBox(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        shape = capsuleShape,
        surfaceColor = M1caColors.CapsuleGlass,
        borderColor = M1caColors.GlassBorderStrong,
        shadowElevation = 20.dp,
        blurRadius = 22.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            M1caNavTab.entries.forEach { tab ->
                val selected = tab == activeTab
                val bg by animateColorAsState(
                    targetValue = if (selected) M1caColors.PureWhite else Color.Transparent,
                    animationSpec = tween(180),
                    label = "navBg"
                )
                val fg by animateColorAsState(
                    targetValue = if (selected) M1caColors.OnWhite else M1caColors.TextSecondary,
                    animationSpec = tween(180),
                    label = "navFg"
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(capsuleShape)
                        .background(bg)
                        .clickable { onSelect(tab) }
                        .padding(vertical = 7.dp, horizontal = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    IconsaxIcon(glyph = tab.glyph, size = 18.dp, tint = fg)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = fg,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun BrowserToolbar(
    displayUrl: String,
    isHttps: Boolean,
    blockedCount: Int,
    tabCount: Int,
    canGoBack: Boolean,
    zapModeActive: Boolean,
    onBack: () -> Unit,
    onAddressClick: () -> Unit,
    onShieldClick: () -> Unit,
    onZapToggle: () -> Unit,
    onTabsClick: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    SmokedGlassBox(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp),
        shape = RoundedCornerShape(M1caRadius.capsule),
        surfaceColor = M1caColors.SmokeGlassStrong,
        borderColor = M1caColors.GlassBorderStrong,
        shadowElevation = 12.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ToolbarGlyphBtn(
                glyph = IconsaxGlyph.ARROW_LEFT,
                tint = if (canGoBack) M1caColors.TextPrimary else M1caColors.TextMuted,
                enabled = canGoBack,
                onClick = onBack
            )

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(M1caRadius.capsule))
                    .clickable(onClick = onShieldClick)
                    .padding(horizontal = 5.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconsaxIcon(IconsaxGlyph.SHIELD_TICK, size = 17.dp, tint = M1caColors.Emerald)
                if (blockedCount > 0) {
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = if (blockedCount > 99) "99+" else "$blockedCount",
                        style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.Emerald, fontWeight = FontWeight.Bold)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(M1caRadius.capsule))
                    .background(M1caColors.CanvasDeep.copy(alpha = 0.72f))
                    .border(1.dp, M1caColors.GlassBorderSubtle, RoundedCornerShape(M1caRadius.capsule))
                    .clickable(onClick = onAddressClick)
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconsaxIcon(
                    glyph = if (isHttps) IconsaxGlyph.LOCK else IconsaxGlyph.UNLOCK,
                    size = 13.dp,
                    tint = if (isHttps) M1caColors.Emerald else M1caColors.Amber
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = displayUrl.ifBlank { "Search Google or enter URL" },
                    style = MaterialTheme.typography.bodyMedium.copy(color = M1caColors.TextPrimary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Unique m1ca Live Element Zapper button
            Box(
                modifier = Modifier
                    .padding(start = 4.dp)
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(if (zapModeActive) M1caColors.SkyBlueFill else Color.Transparent)
                    .border(1.dp, if (zapModeActive) M1caColors.SkyBlueBorder else Color.Transparent, CircleShape)
                    .clickable(onClick = onZapToggle),
                contentAlignment = Alignment.Center
            ) {
                IconsaxIcon(
                    glyph = IconsaxGlyph.FLASH,
                    size = 16.dp,
                    tint = if (zapModeActive) M1caColors.SkyBlue else M1caColors.TextSecondary
                )
            }

            Box(
                modifier = Modifier
                    .padding(start = 2.dp)
                    .size(26.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .border(1.2.dp, M1caColors.GlassBorderStrong, RoundedCornerShape(7.dp))
                    .clickable(onClick = onTabsClick),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "$tabCount",
                    style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.TextPrimary, fontWeight = FontWeight.Bold)
                )
            }

            ToolbarGlyphBtn(
                glyph = IconsaxGlyph.MORE,
                tint = M1caColors.TextSecondary,
                onClick = onMoreClick
            )
        }
    }
}

@Composable
private fun ToolbarGlyphBtn(
    glyph: Char,
    tint: Color,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        IconsaxIcon(glyph = glyph, size = 17.dp, tint = tint)
    }
}

@Composable
fun BrowserTabCard(
    title: String,
    url: String,
    spaceName: String,
    isActive: Boolean,
    isHttps: Boolean,
    blockedCount: Int,
    onSelect: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier,
        highlighted = isActive,
        contentPadding = PaddingValues(14.dp),
        onClick = onSelect
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconsaxIcon(
                glyph = if (isHttps) IconsaxGlyph.LOCK else IconsaxGlyph.UNLOCK,
                size = 15.dp,
                tint = if (isActive) M1caColors.SkyBlue else M1caColors.Emerald
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title.ifBlank { "New Tab" },
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = if (isActive) M1caColors.PureWhite else M1caColors.TextPrimary
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = spaceName,
                        style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.SkyBlueSoft)
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = url,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (blockedCount > 0) {
                Text(
                    text = "${blockedCount}×",
                    style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.Emerald),
                    modifier = Modifier.padding(end = 8.dp)
                )
            }
            IconsaxIcon(
                glyph = IconsaxGlyph.CLOSE,
                size = 18.dp,
                tint = M1caColors.TextSecondary,
                modifier = Modifier.clickable(onClick = onClose)
            )
        }
    }
}

/**
 * Smoked-glass Privacy Analytics Card with subtle emerald pulse sparkline inspired by screen 5 of the design reference.
 */
@Composable
fun PrivacyStatusCard(
    adsBlocked: Int,
    paramsStripped: Int,
    httpsOnly: Boolean,
    rustLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier,
        highlighted = true,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconsaxIcon(IconsaxGlyph.SHIELD_TICK, size = 20.dp, tint = M1caColors.Emerald)
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("m1ca Shield", style = MaterialTheme.typography.titleMedium)
                    Text(rustLabel, style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.SkyBlueSoft))
                }
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(M1caRadius.capsule))
                    .background(M1caColors.EmeraldFill)
                    .padding(horizontal = 9.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (httpsOnly) "HTTPS-Only" else "Protected",
                    style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.Emerald)
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Column {
                Text(
                    text = "$adsBlocked",
                    style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.SemiBold)
                )
                Text("trackers & ads neutralized", style = MaterialTheme.typography.labelSmall)
            }

            // Minimal emerald sparkline chart (matching screen 5 of reference)
            Canvas(
                modifier = Modifier
                    .width(120.dp)
                    .height(40.dp)
            ) {
                val points = listOf(0.75f, 0.55f, 0.65f, 0.35f, 0.45f, 0.2f, 0.12f)
                val stepX = size.width / (points.size - 1)
                val path = Path()
                val fillPath = Path()
                points.forEachIndexed { i, yRatio ->
                    val x = i * stepX
                    val y = size.height * yRatio
                    if (i == 0) {
                        path.moveTo(x, y)
                        fillPath.moveTo(x, size.height)
                        fillPath.lineTo(x, y)
                    } else {
                        path.lineTo(x, y)
                        fillPath.lineTo(x, y)
                    }
                }
                fillPath.lineTo(size.width, size.height)
                fillPath.close()

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        listOf(M1caColors.Emerald.copy(alpha = 0.25f), Color.Transparent)
                    )
                )
                drawPath(
                    path = path,
                    color = M1caColors.Emerald,
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                )
                drawCircle(
                    color = M1caColors.Emerald,
                    radius = 3.5.dp.toPx(),
                    center = Offset(size.width, size.height * points.last())
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("$paramsStripped URL trackers stripped", style = MaterialTheme.typography.labelSmall)
            Text("Ephemeral • Zero telemetry", style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.TextSecondary))
        }
    }
}

@Composable
fun GlassBottomSheet(
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.65f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.BottomCenter
        ) {
            val shape = RoundedCornerShape(topStart = M1caRadius.sheet, topEnd = M1caRadius.sheet)
            SmokedGlassBox(
                modifier = modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    ),
                shape = shape,
                surfaceColor = M1caColors.SmokeGlassStrong,
                borderColor = M1caColors.GlassBorderStrong,
                shadowElevation = 24.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = M1caSpacing.xl, vertical = M1caSpacing.md)
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .width(38.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(M1caColors.GlassBorderStrong)
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(title, style = MaterialTheme.typography.titleLarge)
                        IconsaxIcon(
                            IconsaxGlyph.CLOSE,
                            size = 20.dp,
                            tint = M1caColors.TextSecondary,
                            modifier = Modifier.clickable(onClick = onDismiss)
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    content()
                    Spacer(Modifier.height(12.dp))
                }
            }
        }
    }
}

@Composable
fun GlassModal(
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        val shape = RoundedCornerShape(M1caRadius.lg)
        SmokedGlassBox(
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            surfaceColor = M1caColors.SmokeGlassStrong,
            borderColor = M1caColors.GlassBorderStrong,
            shadowElevation = 24.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(M1caSpacing.xl)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(title, style = MaterialTheme.typography.titleLarge)
                    IconsaxIcon(
                        IconsaxGlyph.CLOSE,
                        size = 19.dp,
                        tint = M1caColors.TextSecondary,
                        modifier = Modifier.clickable(onClick = onDismiss)
                    )
                }
                if (!subtitle.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(subtitle, style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(Modifier.height(16.dp))
                content()
            }
        }
    }
}
