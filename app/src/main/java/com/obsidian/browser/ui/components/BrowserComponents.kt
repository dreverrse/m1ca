package com.obsidian.browser.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.obsidian.browser.design.FrostedGlassContainer
import com.obsidian.browser.design.ObsidianColors
import com.obsidian.browser.design.ObsidianIcons
import com.obsidian.browser.design.ObsidianRadius

enum class NavTab(val label: String, val icon: ImageVector) {
    HOME("Home", ObsidianIcons.Home),
    EXPLORE("Explore", ObsidianIcons.Explore),
    AI_AGENT("AI Agent", ObsidianIcons.Sparkle),
    LIBRARY("Library", ObsidianIcons.Library),
    SETTINGS("Settings", ObsidianIcons.Settings)
}

/**
 * 10. FloatingNavigation — Signature Liquid Obsidian floating glass capsule with Ice Blue active indicator.
 */
@Composable
fun FloatingNavigation(
    activeTab: NavTab,
    onSelect: (NavTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val capsuleShape = RoundedCornerShape(ObsidianRadius.capsule)

    FrostedGlassContainer(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        shape = capsuleShape,
        surfaceColor = ObsidianColors.GlassCapsuleSurface,
        borderColor = ObsidianColors.GlassBorderStrong,
        shadowElevation = 18.dp,
        blurRadius = 20.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            NavTab.entries.forEach { tab ->
                val selected = tab == activeTab
                val itemBg by animateColorAsState(
                    targetValue = if (selected) ObsidianColors.IceBlueFill else Color.Transparent,
                    animationSpec = tween(200),
                    label = "navItemBg"
                )
                val itemBorder by animateColorAsState(
                    targetValue = if (selected) ObsidianColors.IceBlueBorder else Color.Transparent,
                    animationSpec = tween(200),
                    label = "navItemBorder"
                )
                val contentTint by animateColorAsState(
                    targetValue = if (selected) ObsidianColors.IceBlueBright else ObsidianColors.TextSecondary,
                    animationSpec = tween(200),
                    label = "navItemTint"
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(capsuleShape)
                        .background(itemBg)
                        .border(1.dp, itemBorder, capsuleShape)
                        .clickable { onSelect(tab) }
                        .padding(vertical = 7.dp, horizontal = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.label,
                        tint = contentTint,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = contentTint,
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

/**
 * 11. BrowserToolbar — Minimalist frosted glass top bar preserving maximum webpage readability.
 */
@Composable
fun BrowserToolbar(
    displayUrl: String,
    isHttps: Boolean,
    blockedCount: Int,
    tabCount: Int,
    canGoBack: Boolean,
    onBack: () -> Unit,
    onAddressClick: () -> Unit,
    onShieldClick: () -> Unit,
    onTabsClick: () -> Unit,
    onReloadClick: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FrostedGlassContainer(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp),
        shape = RoundedCornerShape(ObsidianRadius.capsule),
        surfaceColor = ObsidianColors.GlassSurfaceStrong,
        borderColor = ObsidianColors.GlassBorder,
        shadowElevation = 10.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ToolbarIconButton(
                icon = ObsidianIcons.Back,
                contentDescription = "Back",
                tint = if (canGoBack) ObsidianColors.TextPrimary else ObsidianColors.TextMuted,
                enabled = canGoBack,
                onClick = onBack
            )

            // Shield button with live blocked count
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(ObsidianRadius.capsule))
                    .clickable(onClick = onShieldClick)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = ObsidianIcons.Shield,
                    contentDescription = "Privacy Shield",
                    tint = ObsidianColors.IceBlue,
                    modifier = Modifier.size(18.dp)
                )
                if (blockedCount > 0) {
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = if (blockedCount > 99) "99+" else blockedCount.toString(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = ObsidianColors.IceBlueBright,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }

            // Address pill
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(ObsidianRadius.capsule))
                    .background(ObsidianColors.DeepBlack.copy(alpha = 0.55f))
                    .border(1.dp, ObsidianColors.GlassBorderSubtle, RoundedCornerShape(ObsidianRadius.capsule))
                    .clickable(onClick = onAddressClick)
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (isHttps) ObsidianIcons.Lock else ObsidianIcons.LockOpen,
                    contentDescription = null,
                    tint = if (isHttps) ObsidianColors.SafeEmerald else ObsidianColors.WarningAmber,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = displayUrl.ifBlank { "Search or enter URL" },
                    style = MaterialTheme.typography.bodyMedium.copy(color = ObsidianColors.TextPrimary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            ToolbarIconButton(
                icon = ObsidianIcons.Reload,
                contentDescription = "Reload",
                tint = ObsidianColors.TextSecondary,
                onClick = onReloadClick
            )

            // Tab counter pill
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .border(1.3.dp, ObsidianColors.IceBlueBorder, RoundedCornerShape(7.dp))
                    .clickable(onClick = onTabsClick),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = tabCount.toString(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = ObsidianColors.IceBlueBright,
                        fontWeight = FontWeight.Bold
                    )
                )
            }

            ToolbarIconButton(
                icon = ObsidianIcons.More,
                contentDescription = "More",
                tint = ObsidianColors.TextSecondary,
                onClick = onMoreClick
            )
        }
    }
}

@Composable
private fun ToolbarIconButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
    }
}

/**
 * 12. BrowserTabCard — Frosted tab preview card for Tab Manager.
 */
@Composable
fun BrowserTabCard(
    title: String,
    url: String,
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
            Icon(
                imageVector = if (isHttps) ObsidianIcons.Lock else ObsidianIcons.LockOpen,
                contentDescription = null,
                tint = if (isActive) ObsidianColors.IceBlue else ObsidianColors.SafeEmerald,
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title.ifBlank { "New Tab" },
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = if (isActive) ObsidianColors.IceBlueBright else ObsidianColors.TextPrimary
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = url,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (blockedCount > 0) {
                GlassCapsule(
                    selected = false,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "$blockedCount blocked",
                        style = MaterialTheme.typography.labelSmall.copy(color = ObsidianColors.IceBlue)
                    )
                }
                Spacer(Modifier.width(6.dp))
            }
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onClose),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = ObsidianIcons.Close,
                    contentDescription = "Close tab",
                    tint = ObsidianColors.TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

/**
 * 13. PrivacyStatusCard — Real-time zero-telemetry privacy shield summary card.
 */
@Composable
fun PrivacyStatusCard(
    adsBlocked: Int,
    trackersStripped: Int,
    httpsOnly: Boolean,
    ephemeralActive: Boolean,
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
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(ObsidianColors.IceBlueFill)
                        .border(1.dp, ObsidianColors.IceBlueBorder, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = ObsidianIcons.Shield,
                        contentDescription = null,
                        tint = ObsidianColors.IceBlueBright,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Obsidian Privacy Shield",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = if (ephemeralActive) "Ephemeral • Zero telemetry" else "Active protection",
                        style = MaterialTheme.typography.labelMedium.copy(color = ObsidianColors.IceBlue)
                    )
                }
            }
            GlassCapsule(
                selected = httpsOnly,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = if (httpsOnly) "HTTPS-Only" else "Standard",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = if (httpsOnly) ObsidianColors.IceBlueBright else ObsidianColors.TextSecondary
                    )
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            MetricColumn(label = "Ads & Trackers", value = adsBlocked.toString())
            MetricColumn(label = "Params Stripped", value = trackersStripped.toString())
            MetricColumn(label = "3P Cookies", value = "Blocked")
        }
    }
}

@Composable
private fun MetricColumn(label: String, value: String) {
    Column {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(color = ObsidianColors.IceBlueBright)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall
        )
    }
}
