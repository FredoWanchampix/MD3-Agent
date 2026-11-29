package dev.huecoder.md3agent.data.db

/**
 * Pure decision: which rows can be read whole in a batched `SELECT` and which must be streamed
 * column by column, because a single row would exceed Android's ~2 MB CursorWindow.
 *
 * Kept free of Android/Room dependencies so it is unit-testable on the JVM. The byte budget is
 * conservative: SQLite `length()` reports CHARACTERS, while the window limit is BYTES and UTF-8 can
 * take up to 4 bytes per character, so we assume the worst case (4 B/char) and stay far below 2 MB.
 */
object MessageLoadPlan {
    /** Characters that, even at 4 bytes each, stay well inside the ~2 MB CursorWindow. */
    const val SAFE_ROW_CHARS = 400_000

    /** Characters per substr slice when streaming an oversized column (4 B/char -> ~1 MB). */
    const val CHUNK_CHARS = 200_000

    /** Max ids per IN(...) batch — far under SQLite's host-parameter limit. */
    const val BATCH_IDS = 200

    fun classify(rows: List<MessageRowSize>): Plan {
        val safe = mutableListOf<MessageRowSize>()
        val oversized = mutableListOf<MessageRowSize>()
        rows.forEach { row ->
            if (row.totalChars <= SAFE_ROW_CHARS) safe += row else oversized += row
        }
        return Plan(safe, oversized)
    }

    data class Plan(val safe: List<MessageRowSize>, val oversized: List<MessageRowSize>) {
        val safeIds: List<String> get() = safe.map { it.id }
        val oversizedIds: List<String> get() = oversized.map { it.id }
    }
}
