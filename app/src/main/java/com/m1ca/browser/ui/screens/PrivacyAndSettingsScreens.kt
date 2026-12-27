package com.m1ca.browser.ui.screens

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.autofill.AutofillManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.m1ca.browser.ai.AiProvider
import com.m1ca.browser.ai.M1caAiEngine
import com.m1ca.browser.browser.M1caBrowserController
import com.m1ca.browser.data.LiveFeedsEngine
import com.m1ca.browser.design.AppLanguage
import com.m1ca.browser.design.IconsaxGlyph
import com.m1ca.browser.design.IconsaxIcon
import com.m1ca.browser.design.JetBrainsMonoFamily
import com.m1ca.browser.design.M1caColors
import com.m1ca.browser.design.M1caRadius
import com.m1ca.browser.design.M1caSpacing
import com.m1ca.browser.design.M1caStrings
import com.m1ca.browser.design.SearchEngineBadge
import com.m1ca.browser.design.tr
import com.m1ca.browser.nativecore.M1caRustCore
import com.m1ca.browser.privacy.AdBlockEngine
import com.m1ca.browser.privacy.AuditLog
import com.m1ca.browser.privacy.ContainerStore
import com.m1ca.browser.privacy.CredentialStore
import com.m1ca.browser.privacy.PageDryRun
import com.m1ca.browser.privacy.RequestGate
import com.m1ca.browser.privacy.SearchEngine
import com.m1ca.browser.privacy.SitePermissions
import com.m1ca.browser.ui.components.GlassButton
import com.m1ca.browser.ui.components.GlassButtonVariant
import com.m1ca.browser.ui.components.GlassCapsule
import com.m1ca.browser.ui.components.GlassCard
import com.m1ca.browser.ui.components.GlassModal
import com.m1ca.browser.ui.components.GlassToggle
import com.m1ca.browser.ui.components.PrivacyStatusCard
import com.m1ca.browser.ui.navigation.M1caScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun PrivacyDashboardScreen(
    controller: M1caBrowserController,
    onNavigate: (M1caScreen) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val rev = controller.configRevision
    val cfg = controller.config
    var adBlock by remember(rev) { mutableStateOf(cfg.adBlockEnabled) }
    var httpsOnly by remember(rev) { mutableStateOf(cfg.httpsOnly) }
    var antiFp by remember(rev) { mutableStateOf(cfg.antiFingerprint) }
    var antiShot by remember(rev) { mutableStateOf(cfg.antiScreenshot) }
    var wipeOnBg by remember(rev) { mutableStateOf(cfg.autoWipeOnBackground) }
    var strictChecksum by remember(rev) { mutableStateOf(cfg.requireDownloadChecksum) }
    var dohActive by remember { mutableStateOf(controller.isDohDnsActive()) }
    var tunnelActive by remember { mutableStateOf(controller.isTunnelActive()) }
    var idleMinutes by remember(rev) { mutableIntStateOf(cfg.idleWipeMinutes) }
    var showAuditModal by remember { mutableStateOf(false) }
    var showReportModal by remember { mutableStateOf(false) }
    var confirmBurn by remember { mutableStateOf(false) }
    var dryRunInput by remember { mutableStateOf("") }
    var isDryRunning by remember { mutableStateOf(false) }
    var dryRunReport by remember { mutableStateOf<PageDryRun.Report?>(null) }
    val chainCheck = remember(rev, controller.sessionAdsBlocked) { AuditLog.verifyChain() }

    fun syncDohStateSoon() {
        scope.launch {
            repeat(5) {
                delay(220)
                dohActive = controller.isDohDnsActive()
                tunnelActive = controller.isTunnelActive()
            }
        }
    }

    val vpnConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            controller.startDohDns()
            dohActive = true
            syncDohStateSoon()
        } else {
            dohActive = controller.isDohDnsActive()
        }
    }

    val tunnelConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            controller.startTunnel()
            tunnelActive = true
            syncDohStateSoon()
        } else {
            tunnelActive = controller.isTunnelActive()
        }
    }

    LaunchedEffect(Unit) {
        dohActive = controller.isDohDnsActive()
        tunnelActive = controller.isTunnelActive()
    }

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
            GlassToggle(
                checked = dohActive,
                onCheckedChange = { wantOn ->
                    if (wantOn) {
                        val consent = controller.dohDnsConsentIntent()
                        if (consent != null) {
                            vpnConsentLauncher.launch(consent)
                        } else {
                            controller.startDohDns()
                            dohActive = true
                            syncDohStateSoon()
                        }
                    } else {
                        controller.stopDohDns()
                        dohActive = false
                        syncDohStateSoon()
                    }
                },
                title = tr("Terowongan DoH DNS Bawaan", "Built-in DoH DNS Tunnel"),
                subtitle = if (dohActive) tr("Aktif • dns.google / Cloudflare (khusus m1ca)", "Active • dns.google / Cloudflare (m1ca only)") else tr("DNS terenkripsi untuk lewati blokir DNS ISP", "Encrypted DNS-only VPN to bypass ISP blocks")
            )
            GlassToggle(
                checked = tunnelActive,
                onCheckedChange = { wantOn ->
                    if (wantOn) {
                        val consent = controller.tunnelConsentIntent()
                        if (consent != null) {
                            tunnelConsentLauncher.launch(consent)
                        } else {
                            controller.startTunnel()
                            tunnelActive = true
                            syncDohStateSoon()
                        }
                    } else {
                        controller.stopTunnel()
                        tunnelActive = false
                        syncDohStateSoon()
                    }
                },
                title = tr("VPN Penjaga Slot (DoH + Observer)", "Full Tunnel Slot Guard"),
                subtitle = if (tunnelActive) tr("Aktif • menahan slot VPN + DoH DNS", "Active • holding VPN slot + DoH DNS") else tr("Menahan slot VPN & memantau koneksi (bukan proxy keluar)", "Holds VPN slot & observes connections (not an exit proxy)")
            )
            GlassToggle(adBlock, { adBlock = it; cfg.adBlockEnabled = it; controller.applyPrivacySettings(true) }, title = "Ad & Tracker Blocker", subtitle = "Rust-accelerated network blocker")
            GlassToggle(httpsOnly, { httpsOnly = it; cfg.httpsOnly = it; controller.applyPrivacySettings(true) }, title = "HTTPS-Only Mode", subtitle = "Upgrade HTTP & block insecure subresources")
            GlassToggle(antiFp, { antiFp = it; cfg.antiFingerprint = it; controller.applyPrivacySettings(true) }, title = "Anti-Fingerprinting & Anti-WebRTC", subtitle = "Reduced UA, Canvas/WebGL noise & IP shield")
            GlassToggle(antiShot, { antiShot = it; cfg.antiScreenshot = it; controller.applyPrivacySettings() }, title = "Anti-Screenshot (FLAG_SECURE)", subtitle = "Hide app preview in Android Recents")
            GlassToggle(
                checked = wipeOnBg,
                onCheckedChange = { wipeOnBg = it; cfg.autoWipeOnBackground = it; controller.bumpConfigRevision() },
                title = "Auto-Wipe on Background",
                subtitle = if (wipeOnBg) "Wipes logins & tabs whenever you switch apps" else "Off — Google logins & open tabs stay saved"
            )
            GlassToggle(strictChecksum, { strictChecksum = it; cfg.requireDownloadChecksum = it; controller.bumpConfigRevision() }, title = "Require Download Checksum", subtitle = "Only keep downloads with verified SHA-256")
        }

        Spacer(Modifier.height(12.dp))
        GlassCard {
            Text("IDLE SANDBOX WIPE", style = MaterialTheme.typography.labelSmall)
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(0 to "Off", 5 to "5m", 15 to "15m", 30 to "30m", 60 to "60m").forEach { (mins, label) ->
                    val active = idleMinutes == mins
                    GlassCapsule(
                        selected = active,
                        onClick = {
                            idleMinutes = mins
                            cfg.idleWipeMinutes = mins
                            controller.armIdleWipe()
                            controller.bumpConfigRevision()
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(label, style = MaterialTheme.typography.labelSmall.copy(color = if (active) M1caColors.OnWhite else M1caColors.TextPrimary))
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        // Pre-Flight Page Dry Run Card (Preview what a URL would load BEFORE opening it)
        GlassCard {
            Text("PRE-FLIGHT PAGE DRY RUN", style = MaterialTheme.typography.labelSmall)
            Spacer(Modifier.height(4.dp))
            Text("Preview trackers, upgrades & gate decisions before opening any HTTPS URL.", style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(10.dp))
            ModalInputField("HTTPS URL to Preview", dryRunInput, { dryRunInput = it }, "https://example.com")
            Spacer(Modifier.height(10.dp))
            GlassButton(
                text = if (isDryRunning) "Scanning…" else "Run Dry-Run Preview",
                onClick = {
                    val raw = dryRunInput.trim()
                    if (raw.isNotEmpty() && !isDryRunning) {
                        val target = if (raw.startsWith("http://", true) || raw.startsWith("https://", true)) raw else "https://$raw"
                        isDryRunning = true
                        controller.dryRunUrl(target) { rep ->
                            dryRunReport = rep
                            isDryRunning = false
                        }
                    }
                },
                enabled = dryRunInput.isNotBlank() && !isDryRunning,
                glyph = IconsaxGlyph.RADAR,
                variant = GlassButtonVariant.PrimaryWhite,
                modifier = Modifier.fillMaxWidth()
            )
            val rep = dryRunReport
            if (rep != null) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = rep.summary(),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = JetBrainsMonoFamily,
                        color = if (rep.error.isNotEmpty()) M1caColors.Danger else M1caColors.SkyBlue
                    )
                )
                if (rep.blockedHosts.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    rep.blockedHosts.take(6).forEach { host ->
                        val rule = controller.adBlockEngine.ruleFor(host)
                        Text(
                            text = "• $host" + if (rule.isNotBlank()) " ($rule)" else "",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        // Hash-Chained Session Receipt Card
        val chainLabel = when {
            !chainCheck.valid -> "Chain mismatch at #${chainCheck.brokenAt}"
            chainCheck.truncatedAtHead -> "SHA-256 Verified (${chainCheck.entries} entries • oldest rotated)"
            else -> "SHA-256 Verified (${chainCheck.entries} entries)"
        }
        NavLinkCard(tr("Bukti Sesi (Audit Chain)", "Session Receipt"), chainLabel, IconsaxGlyph.DOCUMENT_TEXT) {
            showAuditModal = true
        }
        Spacer(Modifier.height(8.dp))
        NavLinkCard(
            tr("Ekspor Laporan Privasi", "Export Privacy Report"),
            tr("Ringkasan pelacak, keputusan gate & rantai SHA-256", "Per-page tracker, gate & SHA-256 summary"),
            IconsaxGlyph.SHARE
        ) {
            showReportModal = true
        }
        Spacer(Modifier.height(8.dp))
        NavLinkCard(tr("Pengaturan AdBlock", "AdBlock Settings"), tr("Aturan domain kustom + filter kosmetik", "Persisted custom block/allow domains + cosmetic filter"), IconsaxGlyph.SHIELD_TICK) {
            onNavigate(M1caScreen.ADBLOCK_SETTINGS)
        }
        Spacer(Modifier.height(8.dp))
        NavLinkCard(tr("Izin Situs", "Website Permissions"), tr("Kamera, mikrofon, lokasi, JS & cookie", "Camera, mic, location, JavaScript & cookies"), IconsaxGlyph.LOCK) {
            onNavigate(M1caScreen.WEBSITE_PERMISSIONS)
        }
        Spacer(Modifier.height(8.dp))
        NavLinkCard("Live Page X-Ray", tr("Inspeksi DOM, CDP DevTools & peta 3rd-party", "Inspect DOM, CDP DevTools & 3rd-party map"), IconsaxGlyph.RADAR) {
            controller.refreshPageSnapshot()
            onNavigate(M1caScreen.PAGE_XRAY)
        }

        Spacer(Modifier.height(16.dp))
        GlassButton(
            text = tr("Hapus Sesi Sekarang", "Shred Session Now"),
            onClick = { confirmBurn = true },
            glyph = IconsaxGlyph.BROOM,
            variant = GlassButtonVariant.Danger,
            modifier = Modifier.fillMaxWidth()
        )
    }

    if (showReportModal) {
        val reportText = remember { controller.buildPrivacyReport() }
        GlassModal(
            title = tr("Laporan Privasi m1ca", "m1ca Privacy Report"),
            subtitle = tr("Ringkasan keputusan RequestGate & pelacak halaman aktif.", "Per-page RequestGate decisions, 3rd-party map & audit chain."),
            onDismiss = { showReportModal = false }
        ) {
            Text(
                text = reportText.take(2600),
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily, color = M1caColors.TextPrimary)
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassButton(tr("Salin", "Copy"), {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("m1ca privacy report", reportText))
                    showReportModal = false
                }, Modifier.weight(1f), glyph = IconsaxGlyph.COPY, variant = GlassButtonVariant.SecondaryGlass)
                GlassButton(tr("Bagikan", "Share"), {
                    runCatching {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "m1ca Privacy Report")
                            putExtra(Intent.EXTRA_TEXT, reportText)
                        }
                        context.startActivity(Intent.createChooser(send, tr("Bagikan Laporan Privasi", "Share Privacy Report")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                    showReportModal = false
                }, Modifier.weight(1f), glyph = IconsaxGlyph.SHARE, variant = GlassButtonVariant.PrimaryWhite)
            }
        }
    }

    if (showAuditModal) {
        val receiptText = remember { controller.sessionReceipt() }
        val verified = remember { controller.auditChainVerified() }
        GlassModal(
            title = if (verified) "Session Receipt (Verified)" else "Session Receipt",
            onDismiss = { showAuditModal = false },
            subtitle = "SHA-256 hash-chained RAM-only audit trail of every RequestGate decision."
        ) {
            Text(
                text = receiptText.take(2600),
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily, color = M1caColors.TextPrimary)
            )
            Spacer(Modifier.height(12.dp))
            GlassButton("Copy Full Receipt", {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("m1ca session receipt", receiptText))
                showAuditModal = false
            }, Modifier.fillMaxWidth(), glyph = IconsaxGlyph.COPY, variant = GlassButtonVariant.PrimaryWhite)
        }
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconsaxIcon(IconsaxGlyph.SHIELD_TICK, 17.dp, M1caColors.Emerald)
                Spacer(Modifier.width(8.dp))
                Text("Streaming Ad Shield", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Active automatically on video sites with zero extra setup:",
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "• YouTube: strips adPlacements & playerAds from player responses, auto-clicks skip, and fast-forwards residual ad breaks.",
                style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.TextPrimary)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "• Vidio, Vimeo, Dailymotion, Rumble & HLS players: filters ad segments in .m3u8 manifests and clicks skip controls.",
                style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.TextPrimary)
            )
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
    var permTick by remember { mutableIntStateOf(0) }
    val httpHosts = remember(rev) { cfg.sessionAllowedHttpHosts.sorted() }
    val activeHost = controller.activeTab?.takeIf { !it.isHome }?.currentHost.orEmpty().removePrefix("www.")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(M1caColors.StudioBackdropBrush)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = M1caSpacing.lg)
            .padding(bottom = 28.dp)
    ) {
        SubPageHeader("Website Permissions", "Per-site camera, mic, location & sandbox defaults", onBack)

        if (activeHost.isNotBlank()) {
            GlassCard(highlighted = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("CURRENT SITE PERMISSIONS", style = MaterialTheme.typography.labelSmall)
                        Text(activeHost, style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    GlassCapsule(
                        selected = false,
                        onClick = {
                            controller.resetSitePermissions(activeHost)
                            permTick++
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text("Reset", style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.Danger))
                    }
                }
                Spacer(Modifier.height(10.dp))
                listOf(
                    SitePermissions.Resource.CAMERA to "Camera",
                    SitePermissions.Resource.MICROPHONE to "Microphone",
                    SitePermissions.Resource.LOCATION to "Location"
                ).forEach { (res, label) ->
                    val state = remember(activeHost, permTick) { controller.sitePermission(activeHost, res) }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(label, style = MaterialTheme.typography.bodyMedium.copy(color = M1caColors.TextPrimary))
                            Text(
                                text = when (state) {
                                    SitePermissions.State.ALLOW -> "Allowed"
                                    SitePermissions.State.DENY -> "Denied"
                                    SitePermissions.State.ASK -> "Ask each time"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = when (state) {
                                        SitePermissions.State.ALLOW -> M1caColors.Emerald
                                        SitePermissions.State.DENY -> M1caColors.Danger
                                        SitePermissions.State.ASK -> M1caColors.TextMuted
                                    }
                                )
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            GlassCapsule(
                                selected = state == SitePermissions.State.ALLOW,
                                onClick = { controller.setSitePermission(activeHost, res, true); permTick++ },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text("Allow", style = MaterialTheme.typography.labelSmall.copy(color = if (state == SitePermissions.State.ALLOW) M1caColors.OnWhite else M1caColors.TextPrimary))
                            }
                            GlassCapsule(
                                selected = state == SitePermissions.State.DENY,
                                onClick = { controller.setSitePermission(activeHost, res, false); permTick++ },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text("Deny", style = MaterialTheme.typography.labelSmall.copy(color = if (state == SitePermissions.State.DENY) M1caColors.OnWhite else M1caColors.Danger))
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }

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
            LockedRow("Camera, Mic & Location", "Per-Site Prompt")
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
 * Clean Solid iPhone Settings Screen — neatly grouped iOS sections, zero clutter,
 * full Bahasa Indonesia / English switcher, Ask-style AI controls, Containers, Boosts, DoH DNS & Saved Logins.
 */
@Composable
fun SettingsScreen(
    controller: M1caBrowserController,
    onNavigate: (M1caScreen) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val rev = controller.configRevision
    val cfg = controller.config
    val activeProvider = remember(rev) { AiProvider.fromName(cfg.aiProvider) }
    val uiPrefs = remember(context) { context.getSharedPreferences("m1ca_ui_prefs", Context.MODE_PRIVATE) }
    var customDnsName by remember { mutableStateOf(uiPrefs.getString("custom_dns_name", "System Default") ?: "System Default") }
    var customDnsHost by remember { mutableStateOf(uiPrefs.getString("custom_dns_host", "") ?: "") }
    var dohActive by remember { mutableStateOf(controller.isDohDnsActive()) }
    var showEngineModal by remember { mutableStateOf(false) }
    var showThreadsModal by remember { mutableStateOf(false) }
    var showCityModal by remember { mutableStateOf(false) }
    var showAiModal by remember { mutableStateOf(false) }
    var showAiMemoryModal by remember { mutableStateOf(false) }
    var showReadingModal by remember { mutableStateOf(false) }
    var showBoostsModal by remember { mutableStateOf(false) }
    var showContainersModal by remember { mutableStateOf(false) }
    var showDnsModal by remember { mutableStateOf(false) }
    var showLoginsModal by remember { mutableStateOf(false) }
    var loginsTick by remember { mutableIntStateOf(0) }
    var containerTick by remember { mutableIntStateOf(0) }
    val savedLogins = remember(loginsTick, showLoginsModal) { CredentialStore.all(context) }
    val containers = remember(containerTick, showContainersModal) { controller.containers() }
    val boostsCount = controller.boostStore.boosts.size
    var systemAutofillActive by remember {
        mutableStateOf(
            runCatching { context.getSystemService(AutofillManager::class.java)?.hasEnabledAutofillServices() == true }
                .getOrDefault(false)
        )
    }
    var smartDark by remember(rev) { mutableStateOf(cfg.smartWebDarkMode) }
    var bionicDefault by remember(rev) { mutableStateOf(cfg.bionicReadingEnabled) }

    val autofillSettingsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        systemAutofillActive = runCatching {
            context.getSystemService(AutofillManager::class.java)?.hasEnabledAutofillServices() == true
        }.getOrDefault(false)
    }

    fun syncSettingsDohSoon() {
        scope.launch {
            repeat(5) {
                delay(220)
                dohActive = controller.isDohDnsActive()
            }
        }
    }

    val settingsVpnLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            controller.startDohDns()
            dohActive = true
            syncSettingsDohSoon()
        } else {
            dohActive = controller.isDohDnsActive()
        }
    }

    LaunchedEffect(Unit) {
        dohActive = controller.isDohDnsActive()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(M1caColors.Canvas)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = M1caSpacing.lg)
            .padding(bottom = M1caSpacing.FloatingNavClearance)
    ) {
        Spacer(Modifier.height(18.dp))
        Text(tr("Pengaturan", "Settings"), style = MaterialTheme.typography.displaySmall)

        // SECTION 1: UMUM & TAMPILAN
        Spacer(Modifier.height(18.dp))
        Text(tr("UMUM & TAMPILAN", "GENERAL & APPEARANCE"), style = MaterialTheme.typography.labelSmall)
        Spacer(Modifier.height(8.dp))
        GlassCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)) {
            // Instant 1-tap Bahasa Indonesia / English Switcher Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(M1caColors.SkyBlueFill),
                    contentAlignment = Alignment.Center
                ) {
                    IconsaxIcon(IconsaxGlyph.GLOBAL, 16.dp, M1caColors.SkyBlue)
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(tr("Bahasa", "Language"), style = MaterialTheme.typography.titleMedium, maxLines = 1)
                    Text(M1caStrings.language.displayName, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AppLanguage.entries.forEach { lang ->
                        val active = M1caStrings.language == lang
                        GlassCapsule(
                            selected = active,
                            onClick = { M1caStrings.setLanguage(context, lang) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                lang.shortLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = if (active) M1caColors.OnWhite else M1caColors.TextPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                        }
                    }
                }
            }
            IosDivider()
            GlassToggle(
                checked = controller.isDarkMode,
                onCheckedChange = { controller.updateDarkMode(it) },
                title = tr("Mode Gelap", "Dark Mode"),
                subtitle = tr("Layar hitam OLED & permukaan iOS gelap", "Pure OLED black & dark surfaces")
            )
            IosDivider()
            IosGroupRow(
                title = tr("Tema AI", "AI Themes"),
                subtitle = controller.activeAiTheme?.let { "${tr("Aktif", "Active")}: ${it.name}" } ?: tr("Buat, ganti, atau reset tema AI", "Generate, switch, or reset AI themes"),
                glyph = IconsaxGlyph.BRUSH,
                iconTint = M1caColors.SkyBlue
            ) {
                onNavigate(M1caScreen.AI_THEME_STUDIO)
            }
        }

        // SECTION 2: BROWSER
        Spacer(Modifier.height(16.dp))
        Text("BROWSER", style = MaterialTheme.typography.labelSmall)
        Spacer(Modifier.height(8.dp))
        GlassCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 2.dp)) {
            IosGroupRow(
                title = tr("Mesin Pencari", "Search Engine"),
                subtitle = remember(rev) { cfg.searchEngine.displayName },
                glyph = IconsaxGlyph.SEARCH,
                iconTint = M1caColors.SkyBlue
            ) { showEngineModal = true }
            IosDivider()
            IosGroupRow(
                title = tr("Pengunduh Turbo", "Turbo Downloader"),
                subtitle = "${remember(rev) { cfg.downloadThreads }}× ${tr("koneksi paralel", "parallel threads")}",
                glyph = IconsaxGlyph.DOWNLOAD,
                iconTint = M1caColors.SkyBlue
            ) { showThreadsModal = true }
            IosDivider()
            IosGroupRow(
                title = tr("Lokasi Cuaca", "Weather Location"),
                subtitle = "${controller.weather.city} • ${controller.weather.temperatureC}°C",
                glyph = IconsaxGlyph.CLOUD_SUNNY,
                iconTint = M1caColors.Amber
            ) { showCityModal = true }
            IosDivider()
            IosGroupRow(
                title = tr("Tampilan Web & Baca", "Web & Reading"),
                subtitle = buildList {
                    if (smartDark) add(tr("Gelap Web", "Web Dark"))
                    if (bionicDefault) add("Bionic")
                }.joinToString(" • ").ifEmpty { tr("Standar", "Default") },
                glyph = IconsaxGlyph.BOOK,
                iconTint = M1caColors.SkyBlue
            ) { showReadingModal = true }
            IosDivider()
            IosGroupRow(
                title = "Site Boosts (CSS/JS)",
                subtitle = if (boostsCount == 0) tr("Kustomisasi CSS & JS per situs", "Custom CSS & JS per site") else "$boostsCount ${tr("boost tersimpan", "saved boost(s)")}",
                glyph = IconsaxGlyph.CODE,
                iconTint = M1caColors.SkyBlue
            ) { showBoostsModal = true }
        }

        // SECTION 3: ASISTEN AI (Ask-style)
        Spacer(Modifier.height(16.dp))
        Text(tr("ASISTEN AI", "AI ASSISTANT"), style = MaterialTheme.typography.labelSmall)
        Spacer(Modifier.height(8.dp))
        GlassCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 2.dp)) {
            GlassToggle(
                checked = M1caStrings.aiMasterEnabled,
                onCheckedChange = { M1caStrings.setAiMasterEnabled(context, it) },
                title = tr("Aktifkan m1ca AI", "Enable m1ca AI"),
                subtitle = if (M1caStrings.aiMasterEnabled) tr("Chat, Agent, Riset & Vision aktif", "Chat, Agent, Research & Vision active") else tr("Semua fitur AI nonaktif", "All AI features paused")
            )
            IosDivider()
            IosGroupRow(
                title = tr("Penyedia & Model AI", "AI Provider & Model"),
                subtitle = if (activeProvider != AiProvider.ON_DEVICE && remember(rev) { cfg.aiApiKey.isNotBlank() }) {
                    "${activeProvider.displayName} • ${cfg.aiModelName}"
                } else {
                    tr("Lokal (Hubungkan OpenAI, Claude, Gemini)", "On-Device (Connect OpenAI, Claude, Gemini)")
                },
                glyph = IconsaxGlyph.CPU,
                iconTint = M1caColors.SkyBlue
            ) { showAiModal = true }
            IosDivider()
            IosGroupRow(
                title = tr("Memori & Konteks AI", "AI Memory & Context"),
                subtitle = (if (M1caStrings.aiContextAwareness) tr("Konteks aktif", "Context ON") else tr("Konteks mati", "Context OFF")) +
                    if (M1caStrings.aiUserMemory.isNotBlank()) " • ${tr("Memori tersimpan", "Memory saved")}" else "",
                glyph = IconsaxGlyph.NOTE_FAVORITE,
                iconTint = M1caColors.Emerald
            ) { showAiMemoryModal = true }
        }

        // SECTION 4: PRIVASI & JARINGAN
        Spacer(Modifier.height(16.dp))
        Text(tr("PRIVASI & JARINGAN", "PRIVACY & NETWORK"), style = MaterialTheme.typography.labelSmall)
        Spacer(Modifier.height(8.dp))
        GlassCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 2.dp)) {
            GlassToggle(
                checked = dohActive,
                onCheckedChange = { wantOn ->
                    if (wantOn) {
                        val consent = controller.dohDnsConsentIntent()
                        if (consent != null) {
                            settingsVpnLauncher.launch(consent)
                        } else {
                            controller.startDohDns()
                            dohActive = true
                            syncSettingsDohSoon()
                        }
                    } else {
                        controller.stopDohDns()
                        dohActive = false
                        syncSettingsDohSoon()
                    }
                },
                title = tr("DoH DNS Bawaan", "Built-in DoH DNS"),
                subtitle = if (dohActive) tr("Aktif • dns.google / Cloudflare", "Active • dns.google / Cloudflare") else tr("Lewati blokir DNS ISP (khusus m1ca)", "Bypass ISP blocks (m1ca only)")
            )
            IosDivider()
            IosGroupRow(
                title = tr("DNS Kustom (Private DNS)", "Custom Private DNS"),
                subtitle = if (customDnsHost.isNotBlank()) "$customDnsName • $customDnsHost" else tr("Standar Sistem", "System Default"),
                glyph = IconsaxGlyph.GLOBAL,
                iconTint = M1caColors.Amber
            ) { showDnsModal = true }
            IosDivider()
            IosGroupRow(
                title = tr("Login Tersimpan & Autofill", "Saved Logins & Autofill"),
                subtitle = (if (savedLogins.isEmpty()) tr("Terenkripsi AES-256", "AES-256 encrypted") else "${savedLogins.size} ${tr("akun tersimpan", "saved account(s)")}") +
                    if (systemAutofillActive) " • ${tr("Autofill Sistem AKTIF", "System Autofill ON")}" else "",
                glyph = IconsaxGlyph.LOCK,
                iconTint = M1caColors.Emerald
            ) { showLoginsModal = true }
            IosDivider()
            IosGroupRow(
                title = tr("Container Profil", "Container Profiles"),
                subtitle = "${containers.size} ${tr("profil isolasi cookie", "isolated profile(s)")}",
                glyph = IconsaxGlyph.LAYER,
                iconTint = M1caColors.SkyBlue
            ) { showContainersModal = true }
        }

        // SECTION 5: PERISAI SITUS
        Spacer(Modifier.height(16.dp))
        Text(tr("PERISAI SITUS", "SITE SHIELD"), style = MaterialTheme.typography.labelSmall)
        Spacer(Modifier.height(8.dp))
        GlassCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 2.dp)) {
            IosGroupRow(
                title = tr("Dasbor Privasi & Laporan", "Privacy Dashboard & Report"),
                subtitle = "${controller.sessionAdsBlocked} ${tr("diblokir", "blocked")} • " + if (cfg.autoWipeOnBackground) tr("Hapus otomatis AKTIF", "Auto-wipe ON") else tr("Login & tab tersimpan", "Logins & tabs saved"),
                glyph = IconsaxGlyph.SHIELD_TICK,
                iconTint = M1caColors.Emerald
            ) { onNavigate(M1caScreen.PRIVACY_DASHBOARD) }
            IosDivider()
            IosGroupRow(
                title = tr("AdBlock & Filter", "AdBlock & Filters"),
                subtitle = "${controller.adBlockEngine.builtInCount()}+ ${tr("aturan Rust + YouTube Shield", "Rust rules + YouTube Shield")}",
                glyph = IconsaxGlyph.FLASH,
                iconTint = M1caColors.Emerald
            ) { onNavigate(M1caScreen.ADBLOCK_SETTINGS) }
            IosDivider()
            IosGroupRow(
                title = tr("Izin Situs", "Website Permissions"),
                subtitle = tr("Kamera, mikrofon, lokasi, JS & cookie", "Camera, mic, location, JS & cookies"),
                glyph = IconsaxGlyph.LOCK,
                iconTint = M1caColors.SkyBlue
            ) { onNavigate(M1caScreen.WEBSITE_PERMISSIONS) }
        }

        Spacer(Modifier.height(18.dp))
        GlassButton(
            text = tr("Hapus Sesi & Bersihkan Jejak", "Burn Session & Clear Traces"),
            onClick = { controller.shredSession() },
            glyph = IconsaxGlyph.BROOM,
            variant = GlassButtonVariant.Danger,
            modifier = Modifier.fillMaxWidth()
        )
    }

    if (showReadingModal) {
        GlassModal(
            title = tr("Tampilan Web & Baca", "Web & Reading"),
            subtitle = tr("Sesuaikan kenyamanan membaca di semua halaman web.", "Adjust reading comfort across all websites."),
            onDismiss = { showReadingModal = false }
        ) {
            GlassToggle(
                checked = smartDark,
                onCheckedChange = { smartDark = it; cfg.smartWebDarkMode = it; controller.applyPrivacySettings(false) },
                title = tr("Mode Gelap Web Pintar", "Smart Web Dark Mode"),
                subtitle = tr("Gelapkan otomatis situs berlatar putih terang", "Automatically darken bright white sites")
            )
            IosDivider()
            GlassToggle(
                checked = bionicDefault,
                onCheckedChange = { bionicDefault = it; cfg.bionicReadingEnabled = it; controller.bumpConfigRevision() },
                title = "Bionic Reading",
                subtitle = tr("Tebalkan awal kata di Mode Baca agar lebih cepat", "Bold word anchors in Reader Mode")
            )
            Spacer(Modifier.height(12.dp))
            GlassButton(tr("Selesai", "Done"), { showReadingModal = false }, Modifier.fillMaxWidth(), variant = GlassButtonVariant.PrimaryWhite)
        }
    }

    if (showAiMemoryModal) {
        var draftMem by remember { mutableStateOf(M1caStrings.aiUserMemory) }
        GlassModal(
            title = tr("Memori & Konteks AI", "AI Memory & Context"),
            subtitle = tr("Instruksi lokal yang selalu diingat m1ca AI saat menjawab.", "Local preferences m1ca AI remembers across chats."),
            onDismiss = { showAiMemoryModal = false }
        ) {
            GlassToggle(
                checked = M1caStrings.aiContextAwareness,
                onCheckedChange = { M1caStrings.setAiContextAwareness(context, it) },
                title = tr("Konteks Halaman Aktif", "Page Context Awareness"),
                subtitle = tr("Izinkan AI membaca ringkasan halaman yang dibuka", "Allow AI to read redacted active page context")
            )
            Spacer(Modifier.height(10.dp))
            ModalInputField(
                label = tr("Instruksi / Memori Pribadi", "Personal Instructions / Memory"),
                value = draftMem,
                onValueChange = { draftMem = it },
                placeholder = tr("cth. Jawab singkat, pakai poin, bahasa santai…", "e.g. Concise bullet points, technical depth…")
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassButton(tr("Batal", "Cancel"), { showAiMemoryModal = false }, Modifier.weight(1f), variant = GlassButtonVariant.SecondaryGlass)
                GlassButton(tr("Simpan", "Save"), {
                    M1caStrings.setAiUserMemory(context, draftMem)
                    showAiMemoryModal = false
                }, Modifier.weight(1f), variant = GlassButtonVariant.PrimaryWhite)
            }
        }
    }

    if (showContainersModal) {
        var newName by remember { mutableStateOf("") }
        var newEphemeral by remember { mutableStateOf(false) }
        val paletteInts = listOf(0xFF0A84FF.toInt(), 0xFF34C759.toInt(), 0xFFFF9F0A.toInt(), 0xFFFF453A.toInt(), 0xFFAF52DE.toInt())
        var pickedColor by remember { mutableIntStateOf(paletteInts.first()) }
        GlassModal(
            title = tr("Container Profil", "Container Profiles"),
            subtitle = tr("Pisahkan cookie & sesi akun kerja, belanja, atau pribadi.", "Keep work, shopping, and personal cookies strictly separated."),
            onDismiss = { showContainersModal = false }
        ) {
            containers.forEachIndexed { idx, c ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(Color(c.color)))
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(c.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(if (c.ephemeral) tr("Sementara", "Ephemeral") else tr("Persisten", "Persistent"), style = MaterialTheme.typography.labelSmall)
                    }
                    if (c.id != ContainerStore.DEFAULT_ID) {
                        IconsaxIcon(IconsaxGlyph.TRASH, 15.dp, M1caColors.Danger, Modifier.clickable {
                            controller.deleteContainer(c.id)
                            containerTick++
                        })
                    }
                }
                if (idx != containers.lastIndex) IosDivider()
            }
            Spacer(Modifier.height(12.dp))
            ModalInputField(tr("Nama Container Baru", "New Container Name"), newName, { newName = it }, tr("cth. Kerja, Belanja, Riset", "e.g. Work, Shopping, Research"))
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                paletteInts.forEach { colInt ->
                    val sel = pickedColor == colInt
                    Box(
                        modifier = Modifier
                            .size(if (sel) 26.dp else 22.dp)
                            .clip(CircleShape)
                            .background(Color(colInt))
                            .border(if (sel) 2.dp else 0.dp, M1caColors.TextPrimary, CircleShape)
                            .clickable { pickedColor = colInt }
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            GlassToggle(newEphemeral, { newEphemeral = it }, title = tr("Mode Sementara (Ephemeral)", "Ephemeral Mode"))
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassButton(tr("Tutup", "Close"), { showContainersModal = false }, Modifier.weight(1f), variant = GlassButtonVariant.SecondaryGlass)
                GlassButton(tr("Tambah", "Create"), {
                    if (newName.isNotBlank()) {
                        controller.createContainer(newName, pickedColor, newEphemeral)
                        newName = ""
                        containerTick++
                    }
                }, Modifier.weight(1f), enabled = newName.isNotBlank(), variant = GlassButtonVariant.PrimaryWhite)
            }
        }
    }

    if (showBoostsModal) {
        var bHost by remember { mutableStateOf(controller.activeTab?.currentHost.orEmpty().removePrefix("www.")) }
        var bCss by remember { mutableStateOf("") }
        var bJs by remember { mutableStateOf("") }
        val boosts = controller.boostStore.boosts.toList()
        val bRev = controller.boostStore.revision
        GlassModal(
            title = "Site Boosts (CSS/JS)",
            subtitle = tr("Pasang CSS atau JS kustom permanen untuk situs pilihanmu.", "Inject your own persistent CSS or JavaScript per website."),
            onDismiss = { showBoostsModal = false }
        ) {
            ModalInputField("Domain", bHost, { bHost = it }, "example.com")
            Spacer(Modifier.height(8.dp))
            ModalInputField("CSS", bCss, { bCss = it }, "body { font-size: 18px; }")
            Spacer(Modifier.height(8.dp))
            ModalInputField("JS (${tr("opsional", "optional")})", bJs, { bJs = it }, "")
            Spacer(Modifier.height(10.dp))
            GlassButton(
                text = tr("Simpan Boost", "Save Boost"),
                onClick = {
                    if (bHost.isNotBlank() && (bCss.isNotBlank() || bJs.isNotBlank())) {
                        controller.addBoost(bHost, bCss, bJs)
                        controller.reapplyBoostsInActiveTab()
                        bCss = ""; bJs = ""
                    }
                },
                enabled = bHost.isNotBlank() && (bCss.isNotBlank() || bJs.isNotBlank()),
                variant = GlassButtonVariant.PrimaryWhite,
                modifier = Modifier.fillMaxWidth()
            )
            if (boosts.isNotEmpty() && bRev >= 0) {
                Spacer(Modifier.height(12.dp))
                boosts.forEach { b ->
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(b.hostPattern, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(if (b.enabled) tr("Aktif", "Enabled") else tr("Mati", "Disabled"), style = MaterialTheme.typography.labelSmall)
                        }
                        GlassCapsule(selected = b.enabled, onClick = { controller.setBoostEnabled(b.id, !b.enabled) }, contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp)) {
                            Text(if (b.enabled) "ON" else "OFF", style = MaterialTheme.typography.labelSmall.copy(color = if (b.enabled) M1caColors.OnWhite else M1caColors.TextSecondary))
                        }
                        Spacer(Modifier.width(8.dp))
                        IconsaxIcon(IconsaxGlyph.TRASH, 15.dp, M1caColors.Danger, Modifier.clickable { controller.removeBoost(b.id) })
                    }
                }
            }
        }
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
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        SearchEngineBadge(engine = engine, size = 28.dp)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(engine.displayName, style = MaterialTheme.typography.titleMedium)
                            Text(engine.tag, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    if (active) IconsaxIcon(IconsaxGlyph.TICK_CIRCLE, 18.dp, M1caColors.Emerald)
                }
            }
        }
    }

    if (showThreadsModal) {
        GlassModal("Turbo Downloader Speed", { showThreadsModal = false }, subtitle = "Choose parallel connections for IDM-style multi-thread downloads.") {
            listOf(4 to "Balanced (4× connections)", 6 to "Turbo Recommended (6× connections)", 8 to "Max Speed (8× connections)").forEach { (count, desc) ->
                val active = cfg.downloadThreads == count
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(M1caRadius.sm)).clickable {
                        cfg.downloadThreads = count; controller.bumpConfigRevision(); showThreadsModal = false
                    }.padding(vertical = 10.dp, horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${count}× Parallel Threads", style = MaterialTheme.typography.titleMedium)
                        Text(desc, style = MaterialTheme.typography.labelSmall)
                    }
                    if (active) IconsaxIcon(IconsaxGlyph.TICK_CIRCLE, 18.dp, M1caColors.Emerald)
                }
            }
        }
    }

    if (showCityModal) {
        GlassModal("Weather Location", { showCityModal = false }, subtitle = "Auto-detect via IP (no GPS) or pick manually.") {
            val isAuto = cfg.weatherCity.equals(LiveFeedsEngine.AUTO_CITY, true)
            Row(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(M1caRadius.sm)).clickable {
                    controller.setWeatherCity(LiveFeedsEngine.AUTO_CITY); showCityModal = false
                }.padding(vertical = 10.dp, horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Auto Detect (Current)", style = MaterialTheme.typography.titleMedium)
                if (isAuto) IconsaxIcon(IconsaxGlyph.TICK_CIRCLE, 17.dp, M1caColors.Emerald)
            }
            IosDivider()
            LiveFeedsEngine.CITY_PRESETS.forEach { preset ->
                val active = !isAuto && preset.name.equals(controller.weather.city, true)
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
        var selectedProvider by remember { mutableStateOf(AiProvider.fromName(cfg.aiProvider)) }
        var endpoint by remember { mutableStateOf(cfg.aiEndpointUrl.ifBlank { selectedProvider.defaultEndpoint }) }
        var key by remember { mutableStateOf(cfg.aiApiKey) }
        var model by remember { mutableStateOf(cfg.aiModelName.ifBlank { selectedProvider.defaultModel }) }

        val host = AdBlockEngine.extractHost(endpoint.lowercase(Locale.ROOT)).orEmpty()
        val isCustomHost = selectedProvider != AiProvider.ON_DEVICE && host.isNotEmpty() && !RequestGate.isByokHostAllowed(host)

        GlassModal(
            title = "AI & Backend",
            onDismiss = { showAiModal = false },
            subtitle = "Connect OpenAI, Claude, Gemini, OpenRouter, Groq, DeepSeek, or Hermes Agent."
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AiProvider.entries.forEach { p ->
                    val active = selectedProvider == p
                    GlassCapsule(
                        selected = active,
                        onClick = {
                            selectedProvider = p
                            if (p != AiProvider.ON_DEVICE) {
                                endpoint = p.defaultEndpoint
                                model = p.defaultModel
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 11.dp, vertical = 6.dp)
                    ) {
                        Text(
                            p.displayName,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = if (active) M1caColors.OnWhite else M1caColors.TextPrimary
                            )
                        )
                    }
                }
            }

            if (selectedProvider != AiProvider.ON_DEVICE) {
                Spacer(Modifier.height(12.dp))
                ModalInputField("API Key / Token", key, { key = it }, "sk-… / AIza… / Bearer token")
                Spacer(Modifier.height(10.dp))
                ModalInputField("Model", model, { model = it }, selectedProvider.defaultModel)
                Spacer(Modifier.height(10.dp))
                ModalInputField("HTTPS Endpoint URL", endpoint, { endpoint = it }, selectedProvider.defaultEndpoint)
                if (isCustomHost) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Custom HTTPS host ($host) will be approved for this session via RequestGate when saved.",
                        style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.Amber)
                    )
                }
            } else {
                Spacer(Modifier.height(12.dp))
                Text(
                    "Runs 100% locally on-device with zero external API calls. Both AI Chat and AI Theme Studio work offline!",
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassButton("Cancel", { showAiModal = false }, Modifier.weight(1f), variant = GlassButtonVariant.SecondaryGlass)
                GlassButton("Save", {
                    cfg.aiProvider = selectedProvider.name
                    if (selectedProvider == AiProvider.ON_DEVICE) {
                        cfg.aiEndpointUrl = ""
                        cfg.aiApiKey = ""
                    } else {
                        cfg.aiEndpointUrl = endpoint.trim()
                        cfg.aiApiKey = key.trim()
                        cfg.aiModelName = model.trim().ifEmpty { selectedProvider.defaultModel }
                        if (isCustomHost && host.isNotEmpty()) {
                            cfg.sessionConfirmedByokHosts.add(host)
                        }
                    }
                    controller.bumpConfigRevision()
                    showAiModal = false
                }, Modifier.weight(1f), variant = GlassButtonVariant.PrimaryWhite)
            }
        }
    }

    if (showDnsModal) {
        val dnsPresets = listOf(
            Triple("System Default", "", "Follow Android system DNS"),
            Triple("Cloudflare 1.1.1.1", "one.one.one.one", "Fastest encrypted Private DNS"),
            Triple("Google Public DNS", "dns.google", "Reliable global DNS"),
            Triple("Quad9 Secure", "dns.quad9.net", "Malware-blocking encrypted DNS"),
            Triple("AdGuard DNS", "dns.adguard-dns.com", "System-wide ad & tracker DNS"),
            Triple("NextDNS", "dns.nextdns.io", "Custom privacy DNS")
        )
        var draftHost by remember { mutableStateOf(customDnsHost) }
        var draftName by remember { mutableStateOf(customDnsName) }
        var copiedNotice by remember { mutableStateOf(false) }

        GlassModal(
            title = "Custom DNS",
            subtitle = "Choose a Private DNS preset or type a custom DoT/DoH hostname to bypass ISP DNS blocks.",
            onDismiss = { showDnsModal = false }
        ) {
            dnsPresets.forEach { (label, hostVal, desc) ->
                val active = draftHost.equals(hostVal, ignoreCase = true)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(M1caRadius.sm))
                        .clickable {
                            draftName = label
                            draftHost = hostVal
                            copiedNotice = false
                        }
                        .padding(vertical = 8.dp, horizontal = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(label, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            if (hostVal.isNotEmpty()) "$hostVal • $desc" else desc,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (active) IconsaxIcon(IconsaxGlyph.TICK_CIRCLE, 17.dp, M1caColors.Emerald)
                }
            }

            Spacer(Modifier.height(10.dp))
            ModalInputField(
                label = "Custom DNS Hostname / DoH",
                value = draftHost,
                onValueChange = {
                    draftHost = it
                    draftName = if (it.isBlank()) "System Default" else "Custom DNS"
                    copiedNotice = false
                },
                placeholder = "e.g. one.one.one.one or dns.quad9.net"
            )

            if (copiedNotice) {
                Spacer(Modifier.height(6.dp))
                Text(
                    "Hostname copied! Paste it into Android Settings → Private DNS.",
                    style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.Emerald)
                )
            }

            Spacer(Modifier.height(12.dp))
            if (draftHost.isNotBlank()) {
                GlassButton(
                    text = "Copy & Open Android Private DNS",
                    onClick = {
                        val clean = draftHost.trim()
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Private DNS Hostname", clean))
                        customDnsName = draftName
                        customDnsHost = clean
                        uiPrefs.edit()
                            .putString("custom_dns_name", draftName)
                            .putString("custom_dns_host", clean)
                            .apply()
                        copiedNotice = true
                        runCatching {
                            val intent = Intent(Settings.ACTION_WIRELESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            context.startActivity(intent)
                        }.onFailure {
                            runCatching {
                                context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            }
                        }
                    },
                    glyph = IconsaxGlyph.GLOBAL,
                    variant = GlassButtonVariant.SecondaryGlass,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassButton("Cancel", { showDnsModal = false }, Modifier.weight(1f), variant = GlassButtonVariant.SecondaryGlass)
                GlassButton("Save", {
                    val clean = draftHost.trim()
                    val finalName = if (clean.isEmpty()) "System Default" else draftName
                    customDnsName = finalName
                    customDnsHost = clean
                    uiPrefs.edit()
                        .putString("custom_dns_name", finalName)
                        .putString("custom_dns_host", clean)
                        .apply()
                    showDnsModal = false
                }, Modifier.weight(1f), variant = GlassButtonVariant.PrimaryWhite)
            }
        }
    }

    if (showLoginsModal) {
        var revealedKey by remember { mutableStateOf<String?>(null) }
        GlassModal(
            title = tr("Login Tersimpan & Autofill", "Saved Logins & Autofill"),
            subtitle = tr("Terenkripsi AndroidKeyStore AES-256-GCM. Tidak pernah disinkronkan ke cloud.", "Encrypted with AndroidKeyStore AES-256-GCM. Never synced to any cloud."),
            onDismiss = { showLoginsModal = false }
        ) {
            // System Android AutofillService Picker (§11 gap 2)
            GlassButton(
                text = if (systemAutofillActive) tr("Autofill Sistem Android: AKTIF", "Android System Autofill: ON") else tr("Aktifkan Autofill Sistem Android", "Enable Android System Autofill"),
                onClick = {
                    runCatching { autofillSettingsLauncher.launch(controller.autofillSettingsIntent()) }
                },
                glyph = if (systemAutofillActive) IconsaxGlyph.TICK_CIRCLE else IconsaxGlyph.LOCK,
                variant = if (systemAutofillActive) GlassButtonVariant.SecondaryGlass else GlassButtonVariant.PrimaryWhite,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            if (savedLogins.isEmpty()) {
                Text(
                    tr("Belum ada login tersimpan. Masuk ke situs mana pun lalu ketuk Simpan saat m1ca menawarkannya.", "No saved logins yet. Sign in on any site and tap Save when m1ca offers to remember your credentials."),
                    style = MaterialTheme.typography.bodyMedium
                )
            } else {
                savedLogins.forEachIndexed { idx, cred ->
                    val rowKey = "${cred.host}|${cred.username}"
                    val revealed = revealedKey == rowKey
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(cred.host, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(cred.username.ifBlank { "(account)" }, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = if (revealed) cred.password else "•".repeat(cred.password.length.coerceIn(6, 14)),
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily, color = M1caColors.SkyBlue),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconsaxIcon(
                                glyph = if (revealed) IconsaxGlyph.EYE_SLASH else IconsaxGlyph.EYE,
                                size = 16.dp,
                                tint = M1caColors.TextSecondary,
                                modifier = Modifier.clickable { revealedKey = if (revealed) null else rowKey }
                            )
                            IconsaxIcon(
                                glyph = IconsaxGlyph.COPY,
                                size = 15.dp,
                                tint = M1caColors.TextSecondary,
                                modifier = Modifier.clickable {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("Password", cred.password))
                                }
                            )
                            IconsaxIcon(
                                glyph = IconsaxGlyph.TRASH,
                                size = 16.dp,
                                tint = M1caColors.Danger,
                                modifier = Modifier.clickable {
                                    controller.deleteSavedLogin(cred.host, cred.username)
                                    loginsTick++
                                }
                            )
                        }
                    }
                    if (idx != savedLogins.lastIndex) IosDivider()
                }
            }
            Spacer(Modifier.height(14.dp))
            GlassButton(tr("Selesai", "Done"), { showLoginsModal = false }, Modifier.fillMaxWidth(), variant = GlassButtonVariant.PrimaryWhite)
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
private fun IosDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(0.5.dp)
            .background(M1caColors.Divider)
    )
}

@Composable
private fun IosGroupRow(
    title: String,
    subtitle: String,
    glyph: Char,
    iconTint: Color = M1caColors.SkyBlue,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(iconTint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            IconsaxIcon(glyph, 16.dp, iconTint)
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        IconsaxIcon(IconsaxGlyph.ARROW_RIGHT, 13.dp, M1caColors.TextMuted)
    }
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
