package com.m1ca.browser.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.m1ca.browser.browser.M1caBrowserController
import com.m1ca.browser.design.M1caColors
import com.m1ca.browser.design.M1caTheme
import com.m1ca.browser.ui.components.FloatingNavigation
import com.m1ca.browser.ui.components.M1caNavTab
import com.m1ca.browser.ui.navigation.M1caScreen
import com.m1ca.browser.ui.screens.AdBlockSettingsScreen
import com.m1ca.browser.ui.screens.AgentModeScreen
import com.m1ca.browser.ui.screens.AgentOnboardingScreen
import com.m1ca.browser.ui.screens.AgentTasksScreen
import com.m1ca.browser.ui.screens.AiChatScreen
import com.m1ca.browser.ui.screens.BookmarksScreen
import com.m1ca.browser.ui.screens.BrowserOnboardingScreen
import com.m1ca.browser.ui.screens.BrowserViewScreen
import com.m1ca.browser.ui.screens.DownloadsScreen
import com.m1ca.browser.ui.screens.GetStartedScreen
import com.m1ca.browser.ui.screens.HistoryScreen
import com.m1ca.browser.ui.screens.HomeScreen
import com.m1ca.browser.ui.screens.M1caProScreen
import com.m1ca.browser.ui.screens.PageSummaryScreen
import com.m1ca.browser.ui.screens.PageXRayScreen
import com.m1ca.browser.ui.screens.PrivacyDashboardScreen
import com.m1ca.browser.ui.screens.PrivacyOnboardingScreen
import com.m1ca.browser.ui.screens.ReaderModeScreen
import com.m1ca.browser.ui.screens.ResearchModeScreen
import com.m1ca.browser.ui.screens.SearchSuggestionsScreen
import com.m1ca.browser.ui.screens.SettingsScreen
import com.m1ca.browser.ui.screens.SplashScreen
import com.m1ca.browser.ui.screens.SplitViewScreen
import com.m1ca.browser.ui.screens.TabManagerScreen
import com.m1ca.browser.ui.screens.WebsitePermissionsScreen
import com.m1ca.browser.ui.screens.WelcomeScreen

@Composable
fun M1caApp(
    controller: M1caBrowserController,
    initialExternalUrl: String?,
    onExitApp: () -> Unit
) {
    M1caTheme {
        var currentScreen by remember {
            mutableStateOf(
                if (!initialExternalUrl.isNullOrBlank()) M1caScreen.BROWSER_VIEW else M1caScreen.SPLASH
            )
        }
        val backStack = remember { mutableStateListOf<M1caScreen>() }

        fun navigateTo(target: M1caScreen, clearStack: Boolean = false) {
            if (target == currentScreen) return
            if (clearStack) {
                backStack.clear()
            } else if (currentScreen != M1caScreen.SPLASH) {
                backStack.add(currentScreen)
                if (backStack.size > 24) backStack.removeAt(0)
            }
            currentScreen = target
        }

        fun goBackOrExit() {
            if (currentScreen == M1caScreen.BROWSER_VIEW) {
                if (controller.zapModeActive) {
                    controller.disableZapMode()
                    return
                }
                if (controller.isFindBarVisible) {
                    controller.closeFindInPage()
                    return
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
            controller.loadInputInActiveTab(rawInput)
            navigateTo(M1caScreen.BROWSER_VIEW)
        }

        BackHandler(enabled = true) { goBackOrExit() }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(M1caColors.Canvas)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            AnimatedContent(
                targetState = currentScreen,
                transitionSpec = {
                    fadeIn(tween(170)) togetherWith fadeOut(tween(130))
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
                        onSkip = {
                            controller.config.onboardingCompleted = true
                            navigateTo(M1caScreen.HOME, clearStack = true)
                        }
                    )
                    M1caScreen.BROWSER_ONBOARDING -> BrowserOnboardingScreen(
                        onNext = { navigateTo(M1caScreen.AGENT_ONBOARDING) },
                        onSkip = {
                            controller.config.onboardingCompleted = true
                            navigateTo(M1caScreen.HOME, clearStack = true)
                        }
                    )
                    M1caScreen.AGENT_ONBOARDING -> AgentOnboardingScreen(
                        onNext = { navigateTo(M1caScreen.PRIVACY_ONBOARDING) },
                        onSkip = {
                            controller.config.onboardingCompleted = true
                            navigateTo(M1caScreen.HOME, clearStack = true)
                        }
                    )
                    M1caScreen.PRIVACY_ONBOARDING -> PrivacyOnboardingScreen(
                        onNext = { navigateTo(M1caScreen.GET_STARTED) },
                        onSkip = {
                            controller.config.onboardingCompleted = true
                            navigateTo(M1caScreen.HOME, clearStack = true)
                        }
                    )
                    M1caScreen.GET_STARTED -> GetStartedScreen(
                        controller = controller,
                        onLaunch = { navigateTo(M1caScreen.HOME, clearStack = true) },
                        onBack = { goBackOrExit() }
                    )
                    M1caScreen.HOME -> HomeScreen(controller, ::navigateTo, ::openUrl)
                    M1caScreen.BROWSER_VIEW -> BrowserViewScreen(controller, ::navigateTo, ::openUrl)
                    M1caScreen.SPLIT_VIEW -> SplitViewScreen(controller) { goBackOrExit() }
                    M1caScreen.SEARCH_SUGGESTIONS -> SearchSuggestionsScreen(
                        controller = controller,
                        onOpenUrl = ::openUrl,
                        onAskAi = { prompt ->
                            controller.sendAiChat(prompt)
                            navigateTo(M1caScreen.AI_CHAT)
                        },
                        onBack = { goBackOrExit() }
                    )
                    M1caScreen.TAB_MANAGER -> TabManagerScreen(
                        controller = controller,
                        onOpenBrowser = { navigateTo(M1caScreen.BROWSER_VIEW) },
                        onNavigate = ::navigateTo
                    )
                    M1caScreen.AI_CHAT -> AiChatScreen(controller, ::navigateTo, ::openUrl)
                    M1caScreen.AGENT_MODE -> AgentModeScreen(controller, ::navigateTo)
                    M1caScreen.RESEARCH_MODE -> ResearchModeScreen(controller, ::navigateTo, ::openUrl)
                    M1caScreen.PAGE_SUMMARY -> PageSummaryScreen(controller, ::navigateTo)
                    M1caScreen.AGENT_TASKS -> AgentTasksScreen(controller, ::navigateTo, ::openUrl)
                    M1caScreen.PAGE_XRAY -> PageXRayScreen(
                        controller = controller,
                        onBack = { goBackOrExit() },
                        onOpenAdBlock = { navigateTo(M1caScreen.ADBLOCK_SETTINGS) }
                    )
                    M1caScreen.PRIVACY_DASHBOARD -> PrivacyDashboardScreen(controller, ::navigateTo) { goBackOrExit() }
                    M1caScreen.ADBLOCK_SETTINGS -> AdBlockSettingsScreen(controller) { goBackOrExit() }
                    M1caScreen.WEBSITE_PERMISSIONS -> WebsitePermissionsScreen(controller) { goBackOrExit() }
                    M1caScreen.BOOKMARKS -> BookmarksScreen(controller, ::navigateTo, ::openUrl)
                    M1caScreen.HISTORY -> HistoryScreen(controller, ::navigateTo, ::openUrl)
                    M1caScreen.DOWNLOADS -> DownloadsScreen(controller, ::navigateTo, ::openUrl)
                    M1caScreen.READER_MODE -> ReaderModeScreen(
                        controller = controller,
                        onBack = { goBackOrExit() },
                        onOpenSummary = { navigateTo(M1caScreen.PAGE_SUMMARY) },
                        onOpenExplore = { navigateTo(M1caScreen.BROWSER_VIEW) }
                    )
                    M1caScreen.SETTINGS -> SettingsScreen(controller, ::navigateTo)
                    M1caScreen.M1CA_PRO -> M1caProScreen(controller) { goBackOrExit() }
                }
            }

            if (currentScreen.showFloatingNav) {
                FloatingNavigation(
                    activeTab = currentScreen.navTab ?: M1caNavTab.HOME,
                    onSelect = { tab ->
                        val dest = when (tab) {
                            M1caNavTab.HOME -> M1caScreen.HOME
                            M1caNavTab.EXPLORE -> M1caScreen.BROWSER_VIEW
                            M1caNavTab.AGENT -> M1caScreen.AI_CHAT
                            M1caNavTab.LIBRARY -> M1caScreen.BOOKMARKS
                            M1caNavTab.SETTINGS -> M1caScreen.SETTINGS
                        }
                        navigateTo(dest)
                    },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }
    }
}
