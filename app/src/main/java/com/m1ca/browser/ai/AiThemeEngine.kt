package com.m1ca.browser.ai

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import com.m1ca.browser.design.DarkM1caPalette
import com.m1ca.browser.design.LightM1caPalette
import com.m1ca.browser.design.M1caPalette
import com.m1ca.browser.privacy.PrivacyConfig
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.UUID
import kotlin.math.abs

enum class AiProvider(
    val displayName: String,
    val defaultEndpoint: String,
    val defaultModel: String,
    val tag: String
) {
    ON_DEVICE("On-Device", "", "rust-local", "Offline"),
    OPENAI("OpenAI", "https://api.openai.com/v1/chat/completions", "gpt-4o-mini", "GPT"),
    CLAUDE("Claude", "https://api.anthropic.com/v1/messages", "claude-3-5-haiku-latest", "Anthropic"),
    GEMINI("Gemini", "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent", "gemini-2.5-flash", "Google"),
    OPENROUTER("OpenRouter", "https://openrouter.ai/api/v1/chat/completions", "openai/gpt-4o-mini", "Multi"),
    GROQ("Groq", "https://api.groq.com/openai/v1/chat/completions", "llama-3.3-70b-versatile", "Fast"),
    DEEPSEEK("DeepSeek", "https://api.deepseek.com/v1/chat/completions", "deepseek-chat", "DeepSeek"),
    HERMES("Hermes / Custom", "https://api.openai.com/v1/chat/completions", "hermes-agent", "Backend");

    companion object {
        fun fromName(name: String?): AiProvider =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: ON_DEVICE
    }
}

@Immutable
data class CustomThemeSpec(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val prompt: String,
    val isDark: Boolean,
    val canvasHex: String,
    val surfaceHex: String,
    val surfaceSecondaryHex: String,
    val accentHex: String,
    val textPrimaryHex: String,
    val textSecondaryHex: String,
    val dockSurfaceHex: String,
    val cornerRadiusDp: Int = 16,
    val fontStyle: String = "sans",
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toM1caPalette(): M1caPalette {
        val base = if (isDark) DarkM1caPalette else LightM1caPalette
        val canvas = parseHexColor(canvasHex) ?: base.canvas
        val surface = parseHexColor(surfaceHex) ?: base.elevatedSurface
        val secondarySurf = parseHexColor(surfaceSecondaryHex) ?: base.canvasDeep
        val accent = parseHexColor(accentHex) ?: base.skyBlue
        val dock = parseHexColor(dockSurfaceHex) ?: surface
        val rawTextPrimary = parseHexColor(textPrimaryHex) ?: base.textPrimary
        val rawTextSecondary = parseHexColor(textSecondaryHex) ?: base.textSecondary

        // Enforce readable luminance contrast on both canvas and surface
        val textPrimary = ensureReadableText(rawTextPrimary, surface, isDark)
        val textSecondary = ensureReadableMutedText(rawTextSecondary, surface, isDark)
        val border = if (isDark) Color(0x28FFFFFF) else Color(0x16000000)
        val borderStrong = if (isDark) Color(0x42FFFFFF) else Color(0x26000000)
        val onAccent = if (accent.luminance() > 0.58f) Color(0xFF111111) else Color(0xFFFFFFFF)

        return base.copy(
            isDark = isDark,
            canvas = canvas,
            canvasTopSky = canvas,
            canvasDeep = secondarySurf,
            elevatedSurface = surface,
            smokeGlass = surface,
            smokeGlassStrong = surface,
            smokeGlassSubtle = secondarySurf,
            capsuleGlass = surface,
            glassBorder = border,
            glassBorderStrong = borderStrong,
            glassBorderSubtle = border,
            specularHighlight = surface,
            pureWhite = accent,
            onWhite = onAccent,
            whiteGlassFill = accent.copy(alpha = 0.14f),
            skyBlue = accent,
            skyBlueSoft = accent,
            skyBlueLight = accent.copy(alpha = 0.72f),
            skyBlueFill = accent.copy(alpha = 0.15f),
            skyBlueBorder = accent.copy(alpha = 0.38f),
            textPrimary = textPrimary,
            textSecondary = textSecondary,
            textMuted = textSecondary.copy(alpha = 0.78f),
            studioBackdropBrush = SolidColor(canvas),
            dockSurface = dock,
            dockBorder = border,
            dockActiveIcon = if (isDark) Color.White else accent,
            dockInactiveIcon = textSecondary.copy(alpha = 0.75f),
            dockActiveDot = accent,
            searchOverlayScrim = canvas,
            divider = border
        )
    }

    fun canvasColorInt(): Int = (parseHexColor(canvasHex) ?: if (isDark) Color.Black else Color(0xFFF2F2F7)).toArgb()
}

class AiThemeStore(private val storageFile: File) {

    constructor(context: Context) : this(File(context.filesDir, "m1ca_ai_themes.json"))

    @Synchronized
    fun getAll(): List<CustomThemeSpec> {
        if (!storageFile.exists()) return emptyList()
        return runCatching { deserialize(storageFile.readText(Charsets.UTF_8)) }.getOrDefault(emptyList())
    }

    @Synchronized
    fun saveTheme(theme: CustomThemeSpec) {
        val current = getAll().filterNot { it.id == theme.id }.toMutableList()
        current.add(0, theme)
        persist(current.take(24))
    }

    @Synchronized
    fun remove(id: String) {
        persist(getAll().filterNot { it.id == id })
    }

    @Synchronized
    fun clearAll() {
        if (storageFile.exists()) runCatching { storageFile.delete() }
    }

    private fun persist(list: List<CustomThemeSpec>) {
        runCatching {
            storageFile.parentFile?.mkdirs()
            val tmp = File(storageFile.parentFile, "${storageFile.name}.tmp")
            val json = serialize(list)
            tmp.writeText(json, Charsets.UTF_8)
            if (!tmp.renameTo(storageFile)) {
                storageFile.writeText(json, Charsets.UTF_8)
                tmp.delete()
            }
        }
    }

    companion object {
        fun serialize(list: List<CustomThemeSpec>): String {
            val arr = JSONArray()
            list.forEach { t ->
                arr.put(JSONObject().apply {
                    put("id", t.id)
                    put("name", t.name)
                    put("prompt", t.prompt)
                    put("isDark", t.isDark)
                    put("canvasHex", t.canvasHex)
                    put("surfaceHex", t.surfaceHex)
                    put("surfaceSecondaryHex", t.surfaceSecondaryHex)
                    put("accentHex", t.accentHex)
                    put("textPrimaryHex", t.textPrimaryHex)
                    put("textSecondaryHex", t.textSecondaryHex)
                    put("dockSurfaceHex", t.dockSurfaceHex)
                    put("cornerRadiusDp", t.cornerRadiusDp)
                    put("fontStyle", t.fontStyle)
                    put("createdAt", t.createdAt)
                })
            }
            return arr.toString()
        }

        fun deserialize(json: String): List<CustomThemeSpec> {
            if (json.isBlank()) return emptyList()
            val arr = JSONArray(json)
            return buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val name = o.optString("name", "").trim()
                    val canvas = o.optString("canvasHex", "").trim()
                    if (name.isNotEmpty() && canvas.isNotEmpty()) {
                        add(
                            CustomThemeSpec(
                                id = o.optString("id", UUID.randomUUID().toString()),
                                name = name,
                                prompt = o.optString("prompt", ""),
                                isDark = o.optBoolean("isDark", false),
                                canvasHex = canvas,
                                surfaceHex = o.optString("surfaceHex", "#FFFFFF"),
                                surfaceSecondaryHex = o.optString("surfaceSecondaryHex", "#E5E5EA"),
                                accentHex = o.optString("accentHex", "#007AFF"),
                                textPrimaryHex = o.optString("textPrimaryHex", "#111111"),
                                textSecondaryHex = o.optString("textSecondaryHex", "#6E6E73"),
                                dockSurfaceHex = o.optString("dockSurfaceHex", o.optString("surfaceHex", "#FFFFFF")),
                                cornerRadiusDp = o.optInt("cornerRadiusDp", 16).coerceIn(10, 26),
                                fontStyle = o.optString("fontStyle", "sans").lowercase(Locale.ROOT),
                                createdAt = o.optLong("createdAt", 0L)
                            )
                        )
                    }
                }
            }
        }
    }
}

object AiThemeEngine {

    private const val THEME_SYSTEM_PROMPT = """
You are the m1ca Browser Theme Architect.
Design a clean, Apple iOS-inspired SOLID color theme (NO gradients) matching the user's prompt.
Respond with ONLY a single valid JSON object and nothing else:
{
  "name": "Short 2-3 word theme name",
  "isDark": false,
  "canvas": "#F2F2F7",
  "surface": "#FFFFFF",
  "surfaceSecondary": "#E5E5EA",
  "accent": "#007AFF",
  "textPrimary": "#111111",
  "textSecondary": "#6E6E73",
  "dockSurface": "#FFFFFF",
  "cornerRadiusDp": 16,
  "fontStyle": "sans"
}
Rules:
- Use valid 6-digit hex colors (#RRGGBB).
- Ensure strong contrast between textPrimary and canvas/surface.
- cornerRadiusDp must be integer 10..24.
- fontStyle must be one of: "sans", "serif", "mono".
"""

    fun generateTheme(prompt: String, config: PrivacyConfig): Pair<CustomThemeSpec, Boolean> {
        val cleanPrompt = prompt.trim().ifBlank { "Minimal iPhone theme" }
        val provider = AiProvider.fromName(config.aiProvider)
        if (provider != AiProvider.ON_DEVICE && config.aiApiKey.isNotBlank()) {
            val raw = M1caAiEngine.callProviderText(
                systemPrompt = THEME_SYSTEM_PROMPT,
                userPrompt = "Create a browser theme for: $cleanPrompt",
                config = config,
                maxTokens = 320
            )
            if (!raw.isNullOrBlank()) {
                val parsed = parseAiThemeJson(raw, cleanPrompt)
                if (parsed != null) return parsed to true
            }
        }
        return generateLocalThemeFromPrompt(cleanPrompt) to false
    }

    fun parseAiThemeJson(rawResponse: String, prompt: String): CustomThemeSpec? {
        return runCatching {
            val start = rawResponse.indexOf('{')
            val end = rawResponse.lastIndexOf('}')
            if (start == -1 || end <= start) return@runCatching null
            val obj = JSONObject(rawResponse.substring(start, end + 1))

            val isDark = obj.optBoolean("isDark", false)
            val canvas = sanitizeHex(obj.optString("canvas")) ?: return@runCatching null
            val surface = sanitizeHex(obj.optString("surface")) ?: if (isDark) "#1C1C1E" else "#FFFFFF"
            val surfaceSec = sanitizeHex(obj.optString("surfaceSecondary")) ?: if (isDark) "#2C2C2E" else "#E5E5EA"
            val accent = sanitizeHex(obj.optString("accent")) ?: if (isDark) "#0A84FF" else "#007AFF"
            val textPrimary = sanitizeHex(obj.optString("textPrimary")) ?: if (isDark) "#FFFFFF" else "#111111"
            val textSecondary = sanitizeHex(obj.optString("textSecondary")) ?: if (isDark) "#8E8E93" else "#6E6E73"
            val dock = sanitizeHex(obj.optString("dockSurface")) ?: surface
            val radius = obj.optInt("cornerRadiusDp", 16).coerceIn(10, 26)
            val font = obj.optString("fontStyle", "sans").lowercase(Locale.ROOT).let {
                if (it in setOf("sans", "serif", "mono")) it else "sans"
            }
            val name = obj.optString("name", "").trim().take(28).ifBlank { "AI Custom Theme" }

            CustomThemeSpec(
                name = name,
                prompt = prompt,
                isDark = isDark,
                canvasHex = canvas,
                surfaceHex = surface,
                surfaceSecondaryHex = surfaceSec,
                accentHex = accent,
                textPrimaryHex = textPrimary,
                textSecondaryHex = textSecondary,
                dockSurfaceHex = dock,
                cornerRadiusDp = radius,
                fontStyle = font
            )
        }.getOrNull()
    }

    /**
     * Offline Smart Theme Architect — builds tasteful solid iOS-grade themes from natural language prompts
     * even before an external AI key is configured.
     */
    fun generateLocalThemeFromPrompt(prompt: String): CustomThemeSpec {
        val lower = prompt.lowercase(Locale.ROOT)
        val forceDark = listOf("dark", "gelap", "hitam", "black", "oled", "night", "malam", "midnight", "cyber", "neon", "obsidian", "hacker", "terminal").any { lower.contains(it) }
        val forceLight = listOf("light", "terang", "putih", "white", "cream", "pastel", "paper", "snow", "clean", "siang").any { lower.contains(it) }
        val isDark = if (forceDark && !forceLight) true else if (forceLight && !forceDark) false else false
        val fontStyle = when {
            listOf("mono", "code", "terminal", "hacker", "dev", "cyber").any { lower.contains(it) } -> "mono"
            listOf("serif", "book", "paper", "editorial", "magazine", "classic", "novel", "vintage").any { lower.contains(it) } -> "serif"
            else -> "sans"
        }
        val radius = when {
            listOf("sharp", "box", "minimal", "terminal", "brutal").any { lower.contains(it) } -> 12
            listOf("round", "bubble", "cute", "soft", "pill", "pastel").any { lower.contains(it) } -> 22
            else -> 16
        }

        return when {
            listOf("matcha", "hijau", "green", "sage", "tea", "forest", "emerald").any { lower.contains(it) } ->
                if (isDark) CustomThemeSpec(name = "Midnight Matcha", prompt = prompt, isDark = true, canvasHex = "#0B120D", surfaceHex = "#152119", surfaceSecondaryHex = "#213327", accentHex = "#4ADE80", textPrimaryHex = "#F2FAF4", textSecondaryHex = "#8FA896", dockSurfaceHex = "#152119", cornerRadiusDp = radius, fontStyle = fontStyle)
                else CustomThemeSpec(name = "Kyoto Matcha", prompt = prompt, isDark = false, canvasHex = "#F2F5EE", surfaceHex = "#FFFFFF", surfaceSecondaryHex = "#E4EBD9", accentHex = "#4D7C0F", textPrimaryHex = "#172013", textSecondaryHex = "#5D6E56", dockSurfaceHex = "#FFFFFF", cornerRadiusDp = radius, fontStyle = fontStyle)

            listOf("sakura", "pink", "rose", "blossom", "cherry", "strawberry").any { lower.contains(it) } ->
                if (isDark) CustomThemeSpec(name = "Rose Velvet", prompt = prompt, isDark = true, canvasHex = "#140B10", surfaceHex = "#22141C", surfaceSecondaryHex = "#331F2A", accentHex = "#F472B6", textPrimaryHex = "#FFF5F9", textSecondaryHex = "#B894A6", dockSurfaceHex = "#22141C", cornerRadiusDp = radius, fontStyle = fontStyle)
                else CustomThemeSpec(name = "Sakura Petal", prompt = prompt, isDark = false, canvasHex = "#FDF2F6", surfaceHex = "#FFFFFF", surfaceSecondaryHex = "#F7E1EA", accentHex = "#DB2777", textPrimaryHex = "#26121B", textSecondaryHex = "#7A5566", dockSurfaceHex = "#FFFFFF", cornerRadiusDp = radius, fontStyle = fontStyle)

            listOf("lavender", "purple", "ungu", "violet", "amethyst").any { lower.contains(it) } ->
                if (isDark) CustomThemeSpec(name = "OLED Lavender", prompt = prompt, isDark = true, canvasHex = "#090710", surfaceHex = "#161324", surfaceSecondaryHex = "#241F38", accentHex = "#A78BFA", textPrimaryHex = "#F7F5FF", textSecondaryHex = "#9B93B8", dockSurfaceHex = "#161324", cornerRadiusDp = radius, fontStyle = fontStyle)
                else CustomThemeSpec(name = "Soft Lavender", prompt = prompt, isDark = false, canvasHex = "#F5F3FF", surfaceHex = "#FFFFFF", surfaceSecondaryHex = "#EAE5FF", accentHex = "#7C3AED", textPrimaryHex = "#1C1430", textSecondaryHex = "#685E85", dockSurfaceHex = "#FFFFFF", cornerRadiusDp = radius, fontStyle = fontStyle)

            listOf("coffee", "mocha", "cream", "beige", "paper", "latte", "espresso", "warm", "vintage", "coklat").any { lower.contains(it) } ->
                if (isDark) CustomThemeSpec(name = "Dark Espresso", prompt = prompt, isDark = true, canvasHex = "#120E0B", surfaceHex = "#1F1914", surfaceSecondaryHex = "#2F261F", accentHex = "#D99B52", textPrimaryHex = "#FAF5EE", textSecondaryHex = "#AA9988", dockSurfaceHex = "#1F1914", cornerRadiusDp = radius, fontStyle = fontStyle)
                else CustomThemeSpec(name = "Warm Paper", prompt = prompt, isDark = false, canvasHex = "#F6F1E9", surfaceHex = "#FFFDF9", surfaceSecondaryHex = "#EAE1D3", accentHex = "#A16207", textPrimaryHex = "#241B12", textSecondaryHex = "#746455", dockSurfaceHex = "#FFFDF9", cornerRadiusDp = radius, fontStyle = fontStyle)

            listOf("sunset", "orange", "coral", "amber", "peach", "gold", "emas").any { lower.contains(it) } ->
                if (isDark) CustomThemeSpec(name = "Amber Obsidian", prompt = prompt, isDark = true, canvasHex = "#110C07", surfaceHex = "#1F1710", surfaceSecondaryHex = "#302419", accentHex = "#FB923C", textPrimaryHex = "#FFF8F1", textSecondaryHex = "#B09680", dockSurfaceHex = "#1F1710", cornerRadiusDp = radius, fontStyle = fontStyle)
                else CustomThemeSpec(name = "Warm Apricot", prompt = prompt, isDark = false, canvasHex = "#FFF5EC", surfaceHex = "#FFFFFF", surfaceSecondaryHex = "#FDE5D2", accentHex = "#EA580C", textPrimaryHex = "#26150B", textSecondaryHex = "#7D5D49", dockSurfaceHex = "#FFFFFF", cornerRadiusDp = radius, fontStyle = fontStyle)

            listOf("red", "merah", "crimson", "ruby", "mars").any { lower.contains(it) } ->
                if (isDark) CustomThemeSpec(name = "Crimson Noir", prompt = prompt, isDark = true, canvasHex = "#11090A", surfaceHex = "#1F1214", surfaceSecondaryHex = "#301C20", accentHex = "#F87171", textPrimaryHex = "#FFF5F5", textSecondaryHex = "#B08D91", dockSurfaceHex = "#1F1214", cornerRadiusDp = radius, fontStyle = fontStyle)
                else CustomThemeSpec(name = "Swiss Crimson", prompt = prompt, isDark = false, canvasHex = "#F8F3F4", surfaceHex = "#FFFFFF", surfaceSecondaryHex = "#F0E2E5", accentHex = "#DC2626", textPrimaryHex = "#1F1214", textSecondaryHex = "#73585D", dockSurfaceHex = "#FFFFFF", cornerRadiusDp = radius, fontStyle = fontStyle)

            listOf("cyber", "neon", "cyan", "matrix", "terminal", "hacker").any { lower.contains(it) } ->
                CustomThemeSpec(name = "Cyber Terminal", prompt = prompt, isDark = true, canvasHex = "#050A0E", surfaceHex = "#0E171F", surfaceSecondaryHex = "#172531", accentHex = "#22D3EE", textPrimaryHex = "#ECFEFF", textSecondaryHex = "#7FA3B0", dockSurfaceHex = "#0E171F", cornerRadiusDp = 12, fontStyle = "mono")

            listOf("ocean", "blue", "biru", "sky", "nord", "ice").any { lower.contains(it) } ->
                if (isDark) CustomThemeSpec(name = "Nordic Midnight", prompt = prompt, isDark = true, canvasHex = "#09101A", surfaceHex = "#121D2D", surfaceSecondaryHex = "#1D2C42", accentHex = "#38BDF8", textPrimaryHex = "#F0F7FF", textSecondaryHex = "#8FA6C2", dockSurfaceHex = "#121D2D", cornerRadiusDp = radius, fontStyle = fontStyle)
                else CustomThemeSpec(name = "Nordic Ice", prompt = prompt, isDark = false, canvasHex = "#EFF5FB", surfaceHex = "#FFFFFF", surfaceSecondaryHex = "#E0ECF7", accentHex = "#0284C7", textPrimaryHex = "#0E1E30", textSecondaryHex = "#5A728C", dockSurfaceHex = "#FFFFFF", cornerRadiusDp = radius, fontStyle = fontStyle)

            else -> {
                // Deterministic curated solid palette from prompt hash so every prompt feels fresh
                val curated = listOf(
                    CustomThemeSpec(name = "Studio Slate", prompt = prompt, isDark = isDark, canvasHex = if (isDark) "#0B0D12" else "#F2F4F8", surfaceHex = if (isDark) "#171A23" else "#FFFFFF", surfaceSecondaryHex = if (isDark) "#232836" else "#E4E8F0", accentHex = if (isDark) "#60A5FA" else "#2563EB", textPrimaryHex = if (isDark) "#F8FAFC" else "#0F172A", textSecondaryHex = if (isDark) "#94A3B8" else "#64748B", dockSurfaceHex = if (isDark) "#171A23" else "#FFFFFF", cornerRadiusDp = radius, fontStyle = fontStyle),
                    CustomThemeSpec(name = "Teal Zen", prompt = prompt, isDark = isDark, canvasHex = if (isDark) "#071212" else "#EFF7F6", surfaceHex = if (isDark) "#112121" else "#FFFFFF", surfaceSecondaryHex = if (isDark) "#1C3333" else "#DCECEB", accentHex = if (isDark) "#2DD4BF" else "#0D9488", textPrimaryHex = if (isDark) "#F0FDFA" else "#112423", textSecondaryHex = if (isDark) "#8AA8A5" else "#557572", dockSurfaceHex = if (isDark) "#112121" else "#FFFFFF", cornerRadiusDp = radius, fontStyle = fontStyle),
                    CustomThemeSpec(name = "Indigo Ink", prompt = prompt, isDark = isDark, canvasHex = if (isDark) "#090A14" else "#F2F3FA", surfaceHex = if (isDark) "#141729" else "#FFFFFF", surfaceSecondaryHex = if (isDark) "#202540" else "#E3E6F5", accentHex = if (isDark) "#818CF8" else "#4F46E5", textPrimaryHex = if (isDark) "#F5F7FF" else "#151830", textSecondaryHex = if (isDark) "#949BB8" else "#5D6485", dockSurfaceHex = if (isDark) "#141729" else "#FFFFFF", cornerRadiusDp = radius, fontStyle = fontStyle)
                )
                curated[abs(lower.hashCode()) % curated.size]
            }
        }
    }

    private fun sanitizeHex(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        val match = Regex("^#?([0-9a-fA-F]{6})$").find(trimmed) ?: return null
        return "#" + match.groupValues[1].uppercase(Locale.ROOT)
    }
}

private fun parseHexColor(hex: String): Color? = runCatching {
    val clean = hex.trim().removePrefix("#")
    if (clean.length != 6) return@runCatching null
    val rgb = clean.toLong(16)
    Color((0xFF000000L or rgb).toInt())
}.getOrNull()

private fun ensureReadableText(candidate: Color, background: Color, isDark: Boolean): Color {
    val diff = kotlin.math.abs(candidate.luminance() - background.luminance())
    return if (diff >= 0.35f) candidate else if (isDark) Color(0xFFFFFFFF) else Color(0xFF111111)
}

private fun ensureReadableMutedText(candidate: Color, background: Color, isDark: Boolean): Color {
    val diff = kotlin.math.abs(candidate.luminance() - background.luminance())
    return if (diff >= 0.18f) candidate else if (isDark) Color(0xFF9E9EA8) else Color(0xFF6E6E73)
}
