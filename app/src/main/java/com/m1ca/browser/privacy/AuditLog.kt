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

    /** A single gate decision. */
    data class Entry(
        val timestampMs: Long,
        val host: String,
        val kind: String,
        val decision: String,
        val reason: String,
        val detail: String
    )

    private const val CAPACITY = 512

    private val entries = ArrayDeque<Entry>(CAPACITY)
    private val dropped = AtomicInteger(0)
    private val lock = Any()

    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.ROOT)

    fun recordGateDecision(
        host: String,
        kind: RequestGate.RequestKind,
        decision: RequestGate.Decision
    ) {
        val (decisionLabel, reason, detail) = when (decision) {
            is RequestGate.Decision.Allow -> Triple("allow", decision.reason.name, "")
            is RequestGate.Decision.Upgrade -> Triple("upgrade", "CLEARTEXT_UPGRADED", decision.url)
            is RequestGate.Decision.Block -> Triple("block", decision.reason.name, decision.detail)
            is RequestGate.Decision.NeedsConsent -> Triple("consent", "CLEARTEXT_ASKED", decision.host)
        }
        append(Entry(System.currentTimeMillis(), host, kind.name, decisionLabel, reason, detail))
    }

    fun recordEvent(host: String, kind: String, decision: String, reason: String, detail: String = "") {
        append(Entry(System.currentTimeMillis(), host, kind, decision, reason, detail))
    }

    private fun append(entry: Entry) {
        synchronized(lock) {
            if (entries.size >= CAPACITY) {
                entries.removeFirst()
                dropped.incrementAndGet()
            }
            entries.addLast(entry)
        }
    }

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
