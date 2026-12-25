package com.m1ca.browser.ui.navigation

import com.m1ca.browser.ui.components.M1caNavTab

/**
 * Clean, dedicated pages across m1ca Browser.
 * Features that benefit from focused layouts each have their own dedicated screen.
 */
enum class M1caScreen(
    val navTab: M1caNavTab?,
    val showFloatingNav: Boolean
) {
    // Onboarding flow (styled after reference)
    SPLASH(null, false),
    WELCOME(null, false),
    BROWSER_ONBOARDING(null, false),
    AGENT_ONBOARDING(null, false),
    PRIVACY_ONBOARDING(null, false),
    GET_STARTED(null, false),

    // Core Browser + Dedicated Unique Pages
    HOME(M1caNavTab.HOME, true),
    BROWSER_VIEW(M1caNavTab.EXPLORE, true),
    SPLIT_VIEW(M1caNavTab.EXPLORE, false),
    SEARCH_SUGGESTIONS(M1caNavTab.HOME, false),
    TAB_MANAGER(M1caNavTab.LIBRARY, true),

    // Dedicated AI & Intelligence Workspace
    AI_CHAT(M1caNavTab.AGENT, true),
    AGENT_MODE(M1caNavTab.AGENT, true),
    RESEARCH_MODE(M1caNavTab.AGENT, true),
    PAGE_SUMMARY(M1caNavTab.AGENT, true),
    AGENT_TASKS(M1caNavTab.AGENT, true),
    PAGE_XRAY(M1caNavTab.EXPLORE, false),

    // Dedicated Privacy Center
    PRIVACY_DASHBOARD(M1caNavTab.SETTINGS, true),
    ADBLOCK_SETTINGS(M1caNavTab.SETTINGS, false),
    WEBSITE_PERMISSIONS(M1caNavTab.SETTINGS, false),

    // Dedicated Library & Reading Pages
    BOOKMARKS(M1caNavTab.LIBRARY, true),
    HISTORY(M1caNavTab.LIBRARY, true),
    DOWNLOADS(M1caNavTab.LIBRARY, true),
    READER_MODE(M1caNavTab.LIBRARY, false),

    // Settings & m1ca Pro
    SETTINGS(M1caNavTab.SETTINGS, true),
    M1CA_PRO(M1caNavTab.SETTINGS, false)
}
