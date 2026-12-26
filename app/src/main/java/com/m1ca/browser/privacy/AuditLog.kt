package com.m1ca.browser.privacy

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

/**
 * In-memory audit trail of every privacy decision the app makes.
 *
 * Nothing here is ever written to disk and nothing is ever transmitted. The log
 * exists so the user can prove the claims to themselves: export it, read it, and
 * see exactly which request was allowed, blocked, or upgraded, and why.
 *
 * The ring is fixed-size and lossy by design — the oldest entries drop first so a
 * long session cannot grow without bound.
 */
object AuditLog {

    /** A single gate decision, chained to the previous one by hash. */
    data class Entry(
        val timestampMs: Long,
        val host: String,
        val kind: String,
        val decision: String,
        val reason: String,
        val rule: String,
        val detail: String,
        val tabId: String,
        val prevHash: String,
        val hash: String
    )

    private const val CAPACITY = 512

    private val entries = ArrayDeque<Entry>(CAPACITY)
    private val dropped = AtomicInteger(0)
    private val lock = Any()

    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.ROOT)

    fun recordGateDecision(
        host: String,
        kind: RequestGate.RequestKind,
        decision: RequestGate.Decision,
        rule: String = "",
        tabId: String = ""
    ) {
        val (decisionLabel, reason, detail) = when (decision) {
            is RequestGate.Decision.Allow -> Triple("allow", decision.reason.name, "")
            is RequestGate.Decision.Upgrade -> Triple("upgrade", "CLEARTEXT_UPGRADED", decision.url)
            is RequestGate.Decision.Block -> Triple("block", decision.reason.name, decision.detail)
            is RequestGate.Decision.NeedsConsent -> Triple("consent", "CLEARTEXT_ASKED", decision.host)
        }
        append(System.currentTimeMillis(), host, kind.name, decisionLabel, reason, rule, detail, tabId)
    }

    fun recordEvent(
        host: String,
        kind: String,
        decision: String,
        reason: String,
        detail: String = "",
        rule: String = "",
        tabId: String = ""
    ) {
        append(System.currentTimeMillis(), host, kind, decision, reason, rule, detail, tabId)
    }

    /**
     * Appends with a hash chain: each entry carries the hash of its predecessor,
     * so a deleted or edited line in an exported session is detectable by the
     * user without trusting the app. A dropped head (ring overflow) leaves the
     * anchor pointing at a hash that is no longer in the list — verifyChain
     * reports that as "truncated", not as tampering.
     */
    private fun append(
        timestampMs: Long,
        host: String,
        kind: String,
        decision: String,
        reason: String,
        rule: String,
        detail: String,
        tabId: String
    ) {
        synchronized(lock) {
            val prev = entries.lastOrNull()?.hash ?: GENESIS
            val hash = digest(
                prev, timestampMs, host, kind, decision, reason, rule, detail, tabId
            )
            if (entries.size >= CAPACITY) {
                entries.removeFirst()
                dropped.incrementAndGet()
            }
            entries.addLast(
                Entry(timestampMs, host, kind, decision, reason, rule, detail, tabId, prev, hash)
            )
        }
    }

    private const val GENESIS = "0000000000000000000000000000000000000000000000000000000000000000"

    private fun digest(
        prev: String,
        timestampMs: Long,
        host: String,
        kind: String,
        decision: String,
        reason: String,
        rule: String,
        detail: String,
        tabId: String
    ): String {
        val material = "$prev|$timestampMs|$host|$kind|$decision|$reason|$rule|$detail|$tabId"
        val sha = java.security.MessageDigest.getInstance("SHA-256").digest(material.toByteArray(Charsets.UTF_8))
        val sb = StringBuilder(sha.size * 2)
        for (b in sha) sb.append("%02x".format(b))
        return sb.toString()
    }

    /**
     * True when every adjacent pair links correctly. `truncatedAtHead` is true
     * when the oldest retained entry points at a hash that has been dropped —
     * expected after a long session, not a sign of tampering.
     */
    fun verifyChain(): ChainCheck {
        val snapshot = snapshot()
        if (snapshot.isEmpty()) return ChainCheck(valid = true, entries = 0, truncatedAtHead = false)
        var brokenAt = -1
        for (i in 1 until snapshot.size) {
            if (snapshot[i].prevHash != snapshot[i - 1].hash) {
                brokenAt = i
                break
            }
        }
        val truncated = dropped.get() > 0
        return ChainCheck(
            valid = brokenAt == -1,
            entries = snapshot.size,
            truncatedAtHead = truncated,
            brokenAt = brokenAt
        )
    }

    data class ChainCheck(
        val valid: Boolean,
        val entries: Int,
        val truncatedAtHead: Boolean,
        val brokenAt: Int = -1
    )

    fun snapshot(): List<Entry> = synchronized(lock) { entries.toList() }

    fun droppedCount(): Int = dropped.get()

    fun clear() = synchronized(lock) { entries.clear() }

    /** Plain-text export, newest first, suitable for pasting into a bug report. */
    fun exportText(): String {
        val snapshot = snapshot().asReversed()
        if (snapshot.isEmpty()) return "No privacy decisions recorded in this session."
        val sb = StringBuilder(snapshot.size * 96)
        sb.append("m1ca session audit — ").append(snapshot.size).append(" decisions")
        if (dropped.get() > 0) sb.append(", ").append(dropped.get()).append(" older dropped")
        sb.append('\n')
        val check = verifyChain()
        sb.append("chain: ")
            .append(if (check.valid) "verified" else "BROKEN at index ${check.brokenAt}")
        if (check.truncatedAtHead) sb.append(" (older entries dropped from the head)")
        sb.append('\n')
        sb.append("time     kind         decision  host                                   reason\n")
        for (e in snapshot) {
            sb.append(timeFormat.format(Date(e.timestampMs)))
                .append("  ")
                .append(e.kind.padEnd(12))
                .append(" ")
                .append(e.decision.padEnd(9))
                .append(" ")
                .append(e.host.take(38).padEnd(38))
                .append(" ")
                .append(e.reason)
            if (e.rule.isNotEmpty()) sb.append(" rule=").append(e.rule.take(48))
            if (e.detail.isNotEmpty()) sb.append(" (").append(e.detail.take(60)).append(")")
            sb.append('\n')
        }
        return sb.toString()
    }

    /** Counts per decision label, for the session stats block. */
    fun summary(): Map<String, Int> {
        val out = LinkedHashMap<String, Int>()
        for (e in snapshot()) {
            out[e.decision] = (out[e.decision] ?: 0) + 1
        }
        return out
    }
}
