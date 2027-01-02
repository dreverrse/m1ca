package com.m1ca.browser.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.m1ca.browser.R
import com.m1ca.browser.design.IconsaxGlyph
import com.m1ca.browser.design.IconsaxIcon
import com.m1ca.browser.design.JetBrainsMonoFamily
import com.m1ca.browser.design.M1caColors
import com.m1ca.browser.design.M1caLogoMark
import com.m1ca.browser.design.M1caMatrixLoader
import com.m1ca.browser.design.M1caMotionTokens
import com.m1ca.browser.design.M1caRadius
import com.m1ca.browser.design.M1caSpacing
import com.m1ca.browser.design.SmokedGlassBox
import com.m1ca.browser.design.rememberReducedMotion
import com.m1ca.browser.design.springClickable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    useBackdropBlur: Boolean = false,
    cornerRadius: Dp = M1caColors.customCornerRadiusDp.dp,
    contentPadding: PaddingValues = PaddingValues(M1caSpacing.lg),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val reducedMotion = rememberReducedMotion()
    val border by animateColorAsState(
        targetValue = if (highlighted) M1caColors.GlassBorderStrong else M1caColors.GlassBorder,
        animationSpec = tween(M1caMotionTokens.duration(M1caMotionTokens.DURATION_QUICK, reducedMotion), easing = M1caMotionTokens.EaseSmoothOut),
        label = "cardBorder"
    )
    val shape = RoundedCornerShape(cornerRadius)
    SmokedGlassBox(
        modifier = modifier.then(if (onClick != null) Modifier.clip(shape).springClickable(onClick = onClick) else Modifier),
        shape = shape,
        surfaceColor = if (highlighted) M1caColors.SmokeGlassStrong else M1caColors.SmokeGlass,
        borderColor = border,
        useBackdropBlur = useBackdropBlur,
        shadowElevation = if (highlighted) 10.dp else 5.dp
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
    val reducedMotion = rememberReducedMotion()
    val bg by animateColorAsState(
        targetValue = if (selected) M1caColors.SkyBlue else M1caColors.SmokeGlass,
        animationSpec = tween(M1caMotionTokens.duration(M1caMotionTokens.DURATION_QUICK, reducedMotion), easing = M1caMotionTokens.EaseSmoothOut),
        label = "capBg"
    )
    val border by animateColorAsState(
        targetValue = if (selected) M1caColors.SkyBlue else M1caColors.GlassBorder,
        animationSpec = tween(M1caMotionTokens.duration(M1caMotionTokens.DURATION_QUICK, reducedMotion), easing = M1caMotionTokens.EaseSmoothOut),
        label = "capBorder"
    )
    val shape = RoundedCornerShape(M1caRadius.capsule)
    SmokedGlassBox(
        modifier = modifier.then(if (onClick != null) Modifier.clip(shape).springClickable(onClick = onClick) else Modifier),
        shape = shape,
        surfaceColor = bg,
        borderColor = border,
        shadowElevation = if (selected) 7.dp else 3.dp
    ) {
        Box(modifier = Modifier.padding(contentPadding), contentAlignment = Alignment.Center) {
            content()
        }
    }
}

enum class GlassButtonVariant { PrimaryWhite, SecondaryGlass, Danger }

@Composable
fun GlassButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    glyph: Char? = null,
    variant: GlassButtonVariant = GlassButtonVariant.PrimaryWhite,
    enabled: Boolean = true,
    isLoading: Boolean = false
) {
    val shape = RoundedCornerShape(M1caRadius.capsule)
    val interactive = enabled && !isLoading
    val bg = when {
        !enabled -> M1caColors.SmokeGlassSubtle
        variant == GlassButtonVariant.PrimaryWhite -> M1caColors.SkyBlue
        variant == GlassButtonVariant.Danger -> M1caColors.DangerFill
        else -> M1caColors.SmokeGlassStrong
    }
    val border = when {
        !enabled -> M1caColors.GlassBorderSubtle
        variant == GlassButtonVariant.PrimaryWhite -> M1caColors.SkyBlue
        variant == GlassButtonVariant.Danger -> M1caColors.Danger.copy(alpha = 0.45f)
        else -> M1caColors.GlassBorderStrong
    }
    val fg = when {
        !enabled -> M1caColors.TextMuted
        variant == GlassButtonVariant.PrimaryWhite -> Color.White
        variant == GlassButtonVariant.Danger -> M1caColors.Danger
        else -> M1caColors.TextPrimary
    }

    SmokedGlassBox(
        modifier = modifier
            .clip(shape)
            .springClickable(enabled = interactive, onClick = onClick),
        shape = shape,
        surfaceColor = bg,
        borderColor = border,
        shadowElevation = if (variant == GlassButtonVariant.PrimaryWhite) 10.dp else 4.dp
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 18.dp, vertical = 13.dp)
                .align(Alignment.Center),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (isLoading) {
                M1caMatrixLoader(size = 15.dp, tint = fg)
                Spacer(Modifier.width(8.dp))
            } else if (glyph != null) {
                IconsaxIcon(glyph = glyph, size = 16.dp, tint = fg)
                Spacer(Modifier.width(7.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(color = fg, fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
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
    val reducedMotion = rememberReducedMotion()
    val trackBg by animateColorAsState(
        targetValue = if (checked) M1caColors.Emerald else M1caColors.CanvasDeep,
        animationSpec = tween(M1caMotionTokens.duration(M1caMotionTokens.DURATION_QUICK, reducedMotion), easing = M1caMotionTokens.EaseSmoothOut),
        label = "toggleTrack"
    )
    val thumbColor by animateColorAsState(
        targetValue = Color.White,
        animationSpec = tween(M1caMotionTokens.duration(M1caMotionTokens.DURATION_QUICK, reducedMotion)),
        label = "toggleThumb"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 20.dp else 2.dp,
        animationSpec = if (reducedMotion) tween(1) else M1caMotionTokens.snappySpring(),
        label = "toggleOffset"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(M1caRadius.sm))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 9.dp),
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
                .width(48.dp)
                .height(28.dp)
                .clip(RoundedCornerShape(M1caRadius.capsule))
                .background(trackBg)
                .padding(3.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .size(22.dp)
                    .shadow(2.dp, CircleShape)
                    .clip(CircleShape)
                    .background(thumbColor)
            )
        }
    }
}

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
            .then(if (onClick != null) Modifier.clip(shape).springClickable(onClick = onClick) else Modifier),
        shape = shape,
        surfaceColor = M1caColors.SmokeGlassStrong,
        borderColor = M1caColors.GlassBorderStrong,
        shadowElevation = 14.dp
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
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    if (value.isEmpty()) {
                        Text(placeholder, style = MaterialTheme.typography.bodyLarge.copy(color = M1caColors.TextMuted), maxLines = 2)
                    }
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        maxLines = 3,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = M1caColors.TextPrimary),
                        cursorBrush = SolidColor(M1caColors.SkyBlue),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { if (canSubmit) onSubmit() }),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (onAttachClick != null) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(M1caColors.SkyBlueFill)
                                .border(1.dp, M1caColors.SkyBlueBorder, CircleShape)
                                .springClickable(onClick = onAttachClick),
                            contentAlignment = Alignment.Center
                        ) {
                            IconsaxIcon(IconsaxGlyph.ADD, size = 15.dp, tint = M1caColors.SkyBlue)
                        }
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(M1caRadius.capsule))
                            .background(M1caColors.CanvasDeep)
                            .border(1.dp, M1caColors.GlassBorder, RoundedCornerShape(M1caRadius.capsule))
                            .springClickable(onClick = onModeClick)
                            .padding(horizontal = 11.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            modeLabel,
                            style = MaterialTheme.typography.labelMedium.copy(color = M1caColors.TextPrimary),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.width(4.dp))
                        IconsaxIcon(IconsaxGlyph.ARROW_RIGHT, size = 11.dp, tint = M1caColors.SkyBlue)
                    }
                }

                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(if (canSubmit || readOnly) M1caColors.SkyBlue else M1caColors.CanvasDeep)
                        .springClickable(enabled = canSubmit || onClick != null) {
                            if (readOnly && onClick != null) onClick() else onSubmit()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    IconsaxIcon(
                        glyph = IconsaxGlyph.ARROW_UP,
                        size = 16.dp,
                        tint = if (canSubmit || readOnly) Color.White else M1caColors.TextMuted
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
    placeholder: String = "Search Google or type URL…",
    useBackdropBlur: Boolean = false
) {
    val shape = RoundedCornerShape(M1caRadius.capsule)
    SmokedGlassBox(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        surfaceColor = M1caColors.SmokeGlassStrong,
        borderColor = if (value.isNotEmpty()) M1caColors.SkyBlueBorder else M1caColors.GlassBorder,
        useBackdropBlur = useBackdropBlur
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconsaxIcon(IconsaxGlyph.SEARCH, size = 17.dp, tint = M1caColors.SkyBlue)
            Spacer(Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (value.isEmpty()) {
                    Text(placeholder, style = MaterialTheme.typography.bodyMedium.copy(color = M1caColors.TextMuted), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = M1caColors.TextPrimary),
                    cursorBrush = SolidColor(M1caColors.SkyBlue),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { onSubmit() }),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (value.isNotEmpty()) {
                IconsaxIcon(IconsaxGlyph.CLOSE, 16.dp, M1caColors.TextSecondary, Modifier.clickable { onValueChange("") })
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
            modifier = Modifier.widthIn(max = 310.dp),
            shape = shape,
            surfaceColor = if (isUser) M1caColors.SkyBlue else M1caColors.SmokeGlassStrong,
            borderColor = if (isUser) M1caColors.SkyBlue else M1caColors.GlassBorder
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)) {
                if (!metaLabel.isNullOrBlank()) {
                    Text(
                        text = metaLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = if (isUser) Color.White.copy(alpha = 0.78f) else M1caColors.SkyBlue
                        )
                    )
                    Spacer(Modifier.height(4.dp))
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = if (isUser) Color.White else M1caColors.TextPrimary
                    )
                )
                if (!actionLabel.isNullOrBlank() && onActionClick != null) {
                    Spacer(Modifier.height(10.dp))
                    GlassCapsule(selected = true, onClick = onActionClick) {
                        Text(actionLabel, style = MaterialTheme.typography.labelMedium.copy(color = Color.White))
                    }
                }
            }
        }
    }
}

enum class M1caNavTab(val label: String, val glyph: Char) {
    HOME("Home", IconsaxGlyph.HOME),
    AGENT("AI", IconsaxGlyph.CPU),
    DOWNLOADS("Downloads", IconsaxGlyph.DOWNLOAD),
    SETTINGS("Settings", IconsaxGlyph.SETTINGS)
}

/**
 * Clean Solid iPhone Floating Pill Dock — 100% solid surface (zero gradients, zero glitches):
 * - Light Mode: Crisp solid white pill (#FFFFFF) with soft hairline border
 * - Dark Mode: Crisp solid iOS dark pill (#1C1C1E) with hairline border
 * - Center Agent tab uses pure transparent m1ca stepped-M emblem (no background!)
 * - Direct 1-tap Downloads tab with live activity badge when Turbo Downloader is running
 */
@Composable
fun FloatingNavigation(
    activeTab: M1caNavTab,
    onSelect: (M1caNavTab) -> Unit,
    hasActiveDownloads: Boolean = false,
    modifier: Modifier = Modifier
) {
    val dockShape = RoundedCornerShape(28.dp)
    val tabs = M1caNavTab.entries
    val activeIdx = tabs.indexOf(activeTab).coerceAtLeast(0)
    val palette = M1caColors.activePalette

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                .height(60.dp)
                .shadow(
                    elevation = if (palette.isDark) 10.dp else 6.dp,
                    shape = dockShape,
                    ambientColor = palette.ambientShadow,
                    spotColor = palette.spotShadow
                )
                .clip(dockShape)
                .background(palette.dockSurface)
                .border(0.75.dp, palette.dockBorder, dockShape)
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp)
            ) {
                val reducedMotion = rememberReducedMotion()
                val slotWidth = maxWidth / tabs.size
                val dotCenterX by animateDpAsState(
                    targetValue = slotWidth * activeIdx + (slotWidth / 2) - 2.5.dp,
                    animationSpec = if (reducedMotion) tween(1) else M1caMotionTokens.morphSpring(),
                    label = "navDotGlide"
                )

                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    tabs.forEach { tab ->
                        val selected = tab == activeTab
                        val fg by animateColorAsState(
                            targetValue = if (selected) palette.dockActiveIcon else palette.dockInactiveIcon,
                            animationSpec = tween(M1caMotionTokens.duration(M1caMotionTokens.DURATION_QUICK, reducedMotion), easing = M1caMotionTokens.EaseSmoothOut),
                            label = "navIconTint"
                        )
                        val scale by animateFloatAsState(
                            targetValue = if (selected && !reducedMotion) 1.07f else if (reducedMotion) 1f else 0.96f,
                            animationSpec = if (reducedMotion) tween(1) else M1caMotionTokens.snappySpring(),
                            label = "navIconScale"
                        )

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = { onSelect(tab) }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (tab == M1caNavTab.AGENT) {
                                M1caLogoMark(
                                    height = 17.dp,
                                    tint = fg,
                                    modifier = Modifier
                                        .offset(y = (-2).dp)
                                        .graphicsLayer { scaleX = scale; scaleY = scale }
                                )
                            } else {
                                Box(contentAlignment = Alignment.TopEnd) {
                                    IconsaxIcon(
                                        glyph = tab.glyph,
                                        size = 21.dp,
                                        tint = fg,
                                        modifier = Modifier
                                            .offset(y = (-2).dp)
                                            .graphicsLayer { scaleX = scale; scaleY = scale }
                                    )
                                    if (tab == M1caNavTab.DOWNLOADS && hasActiveDownloads) {
                                        Box(
                                            modifier = Modifier
                                                .offset(x = 3.dp, y = (-3).dp)
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(M1caColors.SkyBlue)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Clean iPhone active dot
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .offset(x = dotCenterX, y = (-7).dp)
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(palette.dockActiveDot)
                )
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
    isLoading: Boolean = false,
    onBack: () -> Unit,
    onHome: () -> Unit = {},
    onAddressClick: () -> Unit,
    onReload: () -> Unit = {},
    onStop: () -> Unit = {},
    onShieldClick: () -> Unit,
    onZapToggle: () -> Unit,
    onTabsClick: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = M1caColors.isDark
    val solidSurface = M1caColors.ElevatedSurface
    val borderStroke = M1caColors.GlassBorderStrong
    val innerPillBg = M1caColors.CanvasDeep
    val barShape = RoundedCornerShape(M1caRadius.capsule)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .shadow(
                elevation = if (isDark) 8.dp else 5.dp,
                shape = barShape,
                ambientColor = M1caColors.activePalette.ambientShadow,
                spotColor = M1caColors.activePalette.spotShadow
            )
            .clip(barShape)
            .background(solidSurface)
            .border(0.75.dp, borderStroke, barShape)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ToolbarGlyphBtn(
                glyph = IconsaxGlyph.HOME,
                tint = M1caColors.TextPrimary,
                enabled = true,
                onClick = onHome
            )

            Spacer(Modifier.width(4.dp))

            // Clean Chrome/Safari wide address capsule (Shield/Lock -> X-Ray, URL -> Search, Reload -> Refresh)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(M1caRadius.capsule))
                    .background(innerPillBg)
                    .clickable(onClick = onAddressClick)
                    .padding(start = 10.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(M1caRadius.capsule))
                        .springClickable(onClick = onShieldClick)
                        .padding(end = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconsaxIcon(
                        glyph = if (isHttps) IconsaxGlyph.LOCK else IconsaxGlyph.UNLOCK,
                        size = 13.dp,
                        tint = if (isHttps) M1caColors.Emerald else M1caColors.Amber
                    )
                    if (blockedCount > 0) {
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = if (blockedCount > 99) "99+" else "$blockedCount",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFamily,
                                color = M1caColors.Emerald,
                                fontWeight = FontWeight.SemiBold
                            ),
                            maxLines = 1
                        )
                    }
                }
                Text(
                    text = displayUrl.ifBlank { "Search or URL" },
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = JetBrainsMonoFamily,
                        color = M1caColors.TextPrimary
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (displayUrl.isNotBlank()) {
                    Spacer(Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .springClickable(onClick = if (isLoading) onStop else onReload),
                        contentAlignment = Alignment.Center
                    ) {
                        IconsaxIcon(
                            glyph = if (isLoading) IconsaxGlyph.CLOSE else IconsaxGlyph.REFRESH,
                            size = 14.dp,
                            tint = M1caColors.TextSecondary
                        )
                    }
                }
            }

            Spacer(Modifier.width(6.dp))

            // Chrome-style Tab Switcher Square
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .border(1.4.dp, M1caColors.TextPrimary, RoundedCornerShape(7.dp))
                    .springClickable(onClick = onTabsClick),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (tabCount > 99) ":D" else "$tabCount",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFamily,
                        color = M1caColors.TextPrimary,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
            }

            Spacer(Modifier.width(2.dp))
            ToolbarGlyphBtn(glyph = IconsaxGlyph.MORE, tint = M1caColors.TextPrimary, onClick = onMoreClick)
        }
    }
}

@Composable
private fun ToolbarGlyphBtn(glyph: Char, tint: Color, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .springClickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        IconsaxIcon(glyph = glyph, size = 16.dp, tint = tint)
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
    identitySalt: Int? = null,
    onSelect: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(modifier = modifier, highlighted = isActive, contentPadding = PaddingValues(14.dp), onClick = onSelect) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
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
                        style = MaterialTheme.typography.titleMedium.copy(color = if (isActive) M1caColors.SkyBlue else M1caColors.TextPrimary),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(spaceName, style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.SkyBlue))
                    if (identitySalt != null) {
                        Spacer(Modifier.width(5.dp))
                        Text("ID#$identitySalt", style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily))
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = url,
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (blockedCount > 0) {
                Text(
                    text = "${blockedCount}×",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily, color = M1caColors.Emerald),
                    modifier = Modifier.padding(end = 8.dp)
                )
            }
            IconsaxIcon(IconsaxGlyph.CLOSE, 18.dp, M1caColors.TextSecondary, Modifier.clickable(onClick = onClose))
        }
    }
}

@Composable
fun PrivacyStatusCard(
    adsBlocked: Int,
    paramsStripped: Int,
    httpsOnly: Boolean,
    rustLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val mbSaved = remember(adsBlocked) { String.format(Locale.ROOT, "%.1f MB", adsBlocked * 0.085) }
    val secSaved = remember(adsBlocked) { String.format(Locale.ROOT, "%.1fs", adsBlocked * 0.14) }

    GlassCard(modifier = modifier, highlighted = true, onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                IconsaxIcon(IconsaxGlyph.SHIELD_TICK, size = 19.dp, tint = M1caColors.SkyBlue)
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("m1ca Shield", style = MaterialTheme.typography.titleMedium, maxLines = 1)
                    Text(
                        rustLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily, color = M1caColors.SkyBlue),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(M1caRadius.capsule))
                    .background(M1caColors.SkyBlueFill)
                    .padding(horizontal = 9.dp, vertical = 4.dp)
            ) {
                Text(if (httpsOnly) "HTTPS-Only" else "Shield ON", style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.SkyBlue))
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "$adsBlocked",
                    style = MaterialTheme.typography.displaySmall.copy(fontFamily = JetBrainsMonoFamily, color = M1caColors.SkyBlue)
                )
                Text("blocked • $mbSaved & $secSaved saved", style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }

            Canvas(modifier = Modifier.width(96.dp).height(36.dp)) {
                val pts = listOf(0.76f, 0.54f, 0.64f, 0.34f, 0.44f, 0.2f, 0.12f)
                val dx = size.width / (pts.size - 1)
                val path = Path()
                val fill = Path()
                pts.forEachIndexed { i, r ->
                    val x = i * dx
                    val y = size.height * r
                    if (i == 0) {
                        path.moveTo(x, y); fill.moveTo(x, size.height); fill.lineTo(x, y)
                    } else {
                        path.lineTo(x, y); fill.lineTo(x, y)
                    }
                }
                fill.lineTo(size.width, size.height); fill.close()
                drawPath(fill, M1caColors.SkyBlue.copy(alpha = 0.12f))
                drawPath(path, M1caColors.SkyBlue, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
                drawCircle(M1caColors.SkyBlue, 3.2.dp.toPx(), Offset(size.width, size.height * pts.last()))
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("$paramsStripped params stripped", style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily))
            Text("Ephemeral • Zero trace", style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.TextSecondary))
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
    val reducedMotion = rememberReducedMotion()
    var entered by remember { mutableStateOf(reducedMotion) }
    LaunchedEffect(Unit) { entered = true }
    val slideProgress by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(
            durationMillis = M1caMotionTokens.duration(M1caMotionTokens.DURATION_FAST, reducedMotion),
            easing = M1caMotionTokens.EaseSmoothOut
        ),
        label = "sheetEnter"
    )

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x55071226).copy(alpha = 0.34f * slideProgress))
                .clickable(remember { MutableInteractionSource() }, null, onClick = onDismiss),
            contentAlignment = Alignment.BottomCenter
        ) {
            val shape = RoundedCornerShape(topStart = M1caRadius.sheet, topEnd = M1caRadius.sheet)
            SmokedGlassBox(
                modifier = modifier
                    .fillMaxWidth()
                    .heightIn(max = 600.dp)
                    .graphicsLayer {
                        alpha = slideProgress
                        translationY = (1f - slideProgress) * 64f
                    }
                    .imePadding()
                    .clickable(remember { MutableInteractionSource() }, null, onClick = {}),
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
                        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        IconsaxIcon(IconsaxGlyph.CLOSE, 20.dp, M1caColors.TextSecondary, Modifier.clickable(onClick = onDismiss))
                    }
                    Spacer(Modifier.height(12.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        content = content
                    )
                    Spacer(Modifier.height(8.dp))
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
    val reducedMotion = rememberReducedMotion()
    var entered by remember { mutableStateOf(reducedMotion) }
    LaunchedEffect(Unit) { entered = true }
    val enterProgress by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(
            durationMillis = M1caMotionTokens.duration(M1caMotionTokens.DURATION_FAST, reducedMotion),
            easing = M1caMotionTokens.EaseSmoothOut
        ),
        label = "modalEnter"
    )
    val modalScale = M1caMotionTokens.SCALE_LARGE + (1f - M1caMotionTokens.SCALE_LARGE) * enterProgress

    Dialog(onDismissRequest = onDismiss) {
        val shape = RoundedCornerShape(M1caRadius.lg)
        SmokedGlassBox(
            modifier = modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .graphicsLayer {
                    alpha = enterProgress
                    scaleX = modalScale
                    scaleY = modalScale
                }
                .imePadding(),
            shape = shape,
            surfaceColor = M1caColors.SmokeGlassStrong,
            borderColor = M1caColors.GlassBorderStrong,
            shadowElevation = 24.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(M1caSpacing.xl)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.width(8.dp))
                    IconsaxIcon(IconsaxGlyph.CLOSE, 19.dp, M1caColors.TextSecondary, Modifier.clickable(onClick = onDismiss))
                }
                if (!subtitle.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(subtitle, style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(Modifier.height(14.dp))
                content()
            }
        }
    }
}
