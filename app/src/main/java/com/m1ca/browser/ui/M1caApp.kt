package com.m1ca.browser.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.view.ViewGroup
import android.webkit.PermissionRequest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.m1ca.browser.browser.M1caBrowserController
import com.m1ca.browser.design.IconsaxGlyph
import com.m1ca.browser.design.JetBrainsMonoFamily
import com.m1ca.browser.design.M1caColors
import com.m1ca.browser.design.M1caStrings
import com.m1ca.browser.design.M1caTheme
import com.m1ca.browser.design.tr
import com.m1ca.browser.privacy.SitePermissions
import com.m1ca.browser.privacy.UrlResolver
import com.m1ca.browser.privacy.UrlSanitizer
import com.m1ca.browser.ui.components.FloatingNavigation
import com.m1ca.browser.ui.components.GlassButton
import com.m1ca.browser.ui.components.GlassButtonVariant
import com.m1ca.browser.ui.components.GlassModal
import com.m1ca.browser.ui.components.GlassToggle
import com.m1ca.browser.ui.components.M1caNavTab
import com.m1ca.browser.ui.navigation.M1caScreen
import com.m1ca.browser.ui.screens.AdBlockSettingsScreen
import com.m1ca.browser.ui.screens.AgentOnboardingScreen
import com.m1ca.browser.ui.screens.AiChatScreen
import com.m1ca.browser.ui.screens.BookmarksScreen
import com.m1ca.browser.ui.screens.BrowserOnboardingScreen
import com.m1ca.browser.ui.screens.BrowserViewScreen
import com.m1ca.browser.ui.screens.DownloadsScreen
import com.m1ca.browser.ui.screens.GetStartedScreen
import com.m1ca.browser.ui.screens.HistoryScreen
import com.m1ca.browser.ui.screens.HomeScreen
import com.m1ca.browser.ui.screens.KnowledgeCardsScreen
import com.m1ca.browser.ui.screens.PageXRayScreen
import com.m1ca.browser.ui.screens.PrivacyDashboardScreen
import com.m1ca.browser.ui.screens.PrivacyOnboardingScreen
import com.m1ca.browser.ui.screens.ReaderModeScreen
import com.m1ca.browser.ui.screens.SettingsScreen
import com.m1ca.browser.ui.screens.SplashScreen
import com.m1ca.browser.ui.screens.SplitViewScreen
import com.m1ca.browser.ui.screens.TabManagerScreen
import com.m1ca.browser.ui.screens.TransparentSearchOverlay
import com.m1ca.browser.ui.screens.WebsitePermissionsScreen
import com.m1ca.browser.ui.screens.WelcomeScreen

@Composable
fun M1caApp(
    controller: M1caBrowserController,
    initialExternalUrl: String?,
    onExitApp: () -> Unit
) {
    M1caTheme(darkTheme = controller.isDarkMode) {
        val context = LocalContext.current
        LaunchedEffect(Unit) { M1caStrings.init(context) }
        val density = LocalDensity.current
        val isKeyboardOpen = WindowInsets.ime.getBottom(density) > 0
        var isHomeSearching by remember { mutableStateOf(false) }
        var isAiTyping by remember { mutableStateOf(false) }
        var pendingGuardedUrl by remember { mutableStateOf<String?>(null) }

        var currentScreen by remember {
            mutableStateOf(
                if (!initialExternalUrl.isNullOrBlank()) M1caScreen.BROWSER_VIEW else M1caScreen.SPLASH
            )
        }
        val backStack = remember { mutableStateListOf<M1caScreen>() }

        fun navigateTo(target: M1caScreen, clearStack: Boolean = false) {
            if (target == currentScreen) return
            isHomeSearching = false
            isAiTyping = false
            if (clearStack) {
                backStack.clear()
            } else if (currentScreen != M1caScreen.SPLASH) {
                backStack.add(currentScreen)
                if (backStack.size > 24) backStack.removeAt(0)
            }
            currentScreen = target
        }

        fun goBackOrExit() {
            if (controller.fullscreenVideoView != null) {
                controller.exitFullscreenVideo(); return
            }
            if (controller.isSearchOverlayOpen) {
                controller.isSearchOverlayOpen = false; return
            }
            if (controller.contextMenuTarget != null) {
                controller.contextMenuTarget = null; return
            }
            if (controller.pendingExternalUri != null) {
                controller.pendingExternalUri = null; return
            }
            if (currentScreen == M1caScreen.BROWSER_VIEW) {
                if (controller.zapModeActive) {
                    controller.disableZapMode(); return
                }
                if (controller.isFindBarVisible) {
                    controller.closeFindInPage(); return
                }
                if (controller.goBack()) return
            }
            if (backStack.isNotEmpty()) {
                currentScreen = backStack.removeAt(backStack.lastIndex)
            } else if (currentScreen != M1caScreen.HOME && currentScreen.showFloatingNav) {
                currentScreen = M1caScreen.HOME
            } else {
                onExitApp()
            }
        }

        fun openUrl(rawInput: String) {
            val resolved = UrlResolver.resolveInput(
                rawInput,
                controller.config.searchEngine,
                controller.config.httpsOnly,
                controller.config.sessionAllowedHttpHosts
            )
            if (!controller.guardNavigation(resolved)) {
                pendingGuardedUrl = resolved
                return
            }
            controller.loadInputInActiveTab(rawInput)
            navigateTo(M1caScreen.BROWSER_VIEW)
        }

        BackHandler(enabled = true) { goBackOrExit() }

        // Fullscreen HTML5 Video Mode
        val videoView = controller.fullscreenVideoView
        if (videoView != null) {
            Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        android.widget.FrameLayout(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                        }
                    },
                    update = { host ->
                        if (host.childCount != 1 || host.getChildAt(0) !== videoView) {
                            host.removeAllViews()
                            (videoView.parent as? ViewGroup)?.removeView(videoView)
                            host.addView(videoView, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
                        }
                    }
                )
            }
            return@M1caTheme
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(M1caColors.StudioBackdropBrush)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            AnimatedContent(
                targetState = currentScreen,
                transitionSpec = {
                    (fadeIn(tween(170)) + slideInVertically(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)) { it / 32 })
                        .togetherWith(fadeOut(tween(120)))
                },
                label = "m1caScreen",
                modifier = Modifier.fillMaxSize()
            ) { screen ->
                when (screen) {
                    M1caScreen.SPLASH -> SplashScreen {
                        val next = if (controller.config.onboardingCompleted) M1caScreen.HOME else M1caScreen.WELCOME
                        navigateTo(next, clearStack = true)
                    }
                    M1caScreen.WELCOME -> WelcomeScreen(
                        onNext = { navigateTo(M1caScreen.BROWSER_ONBOARDING) },
                        onSkip = { controller.config.onboardingCompleted = true; navigateTo(M1caScreen.HOME, clearStack = true) }
                    )
                    M1caScreen.BROWSER_ONBOARDING -> BrowserOnboardingScreen(
                        onNext = { navigateTo(M1caScreen.AGENT_ONBOARDING) },
                        onSkip = { controller.config.onboardingCompleted = true; navigateTo(M1caScreen.HOME, clearStack = true) }
                    )
                    M1caScreen.AGENT_ONBOARDING -> AgentOnboardingScreen(
                        onNext = { navigateTo(M1caScreen.PRIVACY_ONBOARDING) },
                        onSkip = { controller.config.onboardingCompleted = true; navigateTo(M1caScreen.HOME, clearStack = true) }
                    )
                    M1caScreen.PRIVACY_ONBOARDING -> PrivacyOnboardingScreen(
                        onNext = { navigateTo(M1caScreen.GET_STARTED) },
                        onSkip = { controller.config.onboardingCompleted = true; navigateTo(M1caScreen.HOME, clearStack = true) }
                    )
                    M1caScreen.GET_STARTED -> GetStartedScreen(
                        controller = controller,
                        onLaunch = { navigateTo(M1caScreen.HOME, clearStack = true) },
                        onBack = { goBackOrExit() }
                    )
                    M1caScreen.HOME -> HomeScreen(
                        controller = controller,
                        onNavigate = { target ->
                            isHomeSearching = false
                            navigateTo(target)
                        },
                        onOpenUrl = { url ->
                            isHomeSearching = false
                            openUrl(url)
                        },
                        onSearchActiveChanged = { active -> isHomeSearching = active }
                    )
                    M1caScreen.BROWSER_VIEW -> BrowserViewScreen(controller, ::navigateTo, ::openUrl)
                    M1caScreen.SPLIT_VIEW -> SplitViewScreen(controller) { goBackOrExit() }
                    M1caScreen.TAB_MANAGER -> TabManagerScreen(
                        controller = controller,
                        onOpenTab = { isHomeTab ->
                            navigateTo(if (isHomeTab) M1caScreen.HOME else M1caScreen.BROWSER_VIEW)
                        },
                        onBack = { goBackOrExit() }
                    )
                    M1caScreen.AI_CHAT,
                    M1caScreen.AGENT_MODE,
                    M1caScreen.RESEARCH_MODE,
                    M1caScreen.PAGE_SUMMARY,
                    M1caScreen.AGENT_TASKS -> AiChatScreen(
                        controller = controller,
                        onNavigate = ::navigateTo,
                        onOpenUrl = ::openUrl,
                        onTypingActiveChanged = { active -> isAiTyping = active }
                    )
                    M1caScreen.AI_THEME_STUDIO -> AiChatScreen(
                        controller = controller,
                        onNavigate = ::navigateTo,
                        onOpenUrl = ::openUrl,
                        openThemesOnLaunch = true,
                        onTypingActiveChanged = { active -> isAiTyping = active }
                    )
                    M1caScreen.PAGE_XRAY -> PageXRayScreen(controller, { goBackOrExit() }, { navigateTo(M1caScreen.ADBLOCK_SETTINGS) })
                    M1caScreen.PRIVACY_DASHBOARD -> PrivacyDashboardScreen(controller, ::navigateTo) { goBackOrExit() }
                    M1caScreen.ADBLOCK_SETTINGS -> AdBlockSettingsScreen(controller) { goBackOrExit() }
                    M1caScreen.WEBSITE_PERMISSIONS -> WebsitePermissionsScreen(controller) { goBackOrExit() }
                    M1caScreen.BOOKMARKS -> BookmarksScreen(controller, ::navigateTo, ::openUrl)
                    M1caScreen.KNOWLEDGE_CARDS -> KnowledgeCardsScreen(controller, ::navigateTo, ::openUrl)
                    M1caScreen.HISTORY -> HistoryScreen(controller, ::navigateTo, ::openUrl)
                    M1caScreen.DOWNLOADS -> DownloadsScreen(controller, ::navigateTo, ::openUrl)
                    M1caScreen.READER_MODE -> ReaderModeScreen(
                        controller = controller,
                        onBack = { goBackOrExit() },
                        onOpenSummary = { navigateTo(M1caScreen.PAGE_SUMMARY) },
                        onOpenExplore = { navigateTo(M1caScreen.BROWSER_VIEW) }
                    )
                    M1caScreen.SETTINGS -> SettingsScreen(controller, ::navigateTo)
                }
            }

            // Clean Solid iPhone Floating Navigation Dock (4 items — Explore removed!):
            // Auto-hides while browsing websites, in Tab Grid, when searching on Home, when typing in AI, or when keyboard is open!
            val isAiScreen = currentScreen == M1caScreen.AI_CHAT || currentScreen == M1caScreen.AI_THEME_STUDIO
            val showNav = currentScreen.showFloatingNav &&
                !controller.isSearchOverlayOpen &&
                !isKeyboardOpen &&
                !(currentScreen == M1caScreen.HOME && isHomeSearching) &&
                !(isAiScreen && isAiTyping)
            AnimatedVisibility(
                visible = showNav,
                enter = fadeIn(tween(150)) + slideInVertically(spring(0.82f, Spring.StiffnessMediumLow)) { it },
                exit = fadeOut(tween(120)) + slideOutVertically { it },
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                FloatingNavigation(
                    activeTab = currentScreen.navTab ?: M1caNavTab.HOME,
                    hasActiveDownloads = controller.turboDownloader.hasActiveDownloads,
                    onSelect = { tab ->
                        val dest = when (tab) {
                            M1caNavTab.HOME -> M1caScreen.HOME
                            M1caNavTab.AGENT -> M1caScreen.AI_CHAT
                            M1caNavTab.DOWNLOADS -> M1caScreen.DOWNLOADS
                            M1caNavTab.SETTINGS -> M1caScreen.SETTINGS
                        }
                        navigateTo(dest)
                    }
                )
            }

            // Zero-Glitch Translucent Frosted Search Overlay
            AnimatedVisibility(
                visible = controller.isSearchOverlayOpen,
                enter = fadeIn(tween(170)) + slideInVertically(spring(0.84f, Spring.StiffnessMedium)) { -it / 16 },
                exit = fadeOut(tween(130)) + slideOutVertically { -it / 16 },
                modifier = Modifier.fillMaxSize()
            ) {
                TransparentSearchOverlay(
                    controller = controller,
                    onOpenUrl = ::openUrl,
                    onAskAi = { prompt ->
                        controller.sendAiChat(prompt)
                        navigateTo(M1caScreen.AI_CHAT)
                    },
                    onDismiss = { controller.isSearchOverlayOpen = false }
                )
            }

            // Long-Press Link / Image Context Menu Modal
            val ctxTarget = controller.contextMenuTarget
            if (ctxTarget != null) {
                val cleanUrl = UrlSanitizer.sanitize(ctxTarget.url).url
                GlassModal(
                    title = if (ctxTarget.isImage) "Image Options" else "Link Options",
                    subtitle = cleanUrl,
                    onDismiss = { controller.contextMenuTarget = null }
                ) {
                    GlassButton("Open in New Tab", {
                        controller.contextMenuTarget = null
                        controller.createTab(initialUrl = cleanUrl, switchTo = true)
                        navigateTo(M1caScreen.BROWSER_VIEW)
                    }, Modifier.fillMaxWidth(), glyph = IconsaxGlyph.ADD, variant = GlassButtonVariant.PrimaryWhite)
                    Spacer(Modifier.height(8.dp))
                    GlassButton("Open in Split View", {
                        controller.contextMenuTarget = null
                        controller.loadInSplitSecondary(cleanUrl)
                        navigateTo(M1caScreen.SPLIT_VIEW)
                    }, Modifier.fillMaxWidth(), glyph = IconsaxGlyph.SPLIT_VIEW, variant = GlassButtonVariant.SecondaryGlass)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassButton("Copy Clean", {
                            controller.contextMenuTarget = null
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("URL", cleanUrl))
                        }, Modifier.weight(1f), glyph = IconsaxGlyph.COPY, variant = GlassButtonVariant.SecondaryGlass)
                        GlassButton(if (ctxTarget.isImage) "Save Image" else "Share", {
                            controller.contextMenuTarget = null
                            if (ctxTarget.isImage) controller.downloadDirectUrl(cleanUrl)
                            else controller.shareCleanUrl(cleanUrl)
                        }, Modifier.weight(1f), glyph = if (ctxTarget.isImage) IconsaxGlyph.DOWNLOAD else IconsaxGlyph.SHARE, variant = GlassButtonVariant.SecondaryGlass)
                    }
                }
            }

            // Video Download Offer Popup (backed by Hermes VideoDetector + TurboDownloadManager)
            val videoOffer = controller.videoOffer
            if (videoOffer != null && currentScreen != M1caScreen.SPLASH) {
                val cleanPath = videoOffer.url.substringBefore('?').substringBefore('#').lowercase()
                val extLabel = when {
                    cleanPath.endsWith(".mp4") -> "MP4"
                    cleanPath.endsWith(".webm") -> "WEBM"
                    cleanPath.endsWith(".mov") -> "MOV"
                    cleanPath.endsWith(".m3u8") -> "HLS M3U8"
                    cleanPath.endsWith(".mpd") -> "DASH MPD"
                    else -> "VIDEO"
                }
                val isPlaylist = cleanPath.endsWith(".m3u8") || cleanPath.endsWith(".mpd")
                GlassModal(
                    title = if (isPlaylist) "Download Stream Playlist?" else "Download Video?",
                    subtitle = videoOffer.title.ifBlank { videoOffer.host.ifBlank { "Playable media detected on this page." } },
                    onDismiss = { controller.dismissVideoOffer() }
                ) {
                    Text(
                        text = "$extLabel • ${videoOffer.host.ifBlank { "Media" }}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                            color = M1caColors.SkyBlue
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = videoOffer.url,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isPlaylist) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Note: .m3u8/.mpd is a streaming playlist manifest, not a single muxed MP4 file.",
                            style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.Amber)
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        GlassButton(
                            text = "Not Now",
                            onClick = { controller.dismissVideoOffer() },
                            modifier = Modifier.weight(1f),
                            variant = GlassButtonVariant.SecondaryGlass
                        )
                        GlassButton(
                            text = "Download",
                            onClick = {
                                controller.acceptVideoOffer()
                                navigateTo(M1caScreen.DOWNLOADS)
                            },
                            modifier = Modifier.weight(1f),
                            glyph = IconsaxGlyph.DOWNLOAD,
                            variant = GlassButtonVariant.PrimaryWhite
                        )
                    }
                }
            }

            // Per-Site Permission Prompt Modal (Camera / Microphone / Location) with Android runtime permission request
            val permPrompt = controller.permissionPrompt
            var permRememberChoice by remember(permPrompt) { mutableStateOf(true) }
            val runtimePermLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestMultiplePermissions()
            ) { results ->
                val cur = controller.permissionPrompt ?: return@rememberLauncherForActivityResult
                val granted = if (cur.resource == SitePermissions.Resource.LOCATION) {
                    results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                        results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
                } else {
                    results.values.isNotEmpty() && results.values.all { it }
                }
                if (granted) {
                    controller.allowPermissionPrompt(remember = permRememberChoice)
                } else {
                    controller.denyPermissionPrompt(remember = false)
                }
            }
            if (permPrompt != null) {
                val neededAndroidPerms = remember(permPrompt) {
                    buildSet {
                        when (permPrompt.resource) {
                            SitePermissions.Resource.CAMERA -> add(Manifest.permission.CAMERA)
                            SitePermissions.Resource.MICROPHONE -> add(Manifest.permission.RECORD_AUDIO)
                            SitePermissions.Resource.LOCATION -> {
                                add(Manifest.permission.ACCESS_FINE_LOCATION)
                                add(Manifest.permission.ACCESS_COARSE_LOCATION)
                            }
                        }
                        if (PermissionRequest.RESOURCE_VIDEO_CAPTURE in permPrompt.webResources) {
                            add(Manifest.permission.CAMERA)
                        }
                        if (PermissionRequest.RESOURCE_AUDIO_CAPTURE in permPrompt.webResources) {
                            add(Manifest.permission.RECORD_AUDIO)
                        }
                    }.toList()
                }
                val permTitle = when (permPrompt.resource) {
                    SitePermissions.Resource.CAMERA -> "Allow Camera?"
                    SitePermissions.Resource.MICROPHONE -> "Allow Microphone?"
                    SitePermissions.Resource.LOCATION -> "Allow Location?"
                }
                val permDesc = when (permPrompt.resource) {
                    SitePermissions.Resource.CAMERA -> "${permPrompt.host} wants to use your camera."
                    SitePermissions.Resource.MICROPHONE -> "${permPrompt.host} wants to use your microphone."
                    SitePermissions.Resource.LOCATION -> "${permPrompt.host} wants to know your location."
                }
                GlassModal(
                    title = permTitle,
                    subtitle = permDesc,
                    onDismiss = { controller.denyPermissionPrompt(remember = false) }
                ) {
                    GlassToggle(
                        checked = permRememberChoice,
                        onCheckedChange = { permRememberChoice = it },
                        title = "Remember for ${permPrompt.host}",
                        subtitle = "Manage anytime in Settings → Website Permissions"
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        GlassButton(
                            text = "Deny",
                            onClick = { controller.denyPermissionPrompt(remember = permRememberChoice) },
                            modifier = Modifier.weight(1f),
                            variant = GlassButtonVariant.SecondaryGlass
                        )
                        GlassButton(
                            text = "Allow",
                            onClick = {
                                val missing = neededAndroidPerms.filter {
                                    ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
                                }
                                val hasLocationAlready = permPrompt.resource == SitePermissions.Resource.LOCATION && (
                                    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                                        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                                    )
                                if (missing.isEmpty() || hasLocationAlready) {
                                    controller.allowPermissionPrompt(remember = permRememberChoice)
                                } else {
                                    runtimePermLauncher.launch(missing.toTypedArray())
                                }
                            },
                            modifier = Modifier.weight(1f),
                            glyph = IconsaxGlyph.TICK_CIRCLE,
                            variant = GlassButtonVariant.PrimaryWhite
                        )
                    }
                }
            }

            // Encrypted Saved Login Capture Modal (AndroidKeyStore AES-256-GCM)
            val pendingLogin = controller.pendingSaveLogin
            if (pendingLogin != null) {
                var revealPass by remember(pendingLogin) { mutableStateOf(false) }
                GlassModal(
                    title = "Save Login?",
                    subtitle = "Encrypted locally with AndroidKeyStore AES-256-GCM for ${pendingLogin.host}.",
                    onDismiss = { controller.savePendingLogin(false) }
                ) {
                    Text(
                        text = "Account: ${pendingLogin.username.ifBlank { "(no username)" }}",
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (revealPass) pendingLogin.password else "•".repeat(pendingLogin.password.length.coerceIn(6, 16)),
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        GlassButton(
                            text = if (revealPass) "Hide" else "Show",
                            onClick = { revealPass = !revealPass },
                            variant = GlassButtonVariant.SecondaryGlass
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        GlassButton(
                            text = "Not Now",
                            onClick = { controller.savePendingLogin(false) },
                            modifier = Modifier.weight(1f),
                            variant = GlassButtonVariant.SecondaryGlass
                        )
                        GlassButton(
                            text = "Save",
                            onClick = { controller.savePendingLogin(true) },
                            modifier = Modifier.weight(1f),
                            glyph = IconsaxGlyph.LOCK,
                            variant = GlassButtonVariant.PrimaryWhite
                        )
                    }
                }
            }

            // URL Lookalike / Phishing Guard Warning Modal (§11 UrlGuard)
            val urlWarn = controller.urlWarning
            if (urlWarn != null) {
                GlassModal(
                    title = tr("Peringatan Link Mencurigakan", "Lookalike Link Warning"),
                    subtitle = urlWarn.note.ifBlank { tr("Domain ini terlihat mirip situs resmi dan berisiko phishing.", "This domain resembles a known brand and may be phishing.") },
                    onDismiss = {
                        controller.dismissUrlWarning()
                        pendingGuardedUrl = null
                    }
                ) {
                    Text(
                        text = urlWarn.host,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = JetBrainsMonoFamily,
                            color = M1caColors.Danger
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!urlWarn.matchedBrand.isNullOrBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = tr("Mirip merek: ${urlWarn.matchedBrand}", "Imitates brand: ${urlWarn.matchedBrand}"),
                            style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.Amber)
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        GlassButton(
                            text = tr("Tetap Buka", "Proceed Anyway"),
                            onClick = {
                                val target = pendingGuardedUrl
                                controller.dismissUrlWarning()
                                pendingGuardedUrl = null
                                if (!target.isNullOrBlank()) {
                                    controller.loadInputInActiveTab(target)
                                    navigateTo(M1caScreen.BROWSER_VIEW)
                                }
                            },
                            modifier = Modifier.weight(1f),
                            variant = GlassButtonVariant.Danger
                        )
                        GlassButton(
                            text = tr("Kembali Aman", "Stay Safe"),
                            onClick = {
                                controller.dismissUrlWarning()
                                pendingGuardedUrl = null
                            },
                            modifier = Modifier.weight(1f),
                            glyph = IconsaxGlyph.SHIELD_TICK,
                            variant = GlassButtonVariant.PrimaryWhite
                        )
                    }
                }
            }

            // Smart External App Confirmation Modal
            val extUri = controller.pendingExternalUri
            if (extUri != null) {
                GlassModal(
                    title = "Open External App?",
                    subtitle = "This webpage wants to launch another app on your device.",
                    onDismiss = { controller.pendingExternalUri = null }
                ) {
                    Text(
                        text = extUri,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily, color = M1caColors.SkyBlue),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        GlassButton("Block", { controller.pendingExternalUri = null }, Modifier.weight(1f), variant = GlassButtonVariant.SecondaryGlass)
                        GlassButton("Allow Once", { controller.launchPendingExternalUri() }, Modifier.weight(1f), variant = GlassButtonVariant.PrimaryWhite)
                    }
                }
            }
        }
    }
}
