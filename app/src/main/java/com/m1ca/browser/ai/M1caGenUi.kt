package com.m1ca.browser.ai

import java.util.Locale

/**
 * Pure-Kotlin Generative UI AST & Parser for m1ca — modeled on OpenUI Lang (`openui.com`)
 * and designed for progressive native Jetpack Compose rendering with zero runtime dependencies.
 *
 * Supports:
 * 1. Explicit ```openui fenced blocks emitted by Cloud AI (OpenAI, Claude, Gemini, OpenRouter, Hermes):
 *      Metric("Signal", "92%", "Clean", "positive")
 *      Callout("Summary", "Key insight...", "info")
 *      Step("Inspect DOM", "done", "34 scripts scanned")
 *      Checklist("Next steps", ["Verify HTTPS", "Check cookies"])
 *      Source("Rust Docs", "doc.rust-lang.org", "https://doc.rust-lang.org", "Official guide")
 *      Table("Comparison", ["Engine", "Speed"], [["Rust", "0.1ms"], ["JS", "4.2ms"]])
 *      Action("Open Split View", "prompt", "Open split view")
 * 2. Automatic upgrade of m1ca's structured local outputs (Page Summary, Agent Checkpoint trails,
 *    Research Briefs, Privacy Shield X-Ray) into native Compose blocks.
 * 3. Safe fallback to ProseBlock whenever input is plain text or malformed.
 */
enum class GenUiTone { NEUTRAL, POSITIVE, WARNING, DANGER, INFO }

enum class GenUiStepStatus { RUNNING, DONE, ERROR }

enum class GenUiActionKind { OPEN_URL, PROMPT_ASSISTANT, COPY_TEXT }

data class GenUiMetric(
    val label: String,
    val value: String,
    val note: String = "",
    val tone: GenUiTone = GenUiTone.NEUTRAL
)

data class GenUiToolStep(
    val label: String,
    val status: GenUiStepStatus = GenUiStepStatus.DONE,
    val detail: String = ""
)

data class GenUiSource(
    val title: String,
    val provider: String,
    val url: String = "",
    val note: String = ""
)

data class GenUiAction(
    val label: String,
    val kind: GenUiActionKind,
    val payload: String
)

sealed interface M1caGenUiBlock {
    data class ProseBlock(val text: String) : M1caGenUiBlock
    data class MetricRowBlock(val metrics: List<GenUiMetric>) : M1caGenUiBlock
    data class CalloutBlock(
        val title: String,
        val body: String,
        val tone: GenUiTone = GenUiTone.INFO
    ) : M1caGenUiBlock
    data class ToolTrailBlock(
        val title: String,
        val steps: List<GenUiToolStep>
    ) : M1caGenUiBlock
    data class ChecklistBlock(
        val title: String,
        val items: List<String>
    ) : M1caGenUiBlock
    data class SourceListBlock(
        val title: String,
        val sources: List<GenUiSource>
    ) : M1caGenUiBlock
    data class TableBlock(
        val title: String,
        val headers: List<String>,
        val rows: List<List<String>>
    ) : M1caGenUiBlock
    data class ActionRowBlock(val actions: List<GenUiAction>) : M1caGenUiBlock
}

data class M1caGenUiDoc(
    val blocks: List<M1caGenUiBlock>,
    val hasRichUi: Boolean = blocks.any { it !is M1caGenUiBlock.ProseBlock }
)

object M1caGenUiParser {

    /**
     * Compact OpenUI-inspired prompt contract appended to Cloud AI system prompts so frontier
     * models can emit structured native Compose UI cards when appropriate without bloating tokens.
     */
    const val CLOUD_PROMPT_HINT: String =
        "\nWhen an answer benefits from structured cards (metrics, comparisons, checklists, or sources), " +
            "you may include an optional ```openui fenced block using one expression per line:\n" +
            "- Metric(\"Label\", \"Value\", \"Note\", \"neutral|positive|warning|danger\")\n" +
            "- Callout(\"Title\", \"Body\", \"info|positive|warning|danger\")\n" +
            "- Step(\"Step label\", \"done|running|error\", \"Detail\")\n" +
            "- Checklist(\"Title\", [\"Item 1\", \"Item 2\"])\n" +
            "- Source(\"Title\", \"Provider\", \"https://...\", \"Short note\")\n" +
            "- Table(\"Title\", [\"Col A\", \"Col B\"], [[\"Row1A\", \"Row1B\"]])\n" +
            "- Action(\"Button label\", \"url|prompt|copy\", \"payload\")\n" +
            "Keep normal prose concise outside the block."

    private val FENCE_REGEX = Regex("```openui\\s*\\n([\\s\\S]*?)```", RegexOption.IGNORE_CASE)

    fun parse(rawText: String, meta: String = ""): M1caGenUiDoc {
        val text = rawText.trim()
        if (text.isEmpty()) return M1caGenUiDoc(emptyList(), hasRichUi = false)

        // 1. Explicit ```openui fenced blocks (from Cloud AI or structured responses)
        if (FENCE_REGEX.containsMatchIn(text)) {
            val blocks = mutableListOf<M1caGenUiBlock>()
            var cursor = 0
            for (match in FENCE_REGEX.findAll(text)) {
                val before = text.substring(cursor, match.range.first).trim()
                if (before.isNotEmpty()) blocks.add(M1caGenUiBlock.ProseBlock(before))
                blocks.addAll(parseOpenUiProgram(match.groupValues[1]))
                cursor = match.range.last + 1
            }
            val after = text.substring(cursor).trim()
            if (after.isNotEmpty()) blocks.add(M1caGenUiBlock.ProseBlock(after))
            if (blocks.isNotEmpty()) return M1caGenUiDoc(blocks)
        }

        // 2. Auto-upgrade m1ca Agent Checkpoint traces ("✓ step ...")
        val lines = text.lines()
        val checkLines = lines.takeWhile { it.trim().startsWith("✓") }
        if (checkLines.isNotEmpty()) {
            val steps = checkLines.map { line ->
                GenUiToolStep(
                    label = line.trim().removePrefix("✓").trim(),
                    status = GenUiStepStatus.DONE
                )
            }
            val rest = lines.drop(checkLines.size).joinToString("\n").trim()
            val blocks = buildList {
                add(
                    M1caGenUiBlock.ToolTrailBlock(
                        title = if (meta.contains("Checkpoint", ignoreCase = true)) "Agent checkpoints" else "Execution trail",
                        steps = steps
                    )
                )
                if (rest.isNotEmpty()) add(M1caGenUiBlock.ProseBlock(rest))
            }
            return M1caGenUiDoc(blocks)
        }

        // 3. Auto-upgrade m1ca Page Summary & Anti-Clickbait report ("Signal: 85% • Clean Signal (12/100)")
        val signalMatch = Regex("Signal:\\s*(\\d+)%\\s*•\\s*([^(\\n]+)\\((\\d+)/100\\)").find(text)
        if (signalMatch != null) {
            val titleLine = lines.firstOrNull()?.trim().orEmpty()
            val sigVal = signalMatch.groupValues[1].toIntOrNull() ?: 0
            val verdict = signalMatch.groupValues[2].trim()
            val cbScore = signalMatch.groupValues[3].toIntOrNull() ?: 0
            val cbTone = when {
                cbScore >= 60 -> GenUiTone.DANGER
                cbScore >= 35 -> GenUiTone.WARNING
                else -> GenUiTone.POSITIVE
            }
            val sigTone = if (sigVal >= 70) GenUiTone.POSITIVE else if (sigVal >= 45) GenUiTone.WARNING else GenUiTone.DANGER
            val directAns = Regex("Direct Answer:\\s*\\n([^\\n]+(?:\\n(?!•)[^\\n]+)*)").find(text)
                ?.groupValues?.get(1)?.trim().orEmpty()
            val bullets = lines.filter { it.trim().startsWith("•") }.map { it.trim().removePrefix("•").trim() }.filter { it.isNotEmpty() }

            val blocks = buildList {
                if (titleLine.isNotEmpty()) add(M1caGenUiBlock.ProseBlock(titleLine))
                add(
                    M1caGenUiBlock.MetricRowBlock(
                        listOf(
                            GenUiMetric("Signal", "$sigVal%", "Ratio", sigTone),
                            GenUiMetric("Clickbait", "$cbScore/100", verdict, cbTone)
                        )
                    )
                )
                if (directAns.isNotEmpty()) {
                    add(M1caGenUiBlock.CalloutBlock("Direct answer", directAns, GenUiTone.INFO))
                }
                if (bullets.isNotEmpty()) {
                    add(M1caGenUiBlock.ChecklistBlock("Key takeaways", bullets))
                }
            }
            return M1caGenUiDoc(blocks)
        }

        // 4. Auto-upgrade m1ca Research Briefs ("Sudut Riset:" / "Research Angles:" + "→ Provider: note")
        val hasResearchSources = lines.any { it.trim().startsWith("→ ") && it.contains(":") }
        if (hasResearchSources) {
            val overviewLines = lines.takeWhile {
                val t = it.trim()
                !t.startsWith("Sudut Riset", true) && !t.startsWith("Research Angles", true) && !t.startsWith("• ")
            }.joinToString("\n").trim()
            val angles = lines.filter { it.trim().startsWith("• ") }.map { it.trim().removePrefix("• ").trim() }
            val sources = lines.filter { it.trim().startsWith("→ ") }.mapNotNull { line ->
                val clean = line.trim().removePrefix("→ ").trim()
                val sep = clean.indexOf(':')
                if (sep > 0) {
                    val prov = clean.substring(0, sep).trim()
                    val note = clean.substring(sep + 1).trim()
                    GenUiSource(title = prov, provider = prov, url = "", note = note)
                } else null
            }
            val blocks = buildList {
                if (overviewLines.isNotEmpty()) add(M1caGenUiBlock.ProseBlock(overviewLines))
                if (angles.isNotEmpty()) add(M1caGenUiBlock.ChecklistBlock("Research angles", angles))
                if (sources.isNotEmpty()) add(M1caGenUiBlock.SourceListBlock("Multi-engine sources", sources))
            }
            if (blocks.isNotEmpty()) return M1caGenUiDoc(blocks)
        }

        // 5. Auto-upgrade Privacy Shield X-Ray summary
        val shieldBlocked = Regex("•\\s*(\\d+)\\s+iklan/pelacak diblokir\\s*\\(~([^)]+)\\)").find(text)
        val shieldStripped = Regex("•\\s*(\\d+)\\s+parameter URL dibersihkan").find(text)
        if (shieldBlocked != null) {
            val blocks = buildList {
                add(
                    M1caGenUiBlock.MetricRowBlock(
                        listOfNotNull(
                            GenUiMetric("Blocked", shieldBlocked.groupValues[1], shieldBlocked.groupValues[2], GenUiTone.POSITIVE),
                            shieldStripped?.let { GenUiMetric("Cleaned URLs", it.groupValues[1], "Tracking params", GenUiTone.INFO) }
                        )
                    )
                )
                add(M1caGenUiBlock.CalloutBlock("m1ca Shield active", "HTTPS-Only, Anti-Fingerprint, Anti-WebRTC, and 3P cookie blocking enabled.", GenUiTone.POSITIVE))
            }
            return M1caGenUiDoc(blocks)
        }

        return M1caGenUiDoc(listOf(M1caGenUiBlock.ProseBlock(text)), hasRichUi = false)
    }

    internal fun parseOpenUiProgram(program: String): List<M1caGenUiBlock> {
        val out = mutableListOf<M1caGenUiBlock>()
        val pendingMetrics = mutableListOf<GenUiMetric>()
        val pendingSteps = mutableListOf<GenUiToolStep>()
        val pendingSources = mutableListOf<GenUiSource>()
        val pendingActions = mutableListOf<GenUiAction>()

        fun flushGrouped() {
            if (pendingMetrics.isNotEmpty()) {
                out.add(M1caGenUiBlock.MetricRowBlock(pendingMetrics.toList()))
                pendingMetrics.clear()
            }
            if (pendingSteps.isNotEmpty()) {
                out.add(M1caGenUiBlock.ToolTrailBlock("Agent steps", pendingSteps.toList()))
                pendingSteps.clear()
            }
            if (pendingSources.isNotEmpty()) {
                out.add(M1caGenUiBlock.SourceListBlock("Sources", pendingSources.toList()))
                pendingSources.clear()
            }
            if (pendingActions.isNotEmpty()) {
                out.add(M1caGenUiBlock.ActionRowBlock(pendingActions.toList()))
                pendingActions.clear()
            }
        }

        for (rawLine in program.lines()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("//") || line.startsWith("#")) continue
            val expr = if (line.contains("=") && line.indexOf('=') < line.indexOf('(').let { if (it < 0) Int.MAX_VALUE else it }) {
                line.substringAfter('=').trim()
            } else line

            val openIdx = expr.indexOf('(')
            val closeIdx = expr.lastIndexOf(')')
            if (openIdx <= 0 || closeIdx <= openIdx) continue

            val name = expr.substring(0, openIdx).trim().lowercase(Locale.ROOT)
            val args = splitTopLevelArgs(expr.substring(openIdx + 1, closeIdx))

            when (name) {
                "metric" -> {
                    val label = unquote(args.getOrNull(0).orEmpty())
                    val value = unquote(args.getOrNull(1).orEmpty())
                    if (label.isNotEmpty() && value.isNotEmpty()) {
                        val note = unquote(args.getOrNull(2).orEmpty())
                        val tone = parseTone(unquote(args.getOrNull(3).orEmpty()))
                        pendingMetrics.add(GenUiMetric(label, value, note, tone))
                    }
                }

                "step" -> {
                    val label = unquote(args.getOrNull(0).orEmpty())
                    if (label.isNotEmpty()) {
                        val st = when (unquote(args.getOrNull(1).orEmpty()).lowercase(Locale.ROOT)) {
                            "running", "active" -> GenUiStepStatus.RUNNING
                            "error", "failed" -> GenUiStepStatus.ERROR
                            else -> GenUiStepStatus.DONE
                        }
                        val detail = unquote(args.getOrNull(2).orEmpty())
                        pendingSteps.add(GenUiToolStep(label, st, detail))
                    }
                }

                "source" -> {
                    val title = unquote(args.getOrNull(0).orEmpty())
                    if (title.isNotEmpty()) {
                        val provider = unquote(args.getOrNull(1).orEmpty()).ifBlank { "Web" }
                        val url = unquote(args.getOrNull(2).orEmpty())
                        val note = unquote(args.getOrNull(3).orEmpty())
                        pendingSources.add(GenUiSource(title, provider, url, note))
                    }
                }

                "action" -> {
                    val label = unquote(args.getOrNull(0).orEmpty())
                    val kindRaw = unquote(args.getOrNull(1).orEmpty()).lowercase(Locale.ROOT)
                    val payload = unquote(args.getOrNull(2).orEmpty())
                    if (label.isNotEmpty() && payload.isNotEmpty()) {
                        val kind = when (kindRaw) {
                            "url", "open_url", "open" -> GenUiActionKind.OPEN_URL
                            "copy", "copy_text" -> GenUiActionKind.COPY_TEXT
                            else -> GenUiActionKind.PROMPT_ASSISTANT
                        }
                        pendingActions.add(GenUiAction(label, kind, payload))
                    }
                }

                "callout" -> {
                    flushGrouped()
                    val title = unquote(args.getOrNull(0).orEmpty())
                    val body = unquote(args.getOrNull(1).orEmpty())
                    val tone = parseTone(unquote(args.getOrNull(2).orEmpty()))
                    if (title.isNotEmpty() || body.isNotEmpty()) {
                        out.add(M1caGenUiBlock.CalloutBlock(title.ifBlank { "Note" }, body, tone))
                    }
                }

                "checklist" -> {
                    flushGrouped()
                    val title = unquote(args.getOrNull(0).orEmpty()).ifBlank { "Checklist" }
                    val items = parseStringArray(args.getOrNull(1).orEmpty())
                    if (items.isNotEmpty()) {
                        out.add(M1caGenUiBlock.ChecklistBlock(title, items))
                    }
                }

                "table" -> {
                    flushGrouped()
                    val title = unquote(args.getOrNull(0).orEmpty())
                    val headers = parseStringArray(args.getOrNull(1).orEmpty())
                    val rows = parseNestedStringArray(args.getOrNull(2).orEmpty())
                    if (headers.isNotEmpty() && rows.isNotEmpty()) {
                        out.add(M1caGenUiBlock.TableBlock(title, headers, rows))
                    }
                }
            }
        }
        flushGrouped()
        return out
    }

    private fun parseTone(raw: String): GenUiTone = when (raw.lowercase(Locale.ROOT)) {
        "positive", "success", "good", "green" -> GenUiTone.POSITIVE
        "warning", "warn", "amber" -> GenUiTone.WARNING
        "danger", "error", "red" -> GenUiTone.DANGER
        "info", "accent", "blue" -> GenUiTone.INFO
        else -> GenUiTone.NEUTRAL
    }

    private fun unquote(raw: String): String {
        val t = raw.trim()
        if ((t.startsWith("\"") && t.endsWith("\"")) || (t.startsWith("'") && t.endsWith("'"))) {
            return t.substring(1, t.length - 1).replace("\\\"", "\"").replace("\\n", "\n")
        }
        return t
    }

    private fun splitTopLevelArgs(src: String): List<String> {
        val result = mutableListOf<String>()
        val cur = StringBuilder()
        var inStr = false
        var strChar = '"'
        var escaped = false
        var depthBracket = 0
        var depthParen = 0
        var depthBrace = 0

        for (ch in src) {
            if (escaped) {
                cur.append(ch)
                escaped = false
                continue
            }
            if (inStr) {
                if (ch == '\\') {
                    cur.append(ch)
                    escaped = true
                } else {
                    cur.append(ch)
                    if (ch == strChar) inStr = false
                }
                continue
            }
            when (ch) {
                '"', '\'' -> {
                    inStr = true
                    strChar = ch
                    cur.append(ch)
                }
                '[' -> { depthBracket++; cur.append(ch) }
                ']' -> { depthBracket = (depthBracket - 1).coerceAtLeast(0); cur.append(ch) }
                '(' -> { depthParen++; cur.append(ch) }
                ')' -> { depthParen = (depthParen - 1).coerceAtLeast(0); cur.append(ch) }
                '{' -> { depthBrace++; cur.append(ch) }
                '}' -> { depthBrace = (depthBrace - 1).coerceAtLeast(0); cur.append(ch) }
                ',' -> {
                    if (depthBracket == 0 && depthParen == 0 && depthBrace == 0) {
                        result.add(cur.toString().trim())
                        cur.setLength(0)
                    } else {
                        cur.append(ch)
                    }
                }
                else -> cur.append(ch)
            }
        }
        val tail = cur.toString().trim()
        if (tail.isNotEmpty()) result.add(tail)
        return result
    }

    private fun parseStringArray(raw: String): List<String> {
        val t = raw.trim()
        if (!t.startsWith("[") || !t.endsWith("]")) return emptyList()
        val inner = t.substring(1, t.length - 1).trim()
        if (inner.isEmpty()) return emptyList()
        return splitTopLevelArgs(inner).map { unquote(it) }.filter { it.isNotEmpty() }
    }

    private fun parseNestedStringArray(raw: String): List<List<String>> {
        val t = raw.trim()
        if (!t.startsWith("[") || !t.endsWith("]")) return emptyList()
        val inner = t.substring(1, t.length - 1).trim()
        if (inner.isEmpty()) return emptyList()
        return splitTopLevelArgs(inner).map { parseStringArray(it) }.filter { it.isNotEmpty() }
    }
}
