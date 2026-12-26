package com.m1ca.browser.ui.navigation

import com.m1ca.browser.ui.components.M1caNavTab

enum class M1caScreen(
    val navTab: M1caNavTab?,
    val showFloatingNav: Boolean
) {
    // Onboarding flow
    SPLASH(null, false),
    WELCOME(null, false),
    BROWSER_ONBOARDING(null, false),
    AGENT_ONBOARDING(null, false),
    PRIVACY_ONBOARDING(null, false),
    GET_STARTED(null, false),

    // Core Browser & Split-View
    HOME(M1caNavTab.HOME, true),
    BROWSER_VIEW(M1caNavTab.EXPLORE, true),
    SPLIT_VIEW(M1caNavTab.EXPLORE, false),
    TAB_MANAGER(M1caNavTab.DOWNLOADS, true),

    // Dedicated AI & X-Ray Workspace
    AI_CHAT(M1caNavTab.AGENT, true),
    AI_THEME_STUDIO(M1caNavTab.AGENT, true),
    AGENT_MODE(M1caNavTab.AGENT, true),
    RESEARCH_MODE(M1caNavTab.AGENT, true),
    PAGE_SUMMARY(M1caNavTab.AGENT, true),
    AGENT_TASKS(M1caNavTab.AGENT, true),
    PAGE_XRAY(M1caNavTab.EXPLORE, false),

    // Dedicated Privacy Center
    PRIVACY_DASHBOARD(M1caNavTab.SETTINGS, true),
    ADBLOCK_SETTINGS(M1caNavTab.SETTINGS, false),
    WEBSITE_PERMISSIONS(M1caNavTab.SETTINGS, false),

    // Downloads & Library
    DOWNLOADS(M1caNavTab.DOWNLOADS, true),
    BOOKMARKS(M1caNavTab.DOWNLOADS, true),
    KNOWLEDGE_CARDS(M1caNavTab.DOWNLOADS, true),
    HISTORY(M1caNavTab.DOWNLOADS, true),
    READER_MODE(M1caNavTab.DOWNLOADS, false),

    // Settings
    SETTINGS(M1caNavTab.SETTINGS, true)
}
