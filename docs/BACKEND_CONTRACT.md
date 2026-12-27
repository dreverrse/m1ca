# m1ca Frontend ↔ Backend Contract

This document keeps the **Frontend / UI** (`app/src/main/java/com/m1ca/browser/ui/`, `design/`) and **Backend / Privacy / Rust Core** (`privacy/`, `download/`, `ai/`, `rust/`) 100% synchronized.

---

## 1. Security & Privacy Gate (Owned by Hermes Agent Backend)
Every outbound network call in the app goes through `RequestGate.decide(...)` and is recorded in `AuditLog`:
- **WebView**: `MAIN_FRAME` & `SUBRESOURCE` via `RequestGate` + Rust `BlocklistTrie` + cosmetic rules.
- **Downloads**: `TurboDownloadManager` enforces HTTPS-only via `RequestGate.RequestKind.DOWNLOAD` + optional SHA-256 verification (`PrivacyConfig.requireDownloadChecksum`).
- **Session Sandbox**: `SessionSandbox.WipeLevel` (`LIGHT`, `STANDARD`, `DEEP`) + `idleWipeMinutes` + `AuditLog.exportText()` surfaced in **Privacy Dashboard**.
- **BYOK AI Calls**: Only HTTPS endpoints pass `RequestGate.RequestKind.BYOK`. Hosts in `RequestGate.BYOK_ALLOWED_HOSTS` (`api.openai.com`, `api.anthropic.com`, `generativelanguage.googleapis.com`, `openrouter.ai`, `api.groq.com`, `api.mistral.ai`, `api.deepseek.com`, `api.together.xyz`, `api.fireworks.ai`) are pre-approved; any custom HTTPS host requires explicit per-session user confirmation (`PrivacyConfig.sessionConfirmedByokHosts`) with redacted payload preview (`M1caAiEngine.buildByokPayloadPreview`).

---

## 2. Multi-Provider AI Client (`AiProvider`)
Frontend supports switching providers seamlessly in **Settings → AI & Backend**:

| Provider | Endpoint | Auth Header | Default Model |
|---|---|---|---|
| **OpenAI** | `https://api.openai.com/v1/chat/completions` | `Authorization: Bearer <key>` | `gpt-4o-mini` |
| **Claude (Anthropic)** | `https://api.anthropic.com/v1/messages` | `x-api-key: <key>` + `anthropic-version: 2023-06-01` | `claude-3-5-haiku-latest` |
| **Gemini (Google)** | `https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent` | `x-goog-api-key: <key>` | `gemini-2.5-flash` |
| **OpenRouter** | `https://openrouter.ai/api/v1/chat/completions` | `Authorization: Bearer <key>` | `openai/gpt-4o-mini` |
| **Groq** | `https://api.groq.com/openai/v1/chat/completions` | `Authorization: Bearer <key>` | `llama-3.3-70b-versatile` |
| **DeepSeek** | `https://api.deepseek.com/v1/chat/completions` | `Authorization: Bearer <key>` | `deepseek-chat` |
| **Custom / Hermes** | User HTTPS URL (OpenAI-compatible `/v1/chat/completions`) | `Authorization: Bearer <key>` | User model |
| **On-Device** | Local Rust + Kotlin engine (no network) | None | Local |

---

## 3. AI Generative Theme Schema (`AiThemeEngine`)
When generating a custom browser theme from a user prompt, the AI returns a single JSON object (optionally inside a fenced code block) matching:

```json
{
  "name": "Kyoto Matcha",
  "isDark": false,
  "canvas": "#F4F6F0",
  "surface": "#FFFFFF",
  "surfaceSecondary": "#E7ECE0",
  "accent": "#4F772D",
  "textPrimary": "#182215",
  "textSecondary": "#5A6B53",
  "dockSurface": "#FFFFFF",
  "cornerRadiusDp": 18,
  "fontStyle": "sans"
}
```

### Frontend Validation Rules
- All colors must be valid 6-digit `#RRGGBB` hex values (solid colors only — zero gradients).
- `cornerRadiusDp` is clamped to `10..26`.
- `fontStyle` accepts `"sans"`, `"serif"`, or `"mono"`.
- Frontend automatically enforces minimum text/background contrast before applying the palette to `M1caColors` and updating Android system bar colors.
- Generated themes persist locally in `m1ca_ai_themes.json` (`AiThemeStore`) and can be switched or reset to Default Light/Dark at any time.

---

## 4. Ownership — two agents, one repo

The split is by directory, not by feature. Neither side edits the other's tree.

| Area | Paths | Owner |
|---|---|---|
| Frontend / UI | `ui/`, `design/`, `res/drawable/`, `res/mipmap-*/`, `res/values/` | Antigravity (`agy`) |
| Backend / Privacy / Rust | `privacy/`, `nativecore/`, `download/`, `data/`, `ai/`, `browser/`, `rust/`, `AndroidManifest.xml` | Hermes |
| Shared contract | `docs/BACKEND_CONTRACT.md`, controller public surface | append-only, both |

### Invariants the backend holds

1. **One door for the network.** Only five files may call `openConnection()` or construct an `HttpURLConnection`: `privacy/BlocklistUpdater.kt`, `privacy/PageDryRun.kt`, `download/TurboDownloadManager.kt`, `data/LiveFeedsEngine.kt`, `ai/M1caAiEngine.kt`. CI runs a grep gate on every push and fails if a sixth file appears. Every other request must go through `RequestGate.decide(...)`.
2. **The UI never opens a socket.** Not in a composable, not in a screen, not in a ViewModel.
3. **Native handle is a resource.** The Rust blocklist trie is compiled once behind an `Int` handle (`M1caRustCore.blocklistCreate`) and released when replaced. Never compile per request.
4. **Silence is failure.** Every native entry point returns `null` when the `.so` is missing and the Kotlin fallback takes over. `verifyNativeLibs` fails the CI build when `libm1ca_core.so` is absent for either ABI.

### Breaking-change rule

A symbol the UI references is a contract. Before renaming or removing anything the frontend calls, update this document in the same commit:

- every `controller.*` member used under `ui/`
- every `adBlockEngine.*` method used under `ui/`
- every `config.*` field read under `ui/`

Current count: 89 controller members, 8 engine methods, 9 config fields. A rename without a doc update is a broken build on the other side of the wall — the frontend session and this one do not share memory, only this file.

### When the UI needs a new backend capability

1. Frontend adds the call site and the symbol name it expects.
2. Backend implements it behind `RequestGate` (if it touches the network) and records it in `AuditLog`.
3. Add one line to sections 1–3 of this document.

No verbal handoff — if it is not in this file, it did not happen.

---

## 5. Trust surface — backend API ready for the UI

All of these are plain functions returning plain data; the UI only has to render them.

| Feature | Backend entry point | Shape |
|---|---|---|
| Block attribution | `AuditLog.Entry.rule`, `adBlockEngine.ruleFor(host)` | rule string, `""` when a heuristic matched rather than a rule |
| Session receipt | `AuditLog.verifyChain()`, `controller.sessionReceipt()`, `controller.auditChainVerified()` | `ChainCheck(valid, entries, truncatedAtHead, brokenAt)` |
| Redaction diff | `M1caAiEngine.redactionDiff(text)`, `buildRedactionDiffText(text)` | `RedactionDiff(before, after, urlsTrimmed, tokensMasked, truncated)` |
| Third-party map | `ThirdPartyMap.summaryFor(host)`, `controller.thirdPartySummaryForActiveTab()` | `Summary(pageHost, totalRequests, thirdPartyHosts, blockedHosts, rows)`; `Row(host, isThirdParty, blocked, count)` |
| Dry run | `PageDryRun.preview(url, config, engine)`, `controller.dryRunUrl(url) { report -> }` | `Report(url, totalResources, blocked, upgraded, consentNeeded, blockedHosts, error)` |
| Per-tab identity | `TabIdentity.saltFor(tabId)`, `TabIdentity.switchTo(tabId)` | salt is already folded into canvas noise; jar swap happens in `selectTab` |
| Inspect | `controller.activateInspectMode()`, `readInspectedElement { json }`, `inspectNetworkRows()`, `inspectConsole { json }`, `runConsoleExpression(e) { }` | element JSON: `tag,id,classes,width,height,top,left,position,display,zIndex,fontSize,color,background,text,src,path` |
| Click-ad shield | `PopupShield.buildJs(blockPopups, pageHost)` (injected in `onPageFinished`) | counter in `window.__m1caPopupBlocked`, read by `PopupShield.READ_COUNT_JS` |
| Stream ads | `StreamAdShield.buildJs(host)` (injected in `onPageFinished`) | YouTube: strips `adPlacements`/`playerAds` from `youtubei/v1/player` via fetch+XHR hooks, auto-skips, speeds/mutes the ad. Other streamers: skip-button click, HLS manifest ad-segment filtering. Counter in `window.__m1caAdBlocked`. |

Notes the UI can rely on:

- `AuditLog.Entry.rule` is filled only for `BLOCKED_BY_LIST`; heuristics leave it empty.
- `ChainCheck.truncatedAtHead == true` means the ring dropped old entries — not tampering.
- `TabIdentity.switchTo` must run before the incoming tab can issue a request (it is already called in `selectTab`).
- `PageDryRun` does real I/O on a background thread; never call `preview()` on the main thread.
- `PopupShield` only runs when `config.blockPopups` is on; it is independent of the CSS cosmetic filter.

---

## 6. All-in-One AI Chat File & Image Upload Contract (Frontend → Backend)

The unified `AiChatScreen` (`ui/screens/AiScreens.kt`) provides a `+` document/image picker via `ActivityResultContracts.OpenDocument`:
- Text/code files (`text/*`, JSON, Markdown, CSV, source files) are read up to 3,500 chars and embedded cleanly into `controller.sendAiChat(prompt)`.
- Images (`image/*`) and binary documents (e.g. PDF) display an instant local thumbnail/file preview chip and currently send `[Image attached: <name> (<mime>)]` + user prompt through `controller.sendAiChat(...)`.
- **Requested optional backend capability (Hermes)**: add a multimodal `controller.sendAiChatWithAttachment(prompt, mimeType, bytes)` entry point backed by OpenAI `image_url`, Anthropic `image` base64 block, and Gemini `inlineData` (gated by `RequestGate.RequestKind.BYOK` + `AuditLog`) when full binary Vision support is added.

**Done — Hermes:** `controller.sendAiChatWithAttachment(prompt, mimeType, bytes) { reply -> }` exists now. It runs on the background executor, answers on the main thread, and goes through `M1caAiEngine.callProviderWithAttachment` → the same BYOK gate, audit entry and 1.2 s rate limit as text chat. OpenAI-compatible gets `image_url` with a data URL, Claude an `image` base64 block, Gemini `inlineData`. Max 4 MB raw (`M1caAiEngine.MAX_ATTACHMENT_BYTES`); larger or empty input returns `""`.

---

## 7. DevTools-grade inspect (CDP) — backend half

`PageInspector` (page JS) stays what it is: element picker, console capture, gate rows. What desktop DevTools shows beyond that — DOM tree, computed style per node, runtime evaluation with return values — comes from Chrome DevTools Protocol, and the backend now speaks it: `privacy/DevToolsBridge.kt`.

Transport: `WebView.setWebContentsDebuggingEnabled(true)` → abstract socket `webview_devtools_remote_<pid>` → `GET /json/list` for the page path → WebSocket upgrade → JSON-RPC. Only Java/Kotlin APIs; no bridge, no reflection.

Controller surface for the UI:

| Call | Returns |
|---|---|
| `controller.enableDevTools()` | `Boolean` — opens the CDP socket. Call when the inspect sheet opens. |
| `controller.disableDevTools()` | closes socket, turns debugging off. Call when the sheet closes. |
| `controller.devToolsDomTree(maxDepth = 4)` | CDP node JSON (root) |
| `controller.devToolsComputedStyle(nodeId)` | array of `{name, value}` |
| `controller.devToolsEvaluate(expr)` | value as string |
| `controller.devToolsNetworkCookies()` | JSON array of cookie objects |

Security note the UI must respect: debugging is process-wide while on, so `disableDevTools()` on close is not optional. `DevToolsBridge.isEnabled` reports state.

---

## 8. DoH DNS tunnel (VpnService, DNS-only) — backend half

`privacy/DohDnsService.kt` (service declared in the manifest with `BIND_VPN_SERVICE`).

Consent flow the UI must drive once:

1. `val consent = controller.dohDnsConsentIntent()` — `null` means permission is already granted.
2. If non-null, launch it with an `ActivityResultLauncher<Intent>` and wait for `RESULT_OK`.
3. `controller.startDohDns()` — starts the tunnel; `controller.isDohDnsActive()` reports state.
4. `controller.stopDohDns()` — closes the tun and the loop.

Behaviour: interface `10.111.222.1/30`, DNS server `10.111.222.2`, route `/32` to it only, and `addAllowedApplication(packageName)` so no other app resolves through m1ca. IPv4/UDP port 53 packets are answered by POSTing the raw DNS message to `dns.google/dns-query`, falling back to `cloudflare-dns.com/dns-query`. Audit entries "VPN-DNS" on start, every 50 queries, and stop.

Limits: IPv4 DNS packets only (the tun advertises an IPv4 resolver, so that is what the OS emits); a system revoke (another VPN takes over) closes the tunnel via `onRevoke()`.

---

## 9. Session persistence, tab restore, video offer, APK install

- **Leaving the app no longer wipes the session.** `destroyAllOnExit()` saves the open tabs and keeps cookies; wiping is explicit only (`shredSession()` or `config.autoWipeOnBackground`). `TabIdentity.switchTo` no longer clears the jar on the first tab of a process.
- **Open tabs are persisted** to `config.openTabsJson` (`{"active": n, "tabs":[{url,title,space}]}`) at page finish and on tab close, and recreated in the controller init by `restoreOpenTabs()`. Max 12.
- **Video download offer.** `controller.videoOffer: VideoOffer?(url, host, title)` becomes non-null when a `.mp4/.m3u8/.webm/.mpd/.mov` URL is spotted — either in the DOM via `VideoDetector.scanJs()` or from a subresource request in `shouldInterceptRequest`. UI shows a popup while it is non-null; **Confirm** calls `controller.acceptVideoOffer()` (enqueues through `turboDownloader`, gate applies), **Not now** calls `controller.dismissVideoOffer()`. Duplicates per URL are ignored; a `blob:` source is skipped. An `.m3u8` is a playlist, not a muxed file — the popup may say so.
- **APK install.** `TurboDownloadManager.openFile` hands `.apk` to the system package installer; if `REQUEST_INSTALL_PACKAGES` (now declared) is not granted it opens `ACTION_MANAGE_UNKNOWN_APP_SOURCES` for m1ca first.

---

## 10. Site permissions, saved logins, tab freezing

**Per-site permissions** (`SitePermissions.kt`, prefs `m1ca_site_permissions`, keys `host|CAMERA|MICROPHONE|LOCATION`):

- `controller.permissionPrompt: PermissionPrompt?(host, resource, webResources)` — non-null while the UI should show the allow dialog. `webResources` is the WebView `PermissionRequest.resources` array (may be empty for LOCATION).
- `controller.allowPermissionPrompt(remember = true)` / `denyPermissionPrompt(remember)` — answers and stores the decision.
- `controller.sitePermission(host, resource)`, `setSitePermission(host, resource, allow)`, `resetSitePermissions(host)`.
- Manifest now declares CAMERA, RECORD_AUDIO, ACCESS_*_LOCATION. **UI caveat:** before allowing CAMERA/MIC/LOCATION the Activity must request the Android runtime permission; otherwise `grant()` is ignored by WebView. Location is also refused if the app does not hold the location permission.

**Saved logins** (`CredentialStore.kt` — AES-256-GCM key in AndroidKeyStore; `LoginFormJs.kt` — page scripts):

- `controller.loginSuggestions: List<Credential>(host, username, password)>` — filled on page finish only when the page has a password field and the store has a match. `controller.fillSavedLogin(cred)` fills username+password with native setters.
- `controller.pendingSaveLogin: PendingLogin?(host, username, password)` — set when a submit/click captured credentials the store does not know. `controller.savePendingLogin(true|false)`.
- `controller.deleteSavedLogin(host, username)`, `savedLoginsFor(host)`.

**Tab freezing:** background tabs beyond 4 live WebViews are destroyed (`tab.frozen = true`, URL kept) and rebuilt on `selectTab` via `thawTab()`. `BrowserTabItem.webView` is now `var`; UI must render from the tab's current `webView` each recomposition (not cache the old reference).

---

## 11. The deferred list, done

| Item | Status | Entry points |
|---|---|---|
| URL lookalike guard | done | `controller.guardNavigation(url)` → `Boolean`, `controller.urlWarning: UrlGuard.Verdict?(host, risk, matchedBrand, note)`, `dismissUrlWarning()` |
| Real containers | done | `containers()`, `createContainer(name, color, ephemeral)`, `deleteContainer(id)`, `assignActiveTabToContainer(id)`, `openInNewContainerTab(url, id)`; tab field `containerId` |
| Boosts (per-site CSS/JS) | done | `addBoost(host, css, js)`, `removeBoost(id)`, `setBoostEnabled(id, on)`, `boostsFor(host)`, `reapplyBoostsInActiveTab()` |
| Per-tab mute | done | `toggleMuteActiveTab(): Boolean`, `isActiveTabMuted()`; tab field `muted` |
| Download persistence | done | queue mirrored to `config.pendingDownloadsJson`, `resumePersistedQueue()` on init |
| Privacy report export | done | `controller.buildPrivacyReport(): String` |
| Reload / stop | done | `reloadActiveTab()`, `stopLoadingActiveTab()`, `isActiveTabLoading()` |
| Full tunnel VPN | **partial by design** | `tunnelConsentIntent()`, `startTunnel()`, `stopTunnel()`, `isTunnelActive()` |
| Account sync | **not implemented** — needs a server and an account; nothing was faked |
| WebExtension support | **not possible** on WebView |

**Full tunnel honesty:** `TunnelVpnService` holds the VPN slot, takes all IPv4 traffic, answers DNS through DoH and opens protected TCP sockets for outbound connections. It does not rewrite packets back into the tun (that needs full TCP sequence tracking); a half-done forwarder would corrupt streams, so that path is not shipped. Use it to hold the slot and observe connections, not as a proxy to a remote exit.

**System autofill (gap 2, done):** `privacy/M1caAutofillService.kt` is a real `android.service.autofill.AutofillService` backed by `CredentialStore`. Manifest declares it with `BIND_AUTOFILL_SERVICE` and `@xml/autofill_service`; it offers up to 3 datasets for a page's web domain, and `onSaveRequest` stores what the user submits. UI: `controller.autofillSettingsIntent()` opens the system screen where m1ca is picked as the autofill service (one-time, user choice). The in-page JS fill stays for fields autofill does not mark.

**Still not implemented:** account sync (needs a server) and WebExtension support (impossible on WebView).

**Frontend wired — Antigravity:**
- **Multimodal AI (§6)**: `AiChatScreen` now reads/compresses images & binary attachments asynchronously up to `M1caAiEngine.MAX_ATTACHMENT_BYTES` (4 MB) and dispatches via `controller.sendAiChatWithAttachment(...)` for OpenAI/Claude/Gemini/Hermes Vision while preserving text extraction for source/text files.
- **DevTools CDP (§7)**: `PageXRayScreen` → `DevTools` tab wires `enableDevTools`, `devToolsDomTree`, `devToolsComputedStyle` (filterable), `devToolsEvaluate` (CDP Runtime REPL with Page JS fallback), and `devToolsNetworkCookies`, with strict `disableDevTools()` cleanup on tab switch and `DisposableEffect.onDispose`.
- **Streaming Ad Shield (§5)**: `PageXRayScreen` reads `StreamAdShield.READ_COUNT_JS` (`window.__m1caAdBlocked`) and displays live YouTube/HLS shield status alongside `AdBlockSettingsScreen`.
- **Built-in DoH DNS Tunnel (§8)**: `SettingsScreen` & `PrivacyDashboardScreen` now wire `controller.dohDnsConsentIntent()` (via `ActivityResultContracts.StartActivityForResult`), `controller.startDohDns()`, `controller.stopDohDns()`, and live `controller.isDohDnsActive()` status.
- **Session Persistence, Video Offer & APK Install (§9)**:
  - `M1caApp` renders the `controller.videoOffer` download modal (`acceptVideoOffer` → opens Downloads, `dismissVideoOffer` → Not Now) with `.m3u8`/`.mpd` playlist caveat.
  - `DownloadsScreen` (`TurboDownloadCard`) displays an **"Install APK"** action for `.apk` downloads backed by `TurboDownloadManager.openFile` (`FileProvider` + installer).
  - `SettingsScreen` & `PrivacyDashboardScreen` reflect saved logins & restored open tabs status alongside `autoWipeOnBackground`.
- **Per-Site Permissions, Encrypted Saved Logins & Tab Freezing (§10)**:
  - `M1caApp` renders `controller.permissionPrompt` with Android runtime permission launcher (`CAMERA`, `RECORD_AUDIO`, `ACCESS_FINE/COARSE_LOCATION`) before calling `allowPermissionPrompt(remember)` / `denyPermissionPrompt(remember)`, plus per-host management in `WebsitePermissionsScreen`.
  - `M1caApp` renders `controller.pendingSaveLogin` modal (`savePendingLogin`), `BrowserViewScreen` shows a non-overlapping `controller.loginSuggestions` autofill bar (`fillSavedLogin`), and `SettingsScreen` provides a **Saved Logins (AES-256)** manager (`CredentialStore.all`, reveal/copy/delete via `deleteSavedLogin`).
  - `BrowserViewScreen` keys `WebViewHostBox` on `(tab.id, tab.webView)` so thawed tabs always mount their live WebView, and `ChromeStyleTabCard` shows `"Sleeping"` status for frozen background tabs.
- **URL Guard, Containers, Boosts, Mute, Privacy Report, Stop/Reload & Full Tunnel (§11)**:
  - `M1caApp.openUrl` calls `controller.guardNavigation(resolved)` and renders a `controller.urlWarning` phishing/lookalike danger modal (`Stay Safe` / `Proceed Anyway`).
  - `BrowserToolbar` swaps Reload ↔ Stop using `controller.isActiveTabLoading()`, `reloadActiveTabRobust()`, and `stopLoadingActiveTab()`.
  - `BrowserViewScreen` Page Tools & `SettingsScreen` wire Container Profiles (`containers`, `createContainer`, `deleteContainer`, `assignActiveTabToContainer`), Site Boosts (`addBoost`, `removeBoost`, `setBoostEnabled`, `reapplyBoostsInActiveTab`), and Per-Tab Mute (`toggleMuteActiveTab`, `isActiveTabMuted`) with badges on Chrome Tab Cards.
  - `PrivacyDashboardScreen` wires `controller.buildPrivacyReport()` (Copy + Android Share) and `controller.tunnelConsentIntent()` / `startTunnel()` / `stopTunnel()` / `isTunnelActive()`.
  - Bilingual `M1caStrings` (Bahasa Indonesia & English) + Ask-style Pro AI (multi-turn `callProviderText` up to 1024 tokens, Master AI toggle, Context Awareness, local AI Memory, Agent Checkpoints, Research Brief, Checkpoint Rewind & Retry) live in `design/M1caStrings.kt` and `ui/screens/AiScreens.kt`.
  - **System AutofillService (§11 gap 2)**: `SettingsScreen` → **Saved Logins & Autofill** displays live `AutofillManager.hasEnabledAutofillServices()` state and launches `controller.autofillSettingsIntent()` via `ActivityResultContracts.StartActivityForResult`.

---

## 10. Optional Future Backend Capability (Frontend → Hermes)

- **Custom DoH Endpoint in `DohDnsService` (`config.customDohUrl: String`)**:
  - Currently `DohDnsService` resolves via literal IPs for `dns.google` + `cloudflare-dns.com` fallback. Optionally expose `config.customDohUrl` if users want Quad9 / AdGuard / NextDNS DoH inside the built-in tunnel too.
