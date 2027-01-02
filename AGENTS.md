# m1ca Engineering, Design & Motion Rules

`m1ca` is a Rust + Kotlin + Jetpack Compose Android AI Browser (`com.m1ca.browser`, `minSdk = 26`, `compileSdk = 34`, locked 60–120fps). Every UI and agent change must obey these rules, synthesized from **Transitions.dev**, **Libraries.dev**, **affectUI**, **OpenUI**, **Arc UI**, and **BoardUI**, alongside m1ca's strict privacy architecture.

## 1. Semantic Tokens & Surface Discipline (Arc UI + BoardUI)

- **Semantic tokens only.** Always style with `M1caColors.*`, `M1caSpacing.*`, `M1caRadius.*`, and `MaterialTheme.typography.*`. Never hardcode raw hex palette colors inside screens or components.
- **Dark and light parity.** Every component must read cleanly in both `LightM1caPalette`, `DarkM1caPalette`, and custom `AiThemeEngine` palettes without per-screen `if (isDark)` color hacks.
- **Concentric corner radii.** For nested rounded surfaces, compute the inner radius with `M1caRadius.concentric(outer, padding)` so corners nest cleanly.
- **Copy rules.** Use sentence case for headings, section labels, and buttons. Avoid ALL-CAPS eyebrow kickers and decorative gradients/glows on static surfaces.
- **Every state designed.** Handle empty, loading, success, error, disabled, dark mode, and narrow phone widths before finishing.

## 2. Motion Token Scale & Asymmetry (Transitions.dev + Transitions Polish + Transitions DS)

All animations live in `com.m1ca.browser.design.M1caMotionTokens`:

| Token | Value | Usage |
| --- | --- | --- |
| `DURATION_STAGGER` | `40ms` | Per-item stagger offset (cap total stagger < 300ms) |
| `DURATION_MICRO` | `80ms` | Intent delay, path-draw beat, shake segment |
| `DURATION_QUICK` | `150ms` | Modal/dropdown close, color/state swap, hover/press |
| `DURATION_FAST` | `250ms` | Modal/dropdown open, sliding tabs, page transitions, icon swap |
| `DURATION_MEDIUM` | `350ms` | Panel/sheet/toast close |
| `DURATION_SLOW` | `400ms` | Panel open, skeleton reveal, generation scan |
| `DURATION_VERY_SLOW` | `500ms` | Splash / emphasis moments |

- **Open/close asymmetry.** Opens invite (`DURATION_FAST` 250ms); closes get out of the way (`DURATION_QUICK` 150ms). Never bounce a close.
- **Default curve.** Use `M1caMotionTokens.EaseSmoothOut` (`CubicBezierEasing(0.22f, 1f, 0.36f, 1f)`), `snappySpring()` for presses, and `morphSpring()` for sliding indicators (`M1caSegmentedControl`, dock active dot).
- **Reduced motion.** Always check `rememberReducedMotion()` (reads `Settings.Global.ANIMATOR_DURATION_SCALE == 0f`) and skip decorative motion when enabled.
- **Reusable primitives.** Use `M1caShimmerText`, `M1caSuccessCheck`, `M1caAnimatedCopyButton`, `M1caMatrixLoader`, `M1caSegmentedControl`, `M1caSkeletonBar`, and `Modifier.m1caErrorShake` instead of hand-rolling ad-hoc animations.

## 3. AI Visual Effects Placement Rules (Libraries.dev)

Native Jetpack Compose GPU/Canvas implementations live in `com.m1ca.browser.ui.components.M1caAiEffects`:

- **Waits under 2s:** Show nothing (no orb, no beam).
- **Waits >= 2s:** Show `M1caThinkingOrb` (tuned sizes `20.dp` inline or `56.dp`–`64.dp` avatar) paired with `M1caShimmerText` inside `AgentThinkingPanel`. Pick the exact state matching the real activity (`WORKING`, `SEARCHING`, `SOLVING`, `LISTENING`, `CONNECTING`, `WEAVING`, `COMPOSING`, `BREATHING`, `SHAPING`).
- **Waits > 3s / active AI composer:** Wrap the active composer in `M1caBorderBeam(active = isBusy, variant = ROTATE)`. For active search inputs use `M1caBorderBeamVariant.LINE`.
- **Never stack effects.** Never place two animated effects on the same or neighboring elements. When `active = false`, `M1caBorderBeam` renders zero layers.

## 4. Agent UI & Generative UI (affectUI + OpenUI)

- **Real state only.** Wire `AgentThinkingPanel`, `ToolTrailCard`, and `MessageActionsBar` strictly to real app events and live elapsed time. Never fabricate fake progress steps.
- **Quiet colors & zero layout jump.** Keep summaries and counters muted; color belongs strictly on status indicators and active accents. Keep controls fixed-height across state swaps (`M1caAnimatedCopyButton` swaps Copy -> Check in place).
- **Generative UI (`com.m1ca.browser.ai.M1caGenUi`).** Assistant replies are parsed via `M1caGenUiParser.parse(text, meta)` and rendered through `M1caGenUiRenderer` into native Compose cards (`MetricRowBlock`, `CalloutBlock`, `ToolTrailBlock`, `ChecklistBlock`, `SourceListBlock`, `TableBlock`, `ActionRowBlock`). Malformed or plain replies always fall back safely to `ProseBlock`.

## 5. Privacy & Build Guardrails (Hard CI Gates)

- **RequestGate Privacy Gate.** Never add `.openConnection(` or `HttpURLConnection(` outside the 8 sanctioned files listed in `.gitlab-ci.yml` / `.github/workflows/android.yml`. All AI traffic must route through `M1caAiEngine` -> `RequestGate` -> `AuditLog`.
- **Rust core & tests.** Keep `rust/m1ca-core` passing `cargo test` and Kotlin JVM tests passing `gradle :app:testDebugUnitTest :app:assembleRelease`.
