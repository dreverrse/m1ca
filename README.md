# Liquid Obsidian — AI Browser

**Browse freely. Think smarter.**

A futuristic, minimalist, ultra-lightweight Android AI Browser built with **Kotlin + Jetpack Compose**, **Balanced Glassmorphism** (deep obsidian black `#050608`, frosted glass surfaces with API-level blur fallback, subtle white borders, Ice Blue `#7DD3FC` interactive accents), and a hardened native Android WebView privacy core.

## Design System & Components
- **Design Tokens**: `ObsidianColors`, `ObsidianSpacing`, `ObsidianRadius`, `FrostedGlassContainer` (API 31+ backdrop blur + clean frosted fallback on API 26–30), `LiquidObsidianTheme`, `ObsidianIcons`.
- **13 Reusable Components**:
  `GlassCard`, `GlassCapsule`, `GlassSearchBar`, `GlassBottomSheet`, `FloatingNavigation` (Home, Explore, AI Agent, Library, Settings), `AIAgentComposer`, `AIMessageBubble`, `BrowserToolbar`, `BrowserTabCard`, `PrivacyStatusCard`, `GlassModal`, `GlassToggle`, `GlassButton`.

## All 24 Functional Screens
1. Splash · 2. Welcome · 3. AI Browser Onboarding · 4. AI Agent Onboarding · 5. Privacy Onboarding · 6. Get Started
7. Home · 8. Browser View · 9. Search & Suggestions · 10. Tab Manager
11. AI Chat · 12. Agent Mode · 13. Research Mode · 14. Page Summary · 15. Agent Tasks
16. Privacy Dashboard · 17. AdBlock Settings · 18. Website Permissions
19. Bookmarks · 20. History (Ephemeral RAM-only) · 21. Downloads · 22. Reader Mode
23. Settings · 24. Premium

## Privacy & Lightweight Core
- **300+ Domain Ad & Tracker Blocker** (`shouldInterceptRequest`) + Custom Block/Allowlist + Cosmetic Filter + URL Tracking Stripper.
- **HTTPS-Only Mode**, strict SSL validation, Third-Party Cookie blocking, Pop-up & Autoplay blocking, Anti-Fingerprinting (reduced generic UA, Canvas/WebGL noise, WebRTC IP leak block, `DNT: 1`, `Sec-GPC: 1`), `WebView.MetricsOptOut`, and `X-Requested-With` stripping.
- **Ephemeral Auto-Wipe** on exit/swipe-from-Recents + one-tap Burn button + Anti-Screenshot (`FLAG_SECURE`).
- **Hybrid On-Device AI**: Live DOM Page Summary, Reader Mode, Agent Mode, Research Mode & AI Chat work 100% locally with zero API keys (optional BYOK OpenAI-compatible endpoint in Settings).
