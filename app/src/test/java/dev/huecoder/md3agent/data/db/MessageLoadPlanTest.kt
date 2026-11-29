package dev.huecoder.md3agent.data.db

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MessageLoadPlanTest {
    private fun row(id: String, content: Int = 0, reasoning: Int = 0, toolCalls: Int = 0, trace: Int = 0) =
        MessageRowSize(
            id = id,
            contentLen = content,
            reasoningLen = reasoning,
            toolCallsLen = toolCalls,
            traceLen = trace,
            attachmentsLen = 0,
            errorLen = 0,
            noteLen = 0,
        )

    @Test
    fun `small rows are batch-safe`() {
        val plan = MessageLoadPlan.classify(listOf(row("a", content = 100), row("b", reasoning = 500)))
        assertEquals(listOf("a", "b"), plan.safeIds)
        assertTrue(plan.oversizedIds.isEmpty())
    }

    @Test
    fun `a 2 MB trace is oversized and not batch-safe`() {
        val plan = MessageLoadPlan.classify(listOf(row("big", trace = 2_212_159), row("small", content = 300)))
        assertEquals(listOf("small"), plan.safeIds)
        assertEquals(listOf("big"), plan.oversizedIds)
    }

    @Test
    fun `total is the sum of every column, so a row oversized only via content is caught`() {
        val justUnder = MessageLoadPlan.SAFE_ROW_CHARS
        val safe = row("safe", content = justUnder)
        val over = row("over", content = justUnder + 1)
        val plan = MessageLoadPlan.classify(listOf(safe, over))
        assertEquals(listOf("safe"), plan.safeIds)
        assertEquals(listOf("over"), plan.oversizedIds)
    }

    @Test
    fun `combined columns can push a row over even when each is small`() {
        val third = MessageLoadPlan.SAFE_ROW_CHARS / 3
        val combined = row("x", content = third, reasoning = third, toolCalls = third, trace = third)
        val plan = MessageLoadPlan.classify(listOf(combined))
        // 4 * (SAFE/3) > SAFE -> oversized
        assertEquals(listOf("x"), plan.oversizedIds)
    }

    @Test
    fun `empty input yields an empty plan`() {
        val plan = MessageLoadPlan.classify(emptyList())
        assertTrue(plan.safeIds.isEmpty() && plan.oversizedIds.isEmpty())
    }

    @Test
    fun `chunk and budget constants stay window-safe under 4-byte UTF-8`() {
        // 4 bytes per char worst case must stay under the ~2 MB CursorWindow.
        assertTrue(MessageLoadPlan.CHUNK_CHARS * 4 < 2 * 1024 * 1024)
        assertTrue(MessageLoadPlan.SAFE_ROW_CHARS * 4 < 2 * 1024 * 1024)
    }
}
