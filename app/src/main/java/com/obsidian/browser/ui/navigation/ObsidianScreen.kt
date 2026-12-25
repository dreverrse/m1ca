package com.obsidian.browser.ui.navigation

import com.obsidian.browser.ui.components.NavTab

/**
 * All 24 screens defined in the Liquid Obsidian AI Browser specification.
 */
enum class ObsidianScreen(
    val navTab: NavTab?,
    val showFloatingNav: Boolean
) {
    // 1–6: Onboarding flow
    SPLASH(null, false),
    WELCOME(null, false),
    AI_BROWSER_ONBOARDING(null, false),
    AI_AGENT_ONBOARDING(null, false),
    PRIVACY_ONBOARDING(null, false),
    GET_STARTED(null, false),

    // 7–10: Core Browser
    HOME(NavTab.HOME, true),
    BROWSER_VIEW(NavTab.EXPLORE, true),
    SEARCH_SUGGESTIONS(NavTab.HOME, false),
    TAB_MANAGER(NavTab.LIBRARY, true),

    // 11–15: AI Workspace
    AI_CHAT(NavTab.AI_AGENT, true),
    AGENT_MODE(NavTab.AI_AGENT, true),
    RESEARCH_MODE(NavTab.AI_AGENT, true),
    PAGE_SUMMARY(NavTab.AI_AGENT, true),
    AGENT_TASKS(NavTab.AI_AGENT, true),

    // 16–18: Privacy Center
    PRIVACY_DASHBOARD(NavTab.SETTINGS, true),
    ADBLOCK_SETTINGS(NavTab.SETTINGS, true),
    WEBSITE_PERMISSIONS(NavTab.SETTINGS, true),

    // 19–22: Library & Reader
    BOOKMARKS(NavTab.LIBRARY, true),
    HISTORY(NavTab.LIBRARY, true),
    DOWNLOADS(NavTab.LIBRARY, true),
    READER_MODE(NavTab.LIBRARY, true),

    // 23–24: Settings & Premium
    SETTINGS(NavTab.SETTINGS, true),
    PREMIUM(NavTab.SETTINGS, true)
}
