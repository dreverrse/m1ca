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
