package com.m1ca.browser

import androidx.compose.ui.unit.dp
import com.m1ca.browser.ai.GenUiActionKind
import com.m1ca.browser.ai.GenUiStepStatus
import com.m1ca.browser.ai.GenUiTone
import com.m1ca.browser.ai.M1caGenUiBlock
import com.m1ca.browser.ai.M1caGenUiParser
import com.m1ca.browser.design.M1caMotionTokens
import com.m1ca.browser.design.M1caRadius
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class M1caUiSkillTests {

    @Test
    fun motionTokensEnforceOpenCloseAsymmetryAndReducedMotion() {
        // Transitions.dev / Transitions Polish doctrine: closes must be faster than opens
        assertTrue(M1caMotionTokens.DURATION_QUICK < M1caMotionTokens.DURATION_FAST)
        assertTrue(M1caMotionTokens.DURATION_MEDIUM < M1caMotionTokens.DURATION_SLOW)
        assertEquals(0, M1caMotionTokens.duration(M1caMotionTokens.DURATION_FAST, reducedMotion = true))
        assertEquals(M1caMotionTokens.DURATION_FAST, M1caMotionTokens.duration(M1caMotionTokens.DURATION_FAST, reducedMotion = false))

        // Arc UI concentric corner radius helper
        assertEquals(10.dp, M1caRadius.concentric(16.dp, 6.dp))
        assertEquals(6.dp, M1caRadius.concentric(8.dp, 6.dp))
    }

    @Test
    fun genUiParserHandlesOpenUiFencedBlocksAndActions() {
        val reply = """
            Here is your performance comparison.

            ```openui
            Metric("Rust Core", "0.1ms", "Native JNI", "positive")
            Metric("Clickbait", "12/100", "Clean signal", "info")
            Callout("Privacy verified", "Zero trackers leaked during audit.", "positive")
            Step("Scan DOM", "done", "34 scripts inspected")
            Step("Verify TLS", "running", "Checking cert")
            Checklist("Next actions", ["Enable HTTPS-Only", "Clear session"])
            Source("Rust Book", "doc.rust-lang.org", "https://doc.rust-lang.org", "Official guide")
            Table("Benchmark", ["Engine", "Latency"], [["Rust", "0.1ms"], ["JS", "4.2ms"]])
            Action("Open Rust Docs", "url", "https://doc.rust-lang.org")
            Action("Summarize page", "prompt", "Summarize this page")
            ```

            Let me know if you want deeper profiling.
        """.trimIndent()

        val doc = M1caGenUiParser.parse(reply, "Claude")
        assertTrue(doc.hasRichUi)

        val prose = doc.blocks.filterIsInstance<M1caGenUiBlock.ProseBlock>()
        assertEquals(2, prose.size)

        val metrics = doc.blocks.filterIsInstance<M1caGenUiBlock.MetricRowBlock>().single().metrics
        assertEquals(2, metrics.size)
        assertEquals("Rust Core", metrics[0].label)
        assertEquals(GenUiTone.POSITIVE, metrics[0].tone)

        val callout = doc.blocks.filterIsInstance<M1caGenUiBlock.CalloutBlock>().single()
        assertEquals("Privacy verified", callout.title)
        assertEquals(GenUiTone.POSITIVE, callout.tone)

        val trail = doc.blocks.filterIsInstance<M1caGenUiBlock.ToolTrailBlock>().single()
        assertEquals(2, trail.steps.size)
        assertEquals(GenUiStepStatus.DONE, trail.steps[0].status)
        assertEquals(GenUiStepStatus.RUNNING, trail.steps[1].status)

        val checklist = doc.blocks.filterIsInstance<M1caGenUiBlock.ChecklistBlock>().single()
        assertEquals(listOf("Enable HTTPS-Only", "Clear session"), checklist.items)

        val sources = doc.blocks.filterIsInstance<M1caGenUiBlock.SourceListBlock>().single()
        assertEquals("https://doc.rust-lang.org", sources.sources.single().url)

        val table = doc.blocks.filterIsInstance<M1caGenUiBlock.TableBlock>().single()
        assertEquals(listOf("Engine", "Latency"), table.headers)
        assertEquals(2, table.rows.size)

        val actions = doc.blocks.filterIsInstance<M1caGenUiBlock.ActionRowBlock>().single().actions
        assertEquals(GenUiActionKind.OPEN_URL, actions[0].kind)
        assertEquals(GenUiActionKind.PROMPT_ASSISTANT, actions[1].kind)
    }

    @Test
    fun genUiParserAutoUpgradesLocalAgentSummaryAndResearchOutputs() {
        // 1. Agent Checkpoint trail
        val agentText = "✓ Parsed intent\n✓ Opened Split View\n\nSplit View is ready."
        val agentDoc = M1caGenUiParser.parse(agentText, "m1ca Agent • Checkpoint")
        assertTrue(agentDoc.hasRichUi)
        val trail = agentDoc.blocks.filterIsInstance<M1caGenUiBlock.ToolTrailBlock>().single()
        assertEquals(2, trail.steps.size)
        assertEquals("Parsed intent", trail.steps[0].label)

        // 2. Page summary & anti-clickbait report
        val summaryText = """
            Rust on Android Benchmarks
            Signal: 88% • Clean Signal (14/100)

            Direct Answer:
            Rust JNI executes domain checks under 0.1ms.

            • Zero GC pauses on hot paths
            • Compiles to ARM64 and ARMv7
        """.trimIndent()
        val summaryDoc = M1caGenUiParser.parse(summaryText, "m1ca Rust AI")
        assertTrue(summaryDoc.hasRichUi)
        assertEquals(2, summaryDoc.blocks.filterIsInstance<M1caGenUiBlock.MetricRowBlock>().single().metrics.size)
        assertEquals("Direct answer", summaryDoc.blocks.filterIsInstance<M1caGenUiBlock.CalloutBlock>().single().title)
        assertEquals(2, summaryDoc.blocks.filterIsInstance<M1caGenUiBlock.ChecklistBlock>().single().items.size)

        // 3. Plain text falls back cleanly to ProseBlock
        val plainDoc = M1caGenUiParser.parse("Just a normal answer with no blocks.", "m1ca AI")
        assertFalse(plainDoc.hasRichUi)
        assertEquals(1, plainDoc.blocks.size)
        assertTrue(plainDoc.blocks.single() is M1caGenUiBlock.ProseBlock)
    }
}
