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

1. **One door for the network.** Only four files may call `openConnection()` or construct an `HttpURLConnection`: `privacy/BlocklistUpdater.kt`, `download/TurboDownloadManager.kt`, `data/LiveFeedsEngine.kt`, `ai/M1caAiEngine.kt`. CI runs a grep gate on every push and fails if a fifth file appears. Every other request must go through `RequestGate.decide(...)`.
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
