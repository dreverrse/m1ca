package com.obsidian.browser.ui.screens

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
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.obsidian.browser.browser.ObsidianBrowserController
import com.obsidian.browser.design.ObsidianColors
import com.obsidian.browser.design.ObsidianIcons
import com.obsidian.browser.design.ObsidianRadius
import com.obsidian.browser.design.ObsidianSpacing
import com.obsidian.browser.privacy.SearchEngine
import com.obsidian.browser.ui.components.GlassButton
import com.obsidian.browser.ui.components.GlassButtonVariant
import com.obsidian.browser.ui.components.GlassCapsule
import com.obsidian.browser.ui.components.GlassCard
import com.obsidian.browser.ui.components.GlassModal
import com.obsidian.browser.ui.components.GlassToggle
import com.obsidian.browser.ui.components.PrivacyStatusCard
import com.obsidian.browser.ui.navigation.ObsidianScreen

/**
 * Screen 16: Privacy Dashboard
 */
@Composable
fun PrivacyDashboardScreen(
    controller: ObsidianBrowserController,
    onNavigate: (ObsidianScreen) -> Unit,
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
            .background(ObsidianColors.DeepBlack)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = ObsidianSpacing.lg)
            .padding(bottom = ObsidianSpacing.FloatingNavClearance)
    ) {
        ScreenHeader(title = "Privacy Dashboard", subtitle = "Zero telemetry • Ephemeral by default", onBack = onBack)

        PrivacyStatusCard(
            adsBlocked = controller.sessionAdsBlocked,
            trackersStripped = controller.sessionParamsStripped,
            httpsOnly = httpsOnly,
            ephemeralActive = true,
            onClick = {}
        )

        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            GlassCard(modifier = Modifier.weight(1f), contentPadding = PaddingValues(14.dp)) {
                Text("${controller.sessionHttpsUpgrades}", style = MaterialTheme.typography.titleLarge.copy(color = ObsidianColors.IceBlueBright))
                Text("HTTPS Upgrades", style = MaterialTheme.typography.labelSmall)
            }
            GlassCard(modifier = Modifier.weight(1f), contentPadding = PaddingValues(14.dp)) {
                Text("${controller.adBlockEngine.builtInCount()}+", style = MaterialTheme.typography.titleLarge.copy(color = ObsidianColors.IceBlueBright))
                Text("Domain Rules", style = MaterialTheme.typography.labelSmall)
            }
        }

        Spacer(Modifier.height(14.dp))
        GlassCard {
            GlassToggle(
                checked = adBlock,
                onCheckedChange = {
                    adBlock = it
                    cfg.adBlockEnabled = it
                    controller.applyPrivacySettings(reloadActive = true)
                },
                title = "Ad & Tracker Blocker",
                subtitle = "Block ad networks & tracking scripts at network layer"
            )
            GlassToggle(
                checked = httpsOnly,
                onCheckedChange = {
                    httpsOnly = it
                    cfg.httpsOnly = it
                    controller.applyPrivacySettings(reloadActive = true)
                },
                title = "HTTPS-Only Mode",
                subtitle = "Upgrade HTTP requests & block insecure subresources"
            )
            GlassToggle(
                checked = antiFp,
                onCheckedChange = {
                    antiFp = it
                    cfg.antiFingerprint = it
                    controller.applyPrivacySettings(reloadActive = true)
                },
                title = "Anti-Fingerprinting & Anti-WebRTC",
                subtitle = "Generic UA, Canvas/WebGL noise & block IP leaks"
            )
            GlassToggle(
                checked = antiShot,
                onCheckedChange = {
                    antiShot = it
                    cfg.antiScreenshot = it
                    controller.applyPrivacySettings()
                },
                title = "Anti-Screenshot & Hide in Recents",
                subtitle = "Prevents OS screenshots and app switcher previews"
            )
            GlassToggle(
                checked = wipeOnBg,
                onCheckedChange = {
                    wipeOnBg = it
                    cfg.autoWipeOnBackground = it
                    controller.bumpConfigRevision()
                },
                title = "Auto-Wipe on Background",
                subtitle = "Immediately burn session whenever you leave the app"
            )
        }

        Spacer(Modifier.height(14.dp))
        SettingsNavCard("AdBlock Settings", "Custom blocklist, allowlist & cosmetic filters", ObsidianIcons.Shield) {
            onNavigate(ObsidianScreen.ADBLOCK_SETTINGS)
        }
        Spacer(Modifier.height(10.dp))
        SettingsNavCard("Website Permissions", "JavaScript, cookies, pop-ups, autoplay & HTTP exceptions", ObsidianIcons.Lock) {
            onNavigate(ObsidianScreen.WEBSITE_PERMISSIONS)
        }

        Spacer(Modifier.height(16.dp))
        GlassButton(
            text = "Shred Session Now",
            onClick = { confirmBurn = true },
            icon = ObsidianIcons.Burn,
            variant = GlassButtonVariant.Danger,
            modifier = Modifier.fillMaxWidth()
        )
    }

    if (confirmBurn) {
        GlassModal(
            title = "Shred Ephemeral Session?",
            subtitle = "Wipes all tabs, cookies, caches, WebStorage, and session history immediately.",
            onDismiss = { confirmBurn = false }
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassButton("Cancel", { confirmBurn = false }, Modifier.weight(1f), variant = GlassButtonVariant.Secondary)
                GlassButton("Shred", {
                    confirmBurn = false
                    controller.shredSession()
                }, Modifier.weight(1f), icon = ObsidianIcons.Burn, variant = GlassButtonVariant.Danger)
            }
        }
    }
}

/**
 * Screen 17: AdBlock Settings (live custom domain blocking & allowlist)
 */
@Composable
fun AdBlockSettingsScreen(
    controller: ObsidianBrowserController,
    onBack: () -> Unit
) {
    val rev = controller.configRevision
    val cfg = controller.config
    var adBlock by remember(rev) { mutableStateOf(cfg.adBlockEnabled) }
    var cosmetic by remember(rev) { mutableStateOf(cfg.cosmeticFilterEnabled) }
    var sanitizer by remember(rev) { mutableStateOf(cfg.urlSanitizerEnabled) }

    var customInput by remember { mutableStateOf("") }
    var rulesVersion by remember { mutableStateOf(0) }
    val customBlocked = remember(rulesVersion) { controller.adBlockEngine.getCustomBlocked() }
    val customAllowed = remember(rulesVersion) { controller.adBlockEngine.getCustomAllowed() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianColors.DeepBlack)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = ObsidianSpacing.lg)
            .padding(bottom = ObsidianSpacing.FloatingNavClearance)
    ) {
        ScreenHeader(
            title = "AdBlock Settings",
            subtitle = "${controller.adBlockEngine.builtInCount()}+ built-in ad & tracker domains",
            onBack = onBack
        )

        GlassCard {
            GlassToggle(
                checked = adBlock,
                onCheckedChange = {
                    adBlock = it
                    cfg.adBlockEnabled = it
                    controller.applyPrivacySettings(reloadActive = true)
                },
                title = "Network-Level Ad & Tracker Blocking",
                subtitle = "Intercepts ad requests before they hit the network"
            )
            GlassToggle(
                checked = cosmetic,
                onCheckedChange = {
                    cosmetic = it
                    cfg.cosmeticFilterEnabled = it
                    controller.applyPrivacySettings(reloadActive = true)
                },
                title = "Cosmetic Element Hiding",
                subtitle = "Collapses empty ad banners and sticky ad frames"
            )
            GlassToggle(
                checked = sanitizer,
                onCheckedChange = {
                    sanitizer = it
                    cfg.urlSanitizerEnabled = it
                    controller.bumpConfigRevision()
                },
                title = "URL Tracking Parameter Stripper",
                subtitle = "Removes utm_*, fbclid, gclid, ttclid, si & referral tags"
            )
        }

        Spacer(Modifier.height(16.dp))
        GlassCard {
            Text("Custom Domain Rules", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text("Add a domain (e.g. tracker.example.com) to block or allowlist.", style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(10.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(ObsidianRadius.sm))
                    .background(ObsidianColors.DeepBlack.copy(alpha = 0.65f))
                    .border(1.dp, ObsidianColors.GlassBorder, RoundedCornerShape(ObsidianRadius.sm))
                    .padding(horizontal = 12.dp, vertical = 11.dp)
            ) {
                if (customInput.isEmpty()) {
                    Text("Enter domain…", style = MaterialTheme.typography.bodyMedium)
                }
                BasicTextField(
                    value = customInput,
                    onValueChange = { customInput = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = ObsidianColors.TextPrimary),
                    cursorBrush = SolidColor(ObsidianColors.IceBlue),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassButton(
                    text = "Block Domain",
                    onClick = {
                        if (customInput.isNotBlank()) {
                            controller.adBlockEngine.addCustomBlock(customInput)
                            customInput = ""
                            rulesVersion++
                        }
                    },
                    variant = GlassButtonVariant.Danger,
                    modifier = Modifier.weight(1f)
                )
                GlassButton(
                    text = "Allow Domain",
                    onClick = {
                        if (customInput.isNotBlank()) {
                            controller.adBlockEngine.allowDomain(customInput)
                            customInput = ""
                            rulesVersion++
                        }
                    },
                    variant = GlassButtonVariant.Primary,
                    modifier = Modifier.weight(1f)
                )
            }

            if (customBlocked.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                Text("CUSTOM BLOCKED", style = MaterialTheme.typography.labelSmall.copy(color = ObsidianColors.DangerRed))
                Spacer(Modifier.height(6.dp))
                customBlocked.forEach { d ->
                    DomainRuleRow(d) {
                        controller.adBlockEngine.removeCustomBlock(d)
                        rulesVersion++
                    }
                }
            }

            if (customAllowed.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                Text("CUSTOM ALLOWLISTED", style = MaterialTheme.typography.labelSmall.copy(color = ObsidianColors.IceBlue))
                Spacer(Modifier.height(6.dp))
                customAllowed.forEach { d ->
                    DomainRuleRow(d) {
                        controller.adBlockEngine.removeAllowedDomain(d)
                        rulesVersion++
                    }
                }
            }
        }
    }
}

@Composable
private fun DomainRuleRow(domain: String, onRemove: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(domain, style = MaterialTheme.typography.bodyMedium.copy(color = ObsidianColors.TextPrimary))
        Icon(
            ObsidianIcons.Close,
            "Remove",
            tint = ObsidianColors.TextSecondary,
            modifier = Modifier.size(16.dp).clickable(onClick = onRemove)
        )
    }
}

/**
 * Screen 18: Website Permissions
 */
@Composable
fun WebsitePermissionsScreen(
    controller: ObsidianBrowserController,
    onBack: () -> Unit
) {
    val rev = controller.configRevision
    val cfg = controller.config
    var jsEnabled by remember(rev) { mutableStateOf(cfg.javaScriptEnabled) }
    var block3p by remember(rev) { mutableStateOf(cfg.blockThirdPartyCookies) }
    var blockPopups by remember(rev) { mutableStateOf(cfg.blockPopups) }
    var blockAutoplay by remember(rev) { mutableStateOf(cfg.blockAutoplay) }
    var desktopMode by remember(rev) { mutableStateOf(cfg.desktopMode) }
    val httpExceptions = remember(rev) { cfg.sessionAllowedHttpHosts.sorted() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianColors.DeepBlack)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = ObsidianSpacing.lg)
            .padding(bottom = ObsidianSpacing.FloatingNavClearance)
    ) {
        ScreenHeader(
            title = "Website Permissions",
            subtitle = "Strict sandbox defaults for all sites",
            onBack = onBack
        )

        GlassCard {
            GlassToggle(
                checked = jsEnabled,
                onCheckedChange = {
                    jsEnabled = it
                    cfg.javaScriptEnabled = it
                    controller.applyPrivacySettings(reloadActive = true)
                },
                title = "JavaScript Execution",
                subtitle = "Disable for maximum security and ultra-light reading"
            )
            GlassToggle(
                checked = block3p,
                onCheckedChange = {
                    block3p = it
                    cfg.blockThirdPartyCookies = it
                    controller.applyPrivacySettings(reloadActive = true)
                },
                title = "Block Third-Party Cookies",
                subtitle = "Prevents cross-site behavioral tracking"
            )
            GlassToggle(
                checked = blockPopups,
                onCheckedChange = {
                    blockPopups = it
                    cfg.blockPopups = it
                    controller.applyPrivacySettings(reloadActive = true)
                },
                title = "Block Pop-ups & Pop-unders",
                subtitle = "Stops scripts from opening unsolicited windows"
            )
            GlassToggle(
                checked = blockAutoplay,
                onCheckedChange = {
                    blockAutoplay = it
                    cfg.blockAutoplay = it
                    controller.applyPrivacySettings(reloadActive = true)
                },
                title = "Block Media Autoplay",
                subtitle = "Requires explicit user tap before video/audio playback"
            )
            GlassToggle(
                checked = desktopMode,
                onCheckedChange = {
                    desktopMode = it
                    cfg.desktopMode = it
                    controller.applyPrivacySettings(reloadActive = true)
                },
                title = "Desktop Site User-Agent",
                subtitle = "Uses generic Linux Chrome UA across all tabs"
            )
        }

        Spacer(Modifier.height(14.dp))
        GlassCard {
            Text("Hard-Locked OS Protections", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            LockedPermissionRow("Geolocation Access", "Always Denied")
            LockedPermissionRow("Camera & Microphone", "Always Denied")
            LockedPermissionRow("Local File (file://) Access", "Disabled")
            LockedPermissionRow("WebView Telemetry (UMA)", "Opted Out")
            LockedPermissionRow("X-Requested-With Header", "Stripped")
        }

        Spacer(Modifier.height(14.dp))
        GlassCard {
            Text("Session HTTP Exceptions (RAM-Only)", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            if (httpExceptions.isEmpty()) {
                Text("No insecure HTTP hosts approved this session.", style = MaterialTheme.typography.bodyMedium)
            } else {
                httpExceptions.forEach { host ->
                    DomainRuleRow(host) {
                        cfg.sessionAllowedHttpHosts.remove(host)
                        controller.bumpConfigRevision()
                    }
                }
            }
        }
    }
}

@Composable
private fun LockedPermissionRow(label: String, status: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium.copy(color = ObsidianColors.TextPrimary))
        Text(status, style = MaterialTheme.typography.labelMedium.copy(color = ObsidianColors.IceBlue))
    }
}

/**
 * Screen 23: Settings
 */
@Composable
fun SettingsScreen(
    controller: ObsidianBrowserController,
    onNavigate: (ObsidianScreen) -> Unit
) {
    val rev = controller.configRevision
    val cfg = controller.config
    var showEngineModal by remember { mutableStateOf(false) }
    var showAiKeyModal by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianColors.DeepBlack)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = ObsidianSpacing.lg)
            .padding(bottom = ObsidianSpacing.FloatingNavClearance)
    ) {
        Spacer(Modifier.height(22.dp))
        Text("Settings", style = MaterialTheme.typography.headlineMedium)
        Text("Liquid Obsidian v2.0 • Zero telemetry", style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(16.dp))

        // Premium entry banner
        GlassCard(
            highlighted = true,
            onClick = { onNavigate(ObsidianScreen.PREMIUM) }
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(ObsidianColors.IceBlueFill)
                        .border(1.dp, ObsidianColors.IceBlueBorder, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(ObsidianIcons.Crown, null, tint = ObsidianColors.IceBlueBright, modifier = Modifier.size(19.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        if (cfg.premiumPreviewActive) "Liquid Obsidian Pro (Preview Active)" else "Liquid Obsidian Pro",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text("Advanced local AI workflows & custom filter packs", style = MaterialTheme.typography.bodyMedium)
                }
                Icon(ObsidianIcons.Forward, null, tint = ObsidianColors.IceBlue, modifier = Modifier.size(18.dp))
            }
        }

        Spacer(Modifier.height(16.dp))
        Text("PRIVACY & PROTECTION", style = MaterialTheme.typography.labelSmall)
        Spacer(Modifier.height(8.dp))
        SettingsNavCard("Privacy Dashboard", "${controller.sessionAdsBlocked} blocked • Ephemeral active", ObsidianIcons.Shield) {
            onNavigate(ObsidianScreen.PRIVACY_DASHBOARD)
        }
        Spacer(Modifier.height(8.dp))
        SettingsNavCard("AdBlock Settings", "${controller.adBlockEngine.builtInCount()}+ domains + custom rules", ObsidianIcons.Bolt) {
            onNavigate(ObsidianScreen.ADBLOCK_SETTINGS)
        }
        Spacer(Modifier.height(8.dp))
        SettingsNavCard("Website Permissions", "JS, Cookies, Pop-ups, Autoplay & Desktop Mode", ObsidianIcons.Lock) {
            onNavigate(ObsidianScreen.WEBSITE_PERMISSIONS)
        }

        Spacer(Modifier.height(16.dp))
        Text("SEARCH & AI ENGINE", style = MaterialTheme.typography.labelSmall)
        Spacer(Modifier.height(8.dp))
        SettingsNavCard(
            "Default Search Engine",
            remember(rev) { cfg.searchEngine.displayName } + " (Zero tracking)",
            ObsidianIcons.Search
        ) { showEngineModal = true }
        Spacer(Modifier.height(8.dp))
        SettingsNavCard(
            "AI Engine Configuration",
            if (remember(rev) { cfg.aiEndpointUrl.isNotBlank() && cfg.aiApiKey.isNotBlank() }) {
                "BYOK Connected (${cfg.aiModelName})"
            } else {
                "100% On-Device Private Engine (Optional BYOK)"
            },
            ObsidianIcons.Sparkle
        ) { showAiKeyModal = true }

        Spacer(Modifier.height(16.dp))
        Text("EXPERIENCE", style = MaterialTheme.typography.labelSmall)
        Spacer(Modifier.height(8.dp))
        SettingsNavCard("Replay Onboarding Tour", "View Welcome & Liquid Obsidian walkthrough", ObsidianIcons.Explore) {
            onNavigate(ObsidianScreen.WELCOME)
        }
        Spacer(Modifier.height(12.dp))
        GlassButton(
            text = "Burn Session & Clear All Traces",
            onClick = { controller.shredSession() },
            icon = ObsidianIcons.Burn,
            variant = GlassButtonVariant.Danger,
            modifier = Modifier.fillMaxWidth()
        )
    }

    if (showEngineModal) {
        GlassModal(
            title = "Private Search Engine",
            subtitle = "Choose your zero-tracking default search provider.",
            onDismiss = { showEngineModal = false }
        ) {
            SearchEngine.entries.forEach { engine ->
                val selected = cfg.searchEngine == engine
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(ObsidianRadius.sm))
                        .clickable {
                            cfg.searchEngine = engine
                            controller.bumpConfigRevision()
                            showEngineModal = false
                        }
                        .padding(vertical = 11.dp, horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        engine.displayName,
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = if (selected) ObsidianColors.IceBlueBright else ObsidianColors.TextPrimary
                        )
                    )
                    if (selected) {
                        Icon(ObsidianIcons.Check, null, tint = ObsidianColors.IceBlue, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }

    if (showAiKeyModal) {
        var endpoint by remember { mutableStateOf(cfg.aiEndpointUrl) }
        var apiKey by remember { mutableStateOf(cfg.aiApiKey) }
        var model by remember { mutableStateOf(cfg.aiModelName) }

        GlassModal(
            title = "AI Engine (BYOK Optional)",
            subtitle = "Leave blank to stay 100% offline/on-device. Or provide your own HTTPS OpenAI-compatible chat/completions URL.",
            onDismiss = { showAiKeyModal = false }
        ) {
            ModalTextField("HTTPS Endpoint URL", endpoint, { endpoint = it }, "https://api.openai.com/v1/chat/completions")
            Spacer(Modifier.height(10.dp))
            ModalTextField("API Key (stored locally)", apiKey, { apiKey = it }, "sk-…")
            Spacer(Modifier.height(10.dp))
            ModalTextField("Model Name", model, { model = it }, "gpt-4o-mini")
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassButton(
                    "Use On-Device",
                    {
                        cfg.aiEndpointUrl = ""
                        cfg.aiApiKey = ""
                        controller.bumpConfigRevision()
                        showAiKeyModal = false
                    },
                    Modifier.weight(1f),
                    variant = GlassButtonVariant.Secondary
                )
                GlassButton(
                    "Save",
                    {
                        cfg.aiEndpointUrl = endpoint
                        cfg.aiApiKey = apiKey
                        cfg.aiModelName = model
                        controller.bumpConfigRevision()
                        showAiKeyModal = false
                    },
                    Modifier.weight(1f),
                    variant = GlassButtonVariant.Primary
                )
            }
        }
    }
}

@Composable
private fun ModalTextField(label: String, value: String, onValueChange: (String) -> Unit, placeholder: String) {
    Text(label, style = MaterialTheme.typography.labelSmall)
    Spacer(Modifier.height(4.dp))
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(ObsidianRadius.sm))
            .background(ObsidianColors.DeepBlack.copy(alpha = 0.7f))
            .border(1.dp, ObsidianColors.GlassBorder, RoundedCornerShape(ObsidianRadius.sm))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        if (value.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyMedium)
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = ObsidianColors.TextPrimary),
            cursorBrush = SolidColor(ObsidianColors.IceBlue),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/**
 * Screen 24: Premium
 */
@Composable
fun PremiumScreen(
    controller: ObsidianBrowserController,
    onBack: () -> Unit
) {
    val rev = controller.configRevision
    var proActive by remember(rev) { mutableStateOf(controller.config.premiumPreviewActive) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianColors.DeepBlack)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = ObsidianSpacing.lg)
            .padding(bottom = ObsidianSpacing.FloatingNavClearance)
    ) {
        ScreenHeader(
            title = "Liquid Obsidian Pro",
            subtitle = "Privacy is never paywalled — Pro funds independent development",
            onBack = onBack
        )

        GlassCard {
            Text("CORE EDITION • FREE FOREVER", style = MaterialTheme.typography.labelSmall.copy(color = ObsidianColors.SafeEmerald))
            Spacer(Modifier.height(8.dp))
            listOf(
                "Full Ad & Tracker Blocker (300+ domains + custom rules)",
                "HTTPS-Only, Anti-Fingerprinting, Anti-WebRTC & Ephemeral Wipe",
                "Unlimited Multi-Tab, Local Bookmarks, Find in Page & Reader Mode",
                "On-Device AI Chat, Page Summary, Agent Mode & Research Mode"
            ).forEach { feat ->
                Text("✓ $feat", style = MaterialTheme.typography.bodyMedium.copy(color = ObsidianColors.TextPrimary))
                Spacer(Modifier.height(6.dp))
            }
        }

        Spacer(Modifier.height(14.dp))

        GlassCard(highlighted = true) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(ObsidianIcons.Crown, null, tint = ObsidianColors.IceBlue, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("OBSIDIAN PRO", style = MaterialTheme.typography.titleLarge)
                }
                GlassCapsule(selected = proActive, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                    Text(
                        if (proActive) "ACTIVE" else "LOCAL PREVIEW",
                        style = MaterialTheme.typography.labelSmall.copy(color = ObsidianColors.IceBlueBright)
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            listOf(
                "Custom BYOK Multi-Provider LLM Profiles",
                "Extended Multi-Step Agent Playbooks & Research Templates",
                "Zero-account, zero-telemetry supporter license",
                "Early access to next-gen Liquid Obsidian glass themes"
            ).forEach { feat ->
                Text("• $feat", style = MaterialTheme.typography.bodyMedium.copy(color = ObsidianColors.TextPrimary))
                Spacer(Modifier.height(6.dp))
            }
            Spacer(Modifier.height(14.dp))
            GlassButton(
                text = if (proActive) "Pro Preview Enabled" else "Enable Local Pro Preview (Free)",
                onClick = {
                    proActive = !proActive
                    controller.config.premiumPreviewActive = proActive
                    controller.bumpConfigRevision()
                },
                icon = if (proActive) ObsidianIcons.Check else ObsidianIcons.Crown,
                variant = if (proActive) GlassButtonVariant.Secondary else GlassButtonVariant.Primary,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun ScreenHeader(title: String, subtitle: String, onBack: () -> Unit) {
    Spacer(Modifier.height(18.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center
        ) {
            Icon(ObsidianIcons.Back, "Back", tint = ObsidianColors.TextPrimary, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(8.dp))
        Column {
            Text(title, style = MaterialTheme.typography.headlineMedium)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium)
        }
    }
    Spacer(Modifier.height(16.dp))
}

@Composable
private fun SettingsNavCard(title: String, subtitle: String, icon: ImageVector, onClick: () -> Unit) {
    GlassCard(
        contentPadding = PaddingValues(14.dp),
        onClick = onClick
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = ObsidianColors.IceBlue, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium)
            }
            Icon(ObsidianIcons.Forward, null, tint = ObsidianColors.TextMuted, modifier = Modifier.size(16.dp))
        }
    }
}
