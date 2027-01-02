package com.m1ca.browser.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.m1ca.browser.browser.M1caBrowserController
import com.m1ca.browser.design.IconsaxGlyph
import com.m1ca.browser.design.IconsaxIcon
import com.m1ca.browser.design.M1caColors
import com.m1ca.browser.design.M1caLogoBadge
import com.m1ca.browser.design.M1caMotionTokens
import com.m1ca.browser.design.M1caRadius
import com.m1ca.browser.design.M1caSpacing
import com.m1ca.browser.design.SmokedGlassBox
import com.m1ca.browser.design.rememberReducedMotion
import com.m1ca.browser.privacy.SearchEngine
import com.m1ca.browser.ui.components.GlassButton
import com.m1ca.browser.ui.components.GlassButtonVariant
import com.m1ca.browser.ui.components.GlassCapsule
import com.m1ca.browser.ui.components.GlassCard
import com.m1ca.browser.ui.components.GlassToggle
import kotlinx.coroutines.delay

/**
 * Screen 1: Splash — Matte #111214 charcoal with centered m1ca logo.
 */
@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val reducedMotion = rememberReducedMotion()
    var shown by remember { mutableStateOf(reducedMotion) }
    val alpha by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(
            durationMillis = M1caMotionTokens.duration(M1caMotionTokens.DURATION_VERY_SLOW, reducedMotion),
            easing = M1caMotionTokens.EaseSmoothOut
        ),
        label = "splash"
    )

    LaunchedEffect(Unit) {
        shown = true
        delay(1050)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(M1caColors.StudioBackdropBrush),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.alpha(alpha),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            M1caLogoBadge(size = 82.dp, cornerRadius = 22.dp)
            Spacer(Modifier.height(18.dp))
            Text(
                text = "m1ca",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.5.sp
                )
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Rust-fast. Zero ads. AI-native.",
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

/**
 * Screen 2: Welcome — Matches Screen 2 of reference (angled frosted cards behind floating smoked prompt card + white Continue pill).
 */
@Composable
fun WelcomeScreen(onNext: () -> Unit, onSkip: () -> Unit) {
    OnboardingShell(
        step = 0,
        total = 4,
        title = "Browse freely with\nzero ads & trackers",
        onContinue = onNext,
        onSkip = onSkip
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(270.dp),
            contentAlignment = Alignment.Center
        ) {
            // Crisp upright frosted blue-white glass layers behind the floating prompt card
            Box(
                modifier = Modifier
                    .offset(x = 44.dp, y = (-42).dp)
                    .size(width = 140.dp, height = 94.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0x383B82F6))
                    .border(1.dp, Color(0x99FFFFFF), RoundedCornerShape(18.dp))
            )
            Box(
                modifier = Modifier
                    .offset(x = (-44).dp, y = 42.dp)
                    .size(width = 140.dp, height = 94.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0x3360A5FA))
                    .border(1.dp, Color(0x99FFFFFF), RoundedCornerShape(18.dp))
            )

            // Center floating smoked-glass prompt card (matching reference)
            SmokedGlassBox(
                modifier = Modifier.width(265.dp),
                shape = RoundedCornerShape(22.dp),
                surfaceColor = M1caColors.SmokeGlass,
                borderColor = M1caColors.GlassBorderStrong,
                shadowElevation = 22.dp
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Search Google privately, zap page ads, and summarize any article on-device",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = M1caColors.TextPrimary,
                            lineHeight = 20.sp
                        )
                    )
                    Spacer(Modifier.height(18.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(M1caColors.WhiteGlassFill),
                                contentAlignment = Alignment.Center
                            ) {
                                IconsaxIcon(IconsaxGlyph.ADD, 13.dp, M1caColors.TextPrimary)
                            }
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(M1caRadius.capsule))
                                    .background(M1caColors.CanvasDeep.copy(alpha = 0.7f))
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Auto", style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.TextPrimary))
                                Spacer(Modifier.width(3.dp))
                                IconsaxIcon(IconsaxGlyph.ARROW_RIGHT, 10.dp, M1caColors.TextSecondary)
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(M1caColors.PureWhite),
                            contentAlignment = Alignment.Center
                        ) {
                            IconsaxIcon(IconsaxGlyph.ARROW_UP, 14.dp, M1caColors.OnWhite)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Screen 3: Browser & Engines Onboarding — Matches Screen 3 of reference (floating badge cluster + serif pill).
 */
@Composable
fun BrowserOnboardingScreen(onNext: () -> Unit, onSkip: () -> Unit) {
    OnboardingShell(
        step = 1,
        total = 4,
        title = "Everything you need:\nGoogle, Rust core,\nAI & more...",
        onContinue = onNext,
        onSkip = onSkip
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FloatingTileChip("G", Color.White, M1caColors.SkyBlue)
                FloatingTileChip("AI", M1caColors.SkyBlue, Color.White)
                FloatingTileChip("RS", M1caColors.TextPrimary, Color.White)
            }
            Spacer(Modifier.height(10.dp))
            SmokedGlassBox(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                surfaceColor = M1caColors.SmokeGlass,
                borderColor = M1caColors.GlassBorderStrong
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Search Google + summarize with Rust AI.",
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconsaxIcon(IconsaxGlyph.GLOBAL, 15.dp, M1caColors.TextSecondary)
                            Text("Google  >", style = MaterialTheme.typography.labelMedium)
                        }
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(M1caColors.PureWhite),
                            contentAlignment = Alignment.Center
                        ) {
                            IconsaxIcon(IconsaxGlyph.ARROW_UP, 14.dp, M1caColors.OnWhite)
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            SmokedGlassBox(
                shape = RoundedCornerShape(M1caRadius.capsule),
                surfaceColor = M1caColors.SmokeGlassSubtle,
                borderColor = M1caColors.GlassBorder
            ) {
                Text(
                    text = "300+ Rust shield rules",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun FloatingTileChip(label: String, bg: Color, fg: Color) {
    Box(
        modifier = Modifier
            .size(54.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .border(1.dp, M1caColors.GlassBorderStrong, RoundedCornerShape(16.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(label, style = MaterialTheme.typography.titleMedium.copy(color = fg, fontWeight = FontWeight.Bold))
    }
}

/**
 * Screen 4: Unique AI Agent & Split-View Onboarding — Matches Screen 4 of reference (review/status pipeline + sky-blue banner).
 */
@Composable
fun AgentOnboardingScreen(onNext: () -> Unit, onSkip: () -> Unit) {
    OnboardingShell(
        step = 2,
        total = 4,
        title = "Split-View, Element\nZapper & Page X-Ray\nin one tap",
        onContinue = onNext,
        onSkip = onSkip
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            SmokedGlassBox(shape = RoundedCornerShape(M1caRadius.capsule)) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconsaxIcon(IconsaxGlyph.CPU, 14.dp, M1caColors.SkyBlue)
                    Spacer(Modifier.width(8.dp))
                    Text("m1ca Autonomous Agent", style = MaterialTheme.typography.labelMedium.copy(color = M1caColors.TextPrimary))
                }
            }
            SmokedGlassBox(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                surfaceColor = M1caColors.SmokeGlass
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Live Browser Pipeline", style = MaterialTheme.typography.labelMedium.copy(color = M1caColors.TextPrimary))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconsaxIcon(IconsaxGlyph.FLASH, 14.dp, M1caColors.SkyBlue)
                        Spacer(Modifier.width(8.dp))
                        Text("Tap any banner to zap it instantly", style = MaterialTheme.typography.bodyMedium)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconsaxIcon(IconsaxGlyph.TICK_CIRCLE, 14.dp, M1caColors.Emerald)
                        Spacer(Modifier.width(8.dp))
                        Text("Split-View dual browser & Page X-Ray ready", style = MaterialTheme.typography.bodyMedium.copy(color = M1caColors.Emerald))
                    }
                }
            }
            // Crisp sky-blue highlight card matching screen 4
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(M1caColors.SkyBlueFill)
                    .border(1.dp, M1caColors.SkyBlueBorder, RoundedCornerShape(18.dp))
                    .padding(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    M1caLogoBadge(size = 38.dp, cornerRadius = 10.dp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("m1ca Rust Core Ready", style = MaterialTheme.typography.titleMedium)
                        Text("Native speed • Zero bloat • Ephemeral", style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.SkyBlueSoft))
                    }
                }
            }
        }
    }
}

/**
 * Screen 5: Privacy Onboarding — Matches Screen 5 of reference (layered smoked card + emerald sparkline).
 */
@Composable
fun PrivacyOnboardingScreen(onNext: () -> Unit, onSkip: () -> Unit) {
    OnboardingShell(
        step = 3,
        total = 4,
        title = "Private by physics.\nEphemeral by default.",
        onContinue = onNext,
        onSkip = onSkip
    ) {
        SmokedGlassBox(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            surfaceColor = M1caColors.SmokeGlass,
            borderColor = M1caColors.GlassBorderStrong
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        M1caLogoBadge(size = 32.dp, cornerRadius = 9.dp)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("m1ca Shield", style = MaterialTheme.typography.titleMedium)
                            Text("Zero Telemetry • Auto-Wipe", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Text("A+", style = MaterialTheme.typography.titleLarge.copy(color = M1caColors.Emerald))
                }
                Spacer(Modifier.height(16.dp))
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp)
                ) {
                    val pts = listOf(0.85f, 0.72f, 0.78f, 0.45f, 0.56f, 0.28f, 0.35f, 0.14f)
                    val dx = size.width / (pts.size - 1)
                    val stroke = Path()
                    val fill = Path()
                    pts.forEachIndexed { idx, r ->
                        val x = idx * dx
                        val y = size.height * r
                        if (idx == 0) {
                            stroke.moveTo(x, y)
                            fill.moveTo(x, size.height)
                            fill.lineTo(x, y)
                        } else {
                            stroke.lineTo(x, y)
                            fill.lineTo(x, y)
                        }
                    }
                    fill.lineTo(size.width, size.height)
                    fill.close()
                    drawPath(fill, M1caColors.Emerald.copy(alpha = 0.14f))
                    drawPath(stroke, M1caColors.Emerald, style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round))
                    drawCircle(M1caColors.Emerald, 4.dp.toPx(), Offset(size.width, size.height * pts.last()))
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("HTTPS-Only + Anti-FP", style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.Emerald))
                    Text("3P Cookies & WebRTC Blocked", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

/**
 * Screen 6: Get Started — Quick Search Engine (Google / DuckDuckGo / Brave) & Privacy Setup.
 */
@Composable
fun GetStartedScreen(
    controller: M1caBrowserController,
    onLaunch: () -> Unit,
    onBack: () -> Unit
) {
    val rev = controller.configRevision
    val cfg = controller.config
    var engine by remember(rev) { mutableStateOf(cfg.searchEngine) }
    var adBlock by remember(rev) { mutableStateOf(cfg.adBlockEnabled) }
    var httpsOnly by remember(rev) { mutableStateOf(cfg.httpsOnly) }
    var antiFp by remember(rev) { mutableStateOf(cfg.antiFingerprint) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(M1caColors.StudioBackdropBrush)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = M1caSpacing.xl, vertical = M1caSpacing.xl)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconsaxIcon(
                IconsaxGlyph.ARROW_LEFT,
                size = 20.dp,
                modifier = Modifier.clickable(onClick = onBack)
            )
            Spacer(Modifier.width(12.dp))
            Text("Quick Setup", style = MaterialTheme.typography.titleLarge)
        }
        Spacer(Modifier.height(20.dp))
        Text("Choose your search\n& privacy defaults", style = MaterialTheme.typography.displaySmall)
        Spacer(Modifier.height(16.dp))

        GlassCard {
            Text("Default Search Engine", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(SearchEngine.GOOGLE, SearchEngine.DUCKDUCKGO, SearchEngine.BRAVE).forEach { item ->
                    val selected = engine == item
                    GlassCapsule(
                        modifier = Modifier.weight(1f),
                        selected = selected,
                        onClick = {
                            engine = item
                            cfg.searchEngine = item
                            controller.bumpConfigRevision()
                        },
                        contentPadding = PaddingValues(vertical = 9.dp, horizontal = 6.dp)
                    ) {
                        Text(
                            text = item.displayName.substringBefore(" "),
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = if (selected) M1caColors.OnWhite else M1caColors.TextSecondary
                            )
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        GlassCard {
            GlassToggle(
                checked = adBlock,
                onCheckedChange = {
                    adBlock = it
                    cfg.adBlockEnabled = it
                    controller.applyPrivacySettings()
                },
                title = "Rust Ad & Tracker Blocker",
                subtitle = "Blocks 300+ ad & tracking domains before network"
            )
            GlassToggle(
                checked = httpsOnly,
                onCheckedChange = {
                    httpsOnly = it
                    cfg.httpsOnly = it
                    controller.applyPrivacySettings()
                },
                title = "HTTPS-Only Mode",
                subtitle = "Automatically upgrades insecure HTTP connections"
            )
            GlassToggle(
                checked = antiFp,
                onCheckedChange = {
                    antiFp = it
                    cfg.antiFingerprint = it
                    controller.applyPrivacySettings()
                },
                title = "Anti-Fingerprinting & Anti-WebRTC",
                subtitle = "Generic UA, Canvas/WebGL noise & IP protection"
            )
        }

        Spacer(Modifier.height(26.dp))
        GlassButton(
            text = "Start Browsing with m1ca",
            onClick = {
                cfg.onboardingCompleted = true
                onLaunch()
            },
            variant = GlassButtonVariant.PrimaryWhite,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun OnboardingShell(
    step: Int,
    total: Int,
    title: String,
    onContinue: () -> Unit,
    onSkip: () -> Unit,
    visual: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(M1caColors.StudioBackdropBrush)
            .padding(horizontal = M1caSpacing.xl, vertical = M1caSpacing.lg),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(M1caRadius.capsule))
                    .clickable(onClick = onSkip)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Skip", style = MaterialTheme.typography.labelLarge.copy(color = M1caColors.TextSecondary))
                Spacer(Modifier.width(4.dp))
                IconsaxIcon(IconsaxGlyph.ARROW_RIGHT, 13.dp, M1caColors.TextSecondary)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            visual()
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            Text(text = title, style = MaterialTheme.typography.displaySmall)
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(total) { i ->
                    Box(
                        modifier = Modifier
                            .size(if (i == step) 7.dp else 6.dp)
                            .clip(CircleShape)
                            .background(if (i == step) M1caColors.PureWhite else M1caColors.GlassBorderStrong)
                    )
                }
            }
            Spacer(Modifier.height(22.dp))
            GlassButton(
                text = "Continue",
                onClick = onContinue,
                variant = GlassButtonVariant.PrimaryWhite,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}
