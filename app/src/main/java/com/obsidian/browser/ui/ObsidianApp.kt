package com.obsidian.browser.ui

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
import com.obsidian.browser.browser.ObsidianBrowserController
import com.obsidian.browser.design.LiquidObsidianTheme
import com.obsidian.browser.design.ObsidianColors
import com.obsidian.browser.ui.components.FloatingNavigation
import com.obsidian.browser.ui.components.NavTab
import com.obsidian.browser.ui.navigation.ObsidianScreen
import com.obsidian.browser.ui.screens.AdBlockSettingsScreen
import com.obsidian.browser.ui.screens.AgentModeScreen
import com.obsidian.browser.ui.screens.AgentTasksScreen
import com.obsidian.browser.ui.screens.AiAgentOnboardingScreen
import com.obsidian.browser.ui.screens.AiBrowserOnboardingScreen
import com.obsidian.browser.ui.screens.AiChatScreen
import com.obsidian.browser.ui.screens.BookmarksScreen
import com.obsidian.browser.ui.screens.BrowserViewScreen
import com.obsidian.browser.ui.screens.DownloadsScreen
import com.obsidian.browser.ui.screens.GetStartedScreen
import com.obsidian.browser.ui.screens.HistoryScreen
import com.obsidian.browser.ui.screens.HomeScreen
import com.obsidian.browser.ui.screens.PageSummaryScreen
import com.obsidian.browser.ui.screens.PremiumScreen
import com.obsidian.browser.ui.screens.PrivacyDashboardScreen
import com.obsidian.browser.ui.screens.PrivacyOnboardingScreen
import com.obsidian.browser.ui.screens.ReaderModeScreen
import com.obsidian.browser.ui.screens.ResearchModeScreen
import com.obsidian.browser.ui.screens.SearchSuggestionsScreen
import com.obsidian.browser.ui.screens.SettingsScreen
import com.obsidian.browser.ui.screens.SplashScreen
import com.obsidian.browser.ui.screens.TabManagerScreen
import com.obsidian.browser.ui.screens.WebsitePermissionsScreen
import com.obsidian.browser.ui.screens.WelcomeScreen

@Composable
fun LiquidObsidianApp(
    controller: ObsidianBrowserController,
    initialExternalUrl: String?,
    onExitApp: () -> Unit
) {
    LiquidObsidianTheme {
        var currentScreen by remember {
            mutableStateOf(
                if (!initialExternalUrl.isNullOrBlank()) ObsidianScreen.BROWSER_VIEW
                else ObsidianScreen.SPLASH
            )
        }
        val backStack = remember { mutableStateListOf<ObsidianScreen>() }

        fun navigateTo(target: ObsidianScreen, clearStack: Boolean = false) {
            if (target == currentScreen) return
            if (clearStack) {
                backStack.clear()
            } else if (currentScreen != ObsidianScreen.SPLASH) {
                backStack.add(currentScreen)
                if (backStack.size > 20) backStack.removeAt(0)
            }
            currentScreen = target
        }

        fun goBackOrExit() {
            if (currentScreen == ObsidianScreen.BROWSER_VIEW) {
                if (controller.isFindBarVisible) {
                    controller.closeFindInPage()
                    return
                }
                if (controller.goBack()) return
            }
            if (backStack.isNotEmpty()) {
                currentScreen = backStack.removeAt(backStack.lastIndex)
            } else if (currentScreen != ObsidianScreen.HOME && currentScreen.showFloatingNav) {
                currentScreen = ObsidianScreen.HOME
            } else {
                onExitApp()
            }
        }

        fun openUrlInExplore(rawInput: String) {
            controller.loadInputInActiveTab(rawInput)
            navigateTo(ObsidianScreen.BROWSER_VIEW)
        }

        BackHandler(enabled = true) {
            goBackOrExit()
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianColors.DeepBlack)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            AnimatedContent(
                targetState = currentScreen,
                transitionSpec = {
                    fadeIn(animationSpec = tween(180)) togetherWith fadeOut(animationSpec = tween(140))
                },
                label = "screenTransition",
                modifier = Modifier.fillMaxSize()
            ) { screen ->
                when (screen) {
                    ObsidianScreen.SPLASH -> SplashScreen(
                        onFinished = {
                            val next = if (controller.config.onboardingCompleted) {
                                ObsidianScreen.HOME
                            } else {
                                ObsidianScreen.WELCOME
                            }
                            navigateTo(next, clearStack = true)
                        }
                    )

                    ObsidianScreen.WELCOME -> WelcomeScreen(
                        onNext = { navigateTo(ObsidianScreen.AI_BROWSER_ONBOARDING) },
                        onSkip = {
                            controller.config.onboardingCompleted = true
                            navigateTo(ObsidianScreen.HOME, clearStack = true)
                        }
                    )

                    ObsidianScreen.AI_BROWSER_ONBOARDING -> AiBrowserOnboardingScreen(
                        onNext = { navigateTo(ObsidianScreen.AI_AGENT_ONBOARDING) },
                        onBack = { goBackOrExit() }
                    )

                    ObsidianScreen.AI_AGENT_ONBOARDING -> AiAgentOnboardingScreen(
                        onNext = { navigateTo(ObsidianScreen.PRIVACY_ONBOARDING) },
                        onBack = { goBackOrExit() }
                    )

                    ObsidianScreen.PRIVACY_ONBOARDING -> PrivacyOnboardingScreen(
                        onNext = { navigateTo(ObsidianScreen.GET_STARTED) },
                        onBack = { goBackOrExit() }
                    )

                    ObsidianScreen.GET_STARTED -> GetStartedScreen(
                        controller = controller,
                        onLaunch = { navigateTo(ObsidianScreen.HOME, clearStack = true) },
                        onBack = { goBackOrExit() }
                    )

                    ObsidianScreen.HOME -> HomeScreen(
                        controller = controller,
                        onNavigate = { navigateTo(it) },
                        onOpenUrl = { openUrlInExplore(it) }
                    )

                    ObsidianScreen.BROWSER_VIEW -> BrowserViewScreen(
                        controller = controller,
                        onNavigate = { navigateTo(it) },
                        onOpenUrl = { openUrlInExplore(it) }
                    )

                    ObsidianScreen.SEARCH_SUGGESTIONS -> SearchSuggestionsScreen(
                        controller = controller,
                        onOpenUrl = { openUrlInExplore(it) },
                        onAskAi = { prompt ->
                            controller.sendAiChat(prompt)
                            navigateTo(ObsidianScreen.AI_CHAT)
                        },
                        onBack = { goBackOrExit() }
                    )

                    ObsidianScreen.TAB_MANAGER -> TabManagerScreen(
                        controller = controller,
                        onOpenBrowser = { navigateTo(ObsidianScreen.BROWSER_VIEW) },
                        onNavigate = { navigateTo(it) }
                    )

                    ObsidianScreen.AI_CHAT -> AiChatScreen(
                        controller = controller,
                        onNavigate = { navigateTo(it) },
                        onOpenUrl = { openUrlInExplore(it) }
                    )

                    ObsidianScreen.AGENT_MODE -> AgentModeScreen(
                        controller = controller,
                        onNavigate = { navigateTo(it) }
                    )

                    ObsidianScreen.RESEARCH_MODE -> ResearchModeScreen(
                        controller = controller,
                        onNavigate = { navigateTo(it) },
                        onOpenUrl = { openUrlInExplore(it) }
                    )

                    ObsidianScreen.PAGE_SUMMARY -> PageSummaryScreen(
                        controller = controller,
                        onNavigate = { navigateTo(it) }
                    )

                    ObsidianScreen.AGENT_TASKS -> AgentTasksScreen(
                        controller = controller,
                        onNavigate = { navigateTo(it) },
                        onOpenUrl = { openUrlInExplore(it) }
                    )

                    ObsidianScreen.PRIVACY_DASHBOARD -> PrivacyDashboardScreen(
                        controller = controller,
                        onNavigate = { navigateTo(it) },
                        onBack = { goBackOrExit() }
                    )

                    ObsidianScreen.ADBLOCK_SETTINGS -> AdBlockSettingsScreen(
                        controller = controller,
                        onBack = { goBackOrExit() }
                    )

                    ObsidianScreen.WEBSITE_PERMISSIONS -> WebsitePermissionsScreen(
                        controller = controller,
                        onBack = { goBackOrExit() }
                    )

                    ObsidianScreen.BOOKMARKS -> BookmarksScreen(
                        controller = controller,
                        onNavigate = { navigateTo(it) },
                        onOpenUrl = { openUrlInExplore(it) }
                    )

                    ObsidianScreen.HISTORY -> HistoryScreen(
                        controller = controller,
                        onNavigate = { navigateTo(it) },
                        onOpenUrl = { openUrlInExplore(it) }
                    )

                    ObsidianScreen.DOWNLOADS -> DownloadsScreen(
                        controller = controller,
                        onNavigate = { navigateTo(it) },
                        onOpenUrl = { openUrlInExplore(it) }
                    )

                    ObsidianScreen.READER_MODE -> ReaderModeScreen(
                        controller = controller,
                        onNavigate = { navigateTo(it) }
                    )

                    ObsidianScreen.SETTINGS -> SettingsScreen(
                        controller = controller,
                        onNavigate = { navigateTo(it) }
                    )

                    ObsidianScreen.PREMIUM -> PremiumScreen(
                        controller = controller,
                        onBack = { goBackOrExit() }
                    )
                }
            }

            // Signature Floating Glass Capsule Navigation (Home | Explore | AI Agent | Library | Settings)
            if (currentScreen.showFloatingNav) {
                val activeTab = currentScreen.navTab ?: NavTab.HOME
                FloatingNavigation(
                    activeTab = activeTab,
                    onSelect = { tab ->
                        val dest = when (tab) {
                            NavTab.HOME -> ObsidianScreen.HOME
                            NavTab.EXPLORE -> ObsidianScreen.BROWSER_VIEW
                            NavTab.AI_AGENT -> ObsidianScreen.AI_CHAT
                            NavTab.LIBRARY -> ObsidianScreen.BOOKMARKS
                            NavTab.SETTINGS -> ObsidianScreen.SETTINGS
                        }
                        navigateTo(dest)
                    },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }
    }
}
