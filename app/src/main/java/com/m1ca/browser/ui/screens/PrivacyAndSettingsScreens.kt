package com.m1ca.browser.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.m1ca.browser.browser.M1caBrowserController
import com.m1ca.browser.data.LiveFeedsEngine
import com.m1ca.browser.data.VibeMode
import com.m1ca.browser.design.IconsaxGlyph
import com.m1ca.browser.design.IconsaxIcon
import com.m1ca.browser.design.JetBrainsMonoFamily
import com.m1ca.browser.design.M1caColors
import com.m1ca.browser.design.M1caLogoBadge
import com.m1ca.browser.design.M1caRadius
import com.m1ca.browser.design.M1caSpacing
import com.m1ca.browser.nativecore.M1caRustCore
import com.m1ca.browser.privacy.SearchEngine
import com.m1ca.browser.ui.components.GlassButton
import com.m1ca.browser.ui.components.GlassButtonVariant
import com.m1ca.browser.ui.components.GlassCard
import com.m1ca.browser.ui.components.GlassModal
import com.m1ca.browser.ui.components.GlassToggle
import com.m1ca.browser.ui.components.PrivacyStatusCard
import com.m1ca.browser.ui.navigation.M1caScreen

@Composable
fun PrivacyDashboardScreen(
    controller: M1caBrowserController,
    onNavigate: (M1caScreen) -> Unit,
    onBack: () -> Unit
) {
    val rev = controller.configRevision
    val cfg = controller.config
    var adBlock by remember(rev) { mutableStateOf(cfg.adBlockEnabled) }
    var httpsOnly by remember(rev) { mutableStateOf(cfg.httpsOnly) }
    var antiFp by remember(rev) { mutableStateOf(cfg.antiFingerprint) }
    var antiShot by remember(rev) { mutableStateOf(cfg.antiScreenshot) }
    var wipeOnBg by remember(rev) { mutableStateOf(cfg.autoWipeOnBackground) }
    var confirmBurn by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(M1caColors.StudioBackdropBrush)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = M1caSpacing.lg)
            .padding(bottom = M1caSpacing.FloatingNavClearance)
    ) {
        SubPageHeader("Privacy Dashboard", M1caRustCore.engineLabel, onBack)

        PrivacyStatusCard(
            adsBlocked = controller.sessionAdsBlocked,
            paramsStripped = controller.sessionParamsStripped,
            httpsOnly = httpsOnly,
            rustLabel = M1caRustCore.engineLabel,
            onClick = {}
        )

        Spacer(Modifier.height(12.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassCard(modifier = Modifier.weight(1f), contentPadding = PaddingValues(14.dp)) {
                Text("${controller.sessionHttpsUpgrades}", style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFamily))
                Text("HTTPS Upgrades", style = MaterialTheme.typography.labelSmall)
            }
            GlassCard(modifier = Modifier.weight(1f), contentPadding = PaddingValues(14.dp)) {
                Text("${controller.adBlockEngine.builtInCount()}+", style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFamily))
                Text("Rust Filter Rules", style = MaterialTheme.typography.labelSmall)
            }
        }

        Spacer(Modifier.height(14.dp))
        GlassCard {
            GlassToggle(adBlock, { adBlock = it; cfg.adBlockEnabled = it; controller.applyPrivacySettings(true) }, title = "Ad & Tracker Blocker", subtitle = "Rust-accelerated network blocker")
            GlassToggle(httpsOnly, { httpsOnly = it; cfg.httpsOnly = it; controller.applyPrivacySettings(true) }, title = "HTTPS-Only Mode", subtitle = "Upgrade HTTP & block insecure subresources")
            GlassToggle(antiFp, { antiFp = it; cfg.antiFingerprint = it; controller.applyPrivacySettings(true) }, title = "Anti-Fingerprinting & Anti-WebRTC", subtitle = "Reduced UA, Canvas/WebGL noise & IP shield")
            GlassToggle(antiShot, { antiShot = it; cfg.antiScreenshot = it; controller.applyPrivacySettings() }, title = "Anti-Screenshot (FLAG_SECURE)", subtitle = "Hide app preview in Android Recents")
            GlassToggle(wipeOnBg, { wipeOnBg = it; cfg.autoWipeOnBackground = it; controller.bumpConfigRevision() }, title = "Auto-Wipe on Background", subtitle = "Shred session whenever you switch apps")
        }

        Spacer(Modifier.height(12.dp))
        NavLinkCard("AdBlock Settings", "Persisted custom block/allow domains + cosmetic filter", IconsaxGlyph.SHIELD_TICK) {
            onNavigate(M1caScreen.ADBLOCK_SETTINGS)
        }
        Spacer(Modifier.height(8.dp))
        NavLinkCard("Website Permissions", "JavaScript, 3P cookies, pop-ups, autoplay & HTTP exceptions", IconsaxGlyph.LOCK) {
            onNavigate(M1caScreen.WEBSITE_PERMISSIONS)
        }
        Spacer(Modifier.height(8.dp))
        NavLinkCard("Live Page X-Ray", "Inspect active DOM scripts, storage & intercepted hosts", IconsaxGlyph.RADAR) {
            controller.refreshPageSnapshot()
            onNavigate(M1caScreen.PAGE_XRAY)
        }

        Spacer(Modifier.height(16.dp))
        GlassButton(
            text = "Shred Session Now",
            onClick = { confirmBurn = true },
            glyph = IconsaxGlyph.BROOM,
            variant = GlassButtonVariant.Danger,
            modifier = Modifier.fillMaxWidth()
        )
    }

    if (confirmBurn) {
        GlassModal("Shred Session?", { confirmBurn = false }, subtitle = "Wipes all tabs, cookies, caches, storage & history.") {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassButton("Cancel", { confirmBurn = false }, Modifier.weight(1f), variant = GlassButtonVariant.SecondaryGlass)
                GlassButton("Shred", { confirmBurn = false; controller.shredSession() }, Modifier.weight(1f), variant = GlassButtonVariant.Danger)
            }
        }
    }
}

@Composable
fun AdBlockSettingsScreen(
    controller: M1caBrowserController,
    onBack: () -> Unit
) {
    val rev = controller.configRevision
    val cfg = controller.config
    var adBlock by remember(rev) { mutableStateOf(cfg.adBlockEnabled) }
    var cosmetic by remember(rev) { mutableStateOf(cfg.cosmeticFilterEnabled) }
    var sanitizer by remember(rev) { mutableStateOf(cfg.urlSanitizerEnabled) }

    var customInput by remember { mutableStateOf("") }
    var rulesVer by remember { mutableStateOf(0) }
    val customBlocked = remember(rulesVer) { controller.adBlockEngine.getCustomBlocked() }
    val customAllowed = remember(rulesVer) { controller.adBlockEngine.getCustomAllowed() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(M1caColors.StudioBackdropBrush)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = M1caSpacing.lg)
            .padding(bottom = 28.dp)
    ) {
        SubPageHeader("AdBlock Settings", "${controller.adBlockEngine.builtInCount()}+ rules • Custom lists saved locally", onBack)

        GlassCard {
            GlassToggle(adBlock, { adBlock = it; cfg.adBlockEnabled = it; controller.applyPrivacySettings(true) }, title = "Network Ad & Tracker Blocking", subtitle = "Blocks ad requests before hitting network")
            GlassToggle(cosmetic, { cosmetic = it; cfg.cosmeticFilterEnabled = it; controller.applyPrivacySettings(true) }, title = "Cosmetic Element Hiding", subtitle = "Collapses empty ad slots & sticky banners")
            GlassToggle(sanitizer, { sanitizer = it; cfg.urlSanitizerEnabled = it; controller.bumpConfigRevision() }, title = "Rust URL Tracking Stripper", subtitle = "Strips utm_*, fbclid, gclid, ttclid & si")
        }

        Spacer(Modifier.height(14.dp))
        GlassCard {
            Text("Persisted Custom Domain Rules", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text("Saved locally to device storage so rules persist across restarts.", style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(10.dp))

            ModalInputField("Domain", customInput, { customInput = it }, "tracker.example.com")
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassButton("Block", {
                    if (customInput.isNotBlank()) {
                        controller.adBlockEngine.addCustomBlock(customInput); customInput = ""; rulesVer++
                    }
                }, Modifier.weight(1f), variant = GlassButtonVariant.Danger)
                GlassButton("Allow", {
                    if (customInput.isNotBlank()) {
                        controller.adBlockEngine.allowDomain(customInput); customInput = ""; rulesVer++
                    }
                }, Modifier.weight(1f), variant = GlassButtonVariant.PrimaryWhite)
            }

            if (customBlocked.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                Text("CUSTOM BLOCKED", style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.Danger))
                customBlocked.forEach { d ->
                    RuleItemRow(d) { controller.adBlockEngine.removeCustomBlock(d); rulesVer++ }
                }
            }
            if (customAllowed.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                Text("ALLOWLISTED SITES", style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.Emerald))
                customAllowed.forEach { d ->
                    RuleItemRow(d) { controller.adBlockEngine.removeAllowedDomain(d); rulesVer++ }
                }
            }
        }
    }
}

@Composable
private fun RuleItemRow(domain: String, onRemove: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(
            domain,
            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily, color = M1caColors.TextPrimary),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        IconsaxIcon(IconsaxGlyph.CLOSE, 16.dp, M1caColors.TextSecondary, Modifier.clickable(onClick = onRemove))
    }
}

@Composable
fun WebsitePermissionsScreen(
    controller: M1caBrowserController,
    onBack: () -> Unit
) {
    val rev = controller.configRevision
    val cfg = controller.config
    var js by remember(rev) { mutableStateOf(cfg.javaScriptEnabled) }
    var cookies3p by remember(rev) { mutableStateOf(cfg.blockThirdPartyCookies) }
    var popups by remember(rev) { mutableStateOf(cfg.blockPopups) }
    var autoplay by remember(rev) { mutableStateOf(cfg.blockAutoplay) }
    var desktop by remember(rev) { mutableStateOf(cfg.desktopMode) }
    var smartDark by remember(rev) { mutableStateOf(cfg.smartWebDarkMode) }
    val httpHosts = remember(rev) { cfg.sessionAllowedHttpHosts.sorted() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(M1caColors.StudioBackdropBrush)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = M1caSpacing.lg)
            .padding(bottom = 28.dp)
    ) {
        SubPageHeader("Website Permissions", "Strict sandbox defaults for all sites", onBack)

        GlassCard {
            GlassToggle(js, { js = it; cfg.javaScriptEnabled = it; controller.applyPrivacySettings(true) }, title = "JavaScript Execution", subtitle = "Disable for ultra-light & max security")
            GlassToggle(cookies3p, { cookies3p = it; cfg.blockThirdPartyCookies = it; controller.applyPrivacySettings(true) }, title = "Block Third-Party Cookies", subtitle = "Stops cross-site tracking cookies")
            GlassToggle(popups, { popups = it; cfg.blockPopups = it; controller.applyPrivacySettings(true) }, title = "Block Pop-ups & Pop-unders", subtitle = "Prevents unsolicited windows")
            GlassToggle(autoplay, { autoplay = it; cfg.blockAutoplay = it; controller.applyPrivacySettings(true) }, title = "Block Media Autoplay", subtitle = "Requires tap before media playback")
            GlassToggle(smartDark, { smartDark = it; cfg.smartWebDarkMode = it; controller.applyPrivacySettings(false) }, title = "Smart Web Dark Mode", subtitle = "Softly darkens bright white websites")
            GlassToggle(desktop, { desktop = it; cfg.desktopMode = it; controller.applyPrivacySettings(true) }, title = "Desktop Mode", subtitle = "Generic Linux Chrome User-Agent")
        }

        Spacer(Modifier.height(14.dp))
        GlassCard {
            Text("OS-Locked Defenses", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            LockedRow("Geolocation", "Denied")
            LockedRow("Camera & Microphone", "Denied")
            LockedRow("Local file:// Access", "Disabled")
            LockedRow("X-Requested-With Header", "Stripped")
            LockedRow("WebView Metrics (UMA)", "Opted Out")
        }

        Spacer(Modifier.height(14.dp))
        GlassCard {
            Text("Session HTTP Exceptions", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            if (httpHosts.isEmpty()) {
                Text("None approved this session.", style = MaterialTheme.typography.bodyMedium)
            } else {
                httpHosts.forEach { h ->
                    RuleItemRow(h) { cfg.sessionAllowedHttpHosts.remove(h); controller.bumpConfigRevision() }
                }
            }
        }
    }
}

@Composable
private fun LockedRow(label: String, state: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium.copy(color = M1caColors.TextPrimary), modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.width(8.dp))
        Text(state, style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily, color = M1caColors.Emerald), maxLines = 1)
    }
}

/**
 * Clean Settings Screen — 100% free & open, zero m1ca MAX / paywall bloat!
 */
@Composable
fun SettingsScreen(
    controller: M1caBrowserController,
    onNavigate: (M1caScreen) -> Unit
) {
    val rev = controller.configRevision
    val cfg = controller.config
    var showEngineModal by remember { mutableStateOf(false) }
    var showVibeModal by remember { mutableStateOf(false) }
    var showCityModal by remember { mutableStateOf(false) }
    var showAiModal by remember { mutableStateOf(false) }
    var smartDark by remember(rev) { mutableStateOf(cfg.smartWebDarkMode) }
    var bionicDefault by remember(rev) { mutableStateOf(cfg.bionicReadingEnabled) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(M1caColors.StudioBackdropBrush)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = M1caSpacing.lg)
            .padding(bottom = M1caSpacing.FloatingNavClearance)
    ) {
        Spacer(Modifier.height(18.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            M1caLogoBadge(size = 42.dp, cornerRadius = 12.dp)
            Spacer(Modifier.width(12.dp))
            Column {
                Text("m1ca v1.0.0", style = MaterialTheme.typography.headlineMedium)
                Text(M1caRustCore.engineLabel, style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily, color = M1caColors.SkyBlueSoft))
            }
        }

        Spacer(Modifier.height(18.dp))
        Text("PRIVACY & ENGINE", style = MaterialTheme.typography.labelSmall)
        Spacer(Modifier.height(8.dp))
        NavLinkCard("Privacy Dashboard", "${controller.sessionAdsBlocked} blocked • Ephemeral active", IconsaxGlyph.SHIELD_TICK) {
            onNavigate(M1caScreen.PRIVACY_DASHBOARD)
        }
        Spacer(Modifier.height(8.dp))
        NavLinkCard("AdBlock Settings", "${controller.adBlockEngine.builtInCount()}+ Rust rules + persisted custom lists", IconsaxGlyph.CPU) {
            onNavigate(M1caScreen.ADBLOCK_SETTINGS)
        }
        Spacer(Modifier.height(8.dp))
        NavLinkCard("Website Permissions", "JavaScript, Cookies, Pop-ups & Desktop Mode", IconsaxGlyph.LOCK) {
            onNavigate(M1caScreen.WEBSITE_PERMISSIONS)
        }

        Spacer(Modifier.height(16.dp))
        Text("BROWSING & PERSONALIZATION", style = MaterialTheme.typography.labelSmall)
        Spacer(Modifier.height(8.dp))
        NavLinkCard("Default Search Engine", remember(rev) { cfg.searchEngine.displayName } + " (Google + Private)", IconsaxGlyph.SEARCH) {
            showEngineModal = true
        }
        Spacer(Modifier.height(8.dp))
        NavLinkCard("Vibe Mode", "${controller.vibeMode.label} — ${controller.vibeMode.tagline}", IconsaxGlyph.FLASH) {
            showVibeModal = true
        }
        Spacer(Modifier.height(8.dp))
        NavLinkCard("Home Weather City", "${controller.weather.city} (${controller.weather.temperatureC}°C • Open-Meteo)", IconsaxGlyph.CLOUD_SUNNY) {
            showCityModal = true
        }
        Spacer(Modifier.height(8.dp))
        GlassCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)) {
            GlassToggle(
                checked = controller.isDarkMode,
                onCheckedChange = { controller.updateDarkMode(it) },
                title = "Dark Mode",
                subtitle = "Midnight navy & frosted ice glass theme"
            )
            GlassToggle(smartDark, { smartDark = it; cfg.smartWebDarkMode = it; controller.applyPrivacySettings(false) }, title = "Smart Web Dark Mode", subtitle = "Automatically darken bright white sites")
            GlassToggle(bionicDefault, { bionicDefault = it; cfg.bionicReadingEnabled = it; controller.bumpConfigRevision() }, title = "Bionic Reading by Default", subtitle = "Bold word anchors for 2× faster reading")
        }

        Spacer(Modifier.height(16.dp))
        Text("AI & WALKTHROUGH", style = MaterialTheme.typography.labelSmall)
        Spacer(Modifier.height(8.dp))
        NavLinkCard(
            "AI Engine (Optional BYOK)",
            if (remember(rev) { cfg.aiEndpointUrl.isNotBlank() && cfg.aiApiKey.isNotBlank() }) "Connected (${cfg.aiModelName})" else "100% On-Device Rust AI",
            IconsaxGlyph.MAGIC_STAR
        ) { showAiModal = true }
        Spacer(Modifier.height(8.dp))
        NavLinkCard("Replay Onboarding", "View m1ca introduction screens", IconsaxGlyph.EXPLORE) {
            onNavigate(M1caScreen.WELCOME)
        }

        Spacer(Modifier.height(16.dp))
        GlassButton(
            text = "Burn Session & Clear Traces",
            onClick = { controller.shredSession() },
            glyph = IconsaxGlyph.BROOM,
            variant = GlassButtonVariant.Danger,
            modifier = Modifier.fillMaxWidth()
        )
    }

    if (showEngineModal) {
        GlassModal("Default Search Engine", { showEngineModal = false }) {
            SearchEngine.entries.forEach { engine ->
                val active = cfg.searchEngine == engine
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(M1caRadius.sm)).clickable {
                        cfg.searchEngine = engine; controller.bumpConfigRevision(); showEngineModal = false
                    }.padding(vertical = 10.dp, horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(engine.displayName, style = MaterialTheme.typography.titleMedium)
                        Text(engine.tag, style = MaterialTheme.typography.labelSmall)
                    }
                    if (active) IconsaxIcon(IconsaxGlyph.TICK_CIRCLE, 18.dp, M1caColors.Emerald)
                }
            }
        }
    }

    if (showVibeModal) {
        GlassModal("Vibe Mode", { showVibeModal = false }) {
            VibeMode.entries.forEach { mode ->
                val active = controller.vibeMode == mode
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(M1caRadius.sm)).clickable {
                        controller.applyVibeMode(mode); showVibeModal = false
                    }.padding(vertical = 10.dp, horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(mode.label, style = MaterialTheme.typography.titleMedium)
                        Text(mode.tagline, style = MaterialTheme.typography.labelSmall)
                    }
                    if (active) IconsaxIcon(IconsaxGlyph.TICK_CIRCLE, 18.dp, M1caColors.Emerald)
                }
            }
        }
    }

    if (showCityModal) {
        GlassModal("Weather City", { showCityModal = false }, subtitle = "No GPS required.") {
            LiveFeedsEngine.CITY_PRESETS.forEach { preset ->
                val active = preset.name.equals(controller.weather.city, true)
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(M1caRadius.sm)).clickable {
                        controller.setWeatherCity(preset.name); showCityModal = false
                    }.padding(vertical = 9.dp, horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(preset.name, style = MaterialTheme.typography.titleMedium)
                    if (active) IconsaxIcon(IconsaxGlyph.TICK_CIRCLE, 17.dp, M1caColors.Emerald)
                }
            }
        }
    }

    if (showAiModal) {
        var endpoint by remember { mutableStateOf(cfg.aiEndpointUrl) }
        var key by remember { mutableStateOf(cfg.aiApiKey) }
        var model by remember { mutableStateOf(cfg.aiModelName) }

        GlassModal("AI Engine (BYOK Optional)", { showAiModal = false }, subtitle = "Leave blank to stay 100% on-device with Rust.") {
            ModalInputField("Endpoint URL", endpoint, { endpoint = it }, "https://api.openai.com/v1/chat/completions")
            Spacer(Modifier.height(10.dp))
            ModalInputField("API Key", key, { key = it }, "sk-…")
            Spacer(Modifier.height(10.dp))
            ModalInputField("Model", model, { model = it }, "gpt-4o-mini")
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassButton("On-Device", {
                    cfg.aiEndpointUrl = ""; cfg.aiApiKey = ""; controller.bumpConfigRevision(); showAiModal = false
                }, Modifier.weight(1f), variant = GlassButtonVariant.SecondaryGlass)
                GlassButton("Save", {
                    cfg.aiEndpointUrl = endpoint; cfg.aiApiKey = key; cfg.aiModelName = model; controller.bumpConfigRevision(); showAiModal = false
                }, Modifier.weight(1f), variant = GlassButtonVariant.PrimaryWhite)
            }
        }
    }
}

@Composable
private fun SubPageHeader(title: String, subtitle: String, onBack: () -> Unit) {
    Spacer(Modifier.height(16.dp))
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(36.dp).clip(CircleShape).clickable(onClick = onBack), contentAlignment = Alignment.Center) {
            IconsaxIcon(IconsaxGlyph.ARROW_LEFT, 19.dp, M1caColors.TextPrimary)
        }
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
    Spacer(Modifier.height(16.dp))
}

@Composable
private fun NavLinkCard(title: String, subtitle: String, glyph: Char, onClick: () -> Unit) {
    GlassCard(contentPadding = PaddingValues(14.dp), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconsaxIcon(glyph, 19.dp, M1caColors.SkyBlue)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(8.dp))
            IconsaxIcon(IconsaxGlyph.ARROW_RIGHT, 14.dp, M1caColors.TextMuted)
        }
    }
}

@Composable
internal fun ModalInputField(label: String, value: String, onValueChange: (String) -> Unit, placeholder: String) {
    Text(label, style = MaterialTheme.typography.labelSmall)
    Spacer(Modifier.height(4.dp))
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(M1caRadius.sm))
            .background(M1caColors.ElevatedSurface)
            .border(1.dp, M1caColors.GlassBorderStrong, RoundedCornerShape(M1caRadius.sm))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        if (value.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyMedium.copy(color = M1caColors.TextMuted), maxLines = 1, overflow = TextOverflow.Ellipsis)
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = M1caColors.TextPrimary),
            cursorBrush = SolidColor(M1caColors.SkyBlue),
            modifier = Modifier.fillMaxWidth()
        )
    }
}
