package com.obsidian.browser.ui.screens

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.obsidian.browser.browser.ObsidianBrowserController
import com.obsidian.browser.design.FrostedGlassContainer
import com.obsidian.browser.design.ObsidianColors
import com.obsidian.browser.design.ObsidianIcons
import com.obsidian.browser.design.ObsidianRadius
import com.obsidian.browser.design.ObsidianSpacing
import com.obsidian.browser.privacy.SearchEngine
import com.obsidian.browser.ui.components.GlassButton
import com.obsidian.browser.ui.components.GlassButtonVariant
import com.obsidian.browser.ui.components.GlassCapsule
import com.obsidian.browser.ui.components.GlassCard
import com.obsidian.browser.ui.components.GlassToggle
import kotlinx.coroutines.delay

/**
 * Screen 1: Splash
 */
@Composable
fun SplashScreen(onFinished: () -> Unit) {
    var visible by remember { mutableStateOf(false) }
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(550),
        label = "splashAlpha"
    )

    LaunchedEffect(Unit) {
        visible = true
        delay(1100)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianColors.DeepBlack),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.alpha(alpha),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            FrostedGlassContainer(
                modifier = Modifier.size(84.dp),
                shape = RoundedCornerShape(24.dp),
                surfaceColor = ObsidianColors.GlassSurfaceStrong,
                borderColor = ObsidianColors.IceBlueBorder
            ) {
                Icon(
                    imageVector = ObsidianIcons.Shield,
                    contentDescription = "Liquid Obsidian",
                    tint = ObsidianColors.IceBlue,
                    modifier = Modifier
                        .size(40.dp)
                        .align(Alignment.Center)
                )
            }
            Spacer(Modifier.height(22.dp))
            Text(
                text = "LIQUID OBSIDIAN",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    color = ObsidianColors.TextPrimary
                )
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Browse freely. Think smarter.",
                style = MaterialTheme.typography.bodyMedium.copy(color = ObsidianColors.IceBlue)
            )
        }
    }
}

/**
 * Screen 2: Welcome
 */
@Composable
fun WelcomeScreen(
    onNext: () -> Unit,
    onSkip: () -> Unit
) {
    OnboardingFrame(
        stepIndex = 0,
        totalSteps = 5,
        badge = "LIQUID OBSIDIAN",
        icon = ObsidianIcons.Explore,
        title = "Browse freely.\nThink smarter.",
        description = "An ultra-lightweight Android AI browser built on frosted obsidian glass, zero-telemetry privacy, and on-device intelligence.",
        highlights = listOf(
            "Native WebView speed with minimal RAM footprint",
            "Built-in Ad & Tracker Blocker + HTTPS-Only Shield",
            "On-device AI Page Summary, Agent Mode & Research"
        ),
        primaryLabel = "Continue",
        onPrimary = onNext,
        secondaryLabel = "Skip to Home",
        onSecondary = onSkip
    )
}

/**
 * Screen 3: AI Browser Onboarding
 */
@Composable
fun AiBrowserOnboardingScreen(
    onNext: () -> Unit,
    onBack: () -> Unit
) {
    OnboardingFrame(
        stepIndex = 1,
        totalSteps = 5,
        badge = "ULTRA-LIGHT ENGINE",
        icon = ObsidianIcons.Reader,
        title = "Clutter-free web.\nCrystal readability.",
        description = "Balanced glassmorphism stays out of the way so every article, site, and Reader Mode page stays razor sharp.",
        highlights = listOf(
            "Floating capsule navigation with Ice Blue focus states",
            "Instant distraction-free Reader Mode on any article",
            "Multi-tab workspace with live blocked counters"
        ),
        primaryLabel = "Next",
        onPrimary = onNext,
        secondaryLabel = "Back",
        onSecondary = onBack
    )
}

/**
 * Screen 4: AI Agent Onboarding
 */
@Composable
fun AiAgentOnboardingScreen(
    onNext: () -> Unit,
    onBack: () -> Unit
) {
    OnboardingFrame(
        stepIndex = 2,
        totalSteps = 5,
        badge = "INTELLIGENT WORKSPACE",
        icon = ObsidianIcons.Sparkle,
        title = "On-device AI.\nAutonomous Agent.",
        description = "Summarize live web pages, run private multi-source research, and execute browser agent tasks — with zero forced cloud tracking.",
        highlights = listOf(
            "Page Summary extracts key takeaways locally",
            "Agent Mode automates browsing & privacy audits",
            "Optional BYOK API key support in Settings"
        ),
        primaryLabel = "Next",
        onPrimary = onNext,
        secondaryLabel = "Back",
        onSecondary = onBack
    )
}

/**
 * Screen 5: Privacy Onboarding
 */
@Composable
fun PrivacyOnboardingScreen(
    onNext: () -> Unit,
    onBack: () -> Unit
) {
    OnboardingFrame(
        stepIndex = 3,
        totalSteps = 5,
        badge = "ZERO-TELEMETRY SHIELD",
        icon = ObsidianIcons.Shield,
        title = "Private by physics.\nEphemeral by default.",
        description = "300+ ad & tracker domains blocked before touching the network. Cookies, cache, and history self-destruct on exit.",
        highlights = listOf(
            "HTTPS-Only upgrades & URL tracking parameter stripper",
            "Anti-Fingerprinting, generic UA & WebRTC IP leak block",
            "One-tap Burn button + Anti-Screenshot protection"
        ),
        primaryLabel = "Configure",
        onPrimary = onNext,
        secondaryLabel = "Back",
        onSecondary = onBack
    )
}

/**
 * Screen 6: Get Started (interactive privacy & search preset before entering Home)
 */
@Composable
fun GetStartedScreen(
    controller: ObsidianBrowserController,
    onLaunch: () -> Unit,
    onBack: () -> Unit
) {
    val rev = controller.configRevision
    val cfg = controller.config
    var adBlock by remember(rev) { mutableStateOf(cfg.adBlockEnabled) }
    var httpsOnly by remember(rev) { mutableStateOf(cfg.httpsOnly) }
    var antiFp by remember(rev) { mutableStateOf(cfg.antiFingerprint) }
    var antiShot by remember(rev) { mutableStateOf(cfg.antiScreenshot) }
    var engine by remember(rev) { mutableStateOf(cfg.searchEngine) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianColors.DeepBlack)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = ObsidianSpacing.xl, vertical = ObsidianSpacing.xl)
    ) {
        StepDots(current = 4, total = 5)
        Spacer(Modifier.height(24.dp))
        Text(
            text = "GET STARTED",
            style = MaterialTheme.typography.labelMedium.copy(color = ObsidianColors.IceBlue)
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Tune your shield",
            style = MaterialTheme.typography.displaySmall
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "All protections are enabled by default. You can change these anytime in Privacy Dashboard.",
            style = MaterialTheme.typography.bodyMedium
        )
        Spacer(Modifier.height(20.dp))

        GlassCard {
            GlassToggle(
                checked = adBlock,
                onCheckedChange = {
                    adBlock = it
                    cfg.adBlockEnabled = it
                    controller.applyPrivacySettings()
                },
                title = "Ad & Tracker Blocker",
                subtitle = "Block ad networks, analytics & pop-unders"
            )
            GlassToggle(
                checked = httpsOnly,
                onCheckedChange = {
                    httpsOnly = it
                    cfg.httpsOnly = it
                    controller.applyPrivacySettings()
                },
                title = "HTTPS-Only Mode",
                subtitle = "Upgrade insecure connections automatically"
            )
            GlassToggle(
                checked = antiFp,
                onCheckedChange = {
                    antiFp = it
                    cfg.antiFingerprint = it
                    controller.applyPrivacySettings()
                },
                title = "Anti-Fingerprinting & Anti-WebRTC",
                subtitle = "Generic User-Agent, Canvas/WebGL noise & IP shield"
            )
            GlassToggle(
                checked = antiShot,
                onCheckedChange = {
                    antiShot = it
                    cfg.antiScreenshot = it
                    controller.applyPrivacySettings()
                },
                title = "Anti-Screenshot (FLAG_SECURE)",
                subtitle = "Hide preview in Android Recents"
            )
        }

        Spacer(Modifier.height(16.dp))
        GlassCard {
            Text(text = "Private Search Engine", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(SearchEngine.DUCKDUCKGO, SearchEngine.BRAVE, SearchEngine.STARTPAGE).forEach { item ->
                    GlassCapsule(
                        modifier = Modifier.weight(1f),
                        selected = engine == item,
                        onClick = {
                            engine = item
                            cfg.searchEngine = item
                            controller.bumpConfigRevision()
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = item.displayName.substringBefore(" "),
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = if (engine == item) ObsidianColors.IceBlueBright else ObsidianColors.TextSecondary
                            )
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(26.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GlassButton(
                text = "Back",
                onClick = onBack,
                variant = GlassButtonVariant.Secondary,
                modifier = Modifier.weight(1f)
            )
            GlassButton(
                text = "Launch Obsidian",
                onClick = {
                    cfg.onboardingCompleted = true
                    onLaunch()
                },
                icon = ObsidianIcons.Sparkle,
                variant = GlassButtonVariant.Primary,
                modifier = Modifier.weight(1.6f)
            )
        }
    }
}

@Composable
private fun OnboardingFrame(
    stepIndex: Int,
    totalSteps: Int,
    badge: String,
    icon: ImageVector,
    title: String,
    description: String,
    highlights: List<String>,
    primaryLabel: String,
    onPrimary: () -> Unit,
    secondaryLabel: String,
    onSecondary: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianColors.DeepBlack)
            .padding(horizontal = ObsidianSpacing.xl, vertical = ObsidianSpacing.xl),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            StepDots(current = stepIndex, total = totalSteps)
            Spacer(Modifier.height(32.dp))
            FrostedGlassContainer(
                modifier = Modifier.size(64.dp),
                shape = RoundedCornerShape(20.dp),
                surfaceColor = ObsidianColors.IceBlueFill,
                borderColor = ObsidianColors.IceBlueBorder
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = ObsidianColors.IceBlueBright,
                    modifier = Modifier
                        .size(28.dp)
                        .align(Alignment.Center)
                )
            }
            Spacer(Modifier.height(22.dp))
            Text(
                text = badge,
                style = MaterialTheme.typography.labelMedium.copy(color = ObsidianColors.IceBlue)
            )
            Spacer(Modifier.height(8.dp))
            Text(text = title, style = MaterialTheme.typography.displaySmall)
            Spacer(Modifier.height(12.dp))
            Text(text = description, style = MaterialTheme.typography.bodyLarge.copy(color = ObsidianColors.TextSecondary))
            Spacer(Modifier.height(24.dp))

            GlassCard {
                highlights.forEachIndexed { idx, line ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(ObsidianColors.IceBlueFill)
                                .border(1.dp, ObsidianColors.IceBlueBorder, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = ObsidianIcons.Check,
                                contentDescription = null,
                                tint = ObsidianColors.IceBlue,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = line,
                            style = MaterialTheme.typography.bodyMedium.copy(color = ObsidianColors.TextPrimary)
                        )
                    }
                    if (idx != highlights.lastIndex) {
                        Spacer(Modifier.height(12.dp))
                    }
                }
            }
        }

        Column {
            GlassButton(
                text = primaryLabel,
                onClick = onPrimary,
                variant = GlassButtonVariant.Primary,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = secondaryLabel,
                style = MaterialTheme.typography.labelLarge.copy(color = ObsidianColors.TextSecondary),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(ObsidianRadius.capsule))
                    .clickable(onClick = onSecondary)
                    .padding(vertical = 10.dp)
            )
        }
    }
}

@Composable
private fun StepDots(current: Int, total: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(total) { idx ->
            val active = idx == current
            Box(
                modifier = Modifier
                    .width(if (active) 24.dp else 8.dp)
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(if (active) ObsidianColors.IceBlue else ObsidianColors.GlassBorderStrong)
            )
        }
    }
}
