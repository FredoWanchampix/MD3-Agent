package dev.huecoder.md3agent.data.db

/**
 * Reassembles full [MessageEntity] objects from the window-safe projections in [MessageDao].
 *
 * A single message row can exceed Android's ~2 MB CursorWindow limit (observed on-device: a
 * 2.2 MB `reasoningTraceJson`). Loading it with `SELECT *` throws
 * [android.database.sqlite.SQLiteBlobTooBigException] and crashes the app the moment a chat is
 * opened. Instead we read the small columns ([MessageMeta]) and the heavy columns separately:
 *  - [MessageDao.payloads]: all large columns except `reasoningTraceJson` (max observed ~503 KB,
 *    window-safe per row), fetched in [BATCH_IDS] slices to stay under SQLite's variable limit.
 *  - [MessageDao.traces]: whole `reasoningTraceJson` for rows at/below [LARGE_TRACE_CHARS].
 *  - [MessageDao.traceChunks]: oversized traces streamed in [CHUNK_CHARS]-character pieces via
 *    SQL `substr`, so no single cursor row can blow the window.
 *
 * Two assembly modes:
 *  - [loadFull] includes `reasoningTraceJson` — for the conversation/history path (prompt building
 *    and reasoning replay).
 *  - [loadForUi] drops `reasoningTraceJson` (the chat UI never renders it), which both avoids the
 *    oversized-row crash and keeps a multi-megabyte string off the UI thread.
 */
class MessagePayloadLoader(private val dao: MessageDao) {

    suspend fun loadFull(metas: List<MessageMeta>): List<MessageEntity> {
        if (metas.isEmpty()) return emptyList()
        val ids = metas.map { it.id }
        val payloads = loadPayloads(ids)
        val traces = loadTraces(ids)
        return metas.map { meta -> assemble(meta, payloads[meta.id], traces[meta.id]) }
    }

    suspend fun loadForUi(metas: List<MessageMeta>): List<MessageEntity> {
        if (metas.isEmpty()) return emptyList()
        val payloads = loadPayloads(metas.map { it.id })
        return metas.map { meta -> assemble(meta, payloads[meta.id], trace = null) }
    }

    private suspend fun loadPayloads(ids: List<String>): Map<String, MessagePayload> {
        val out = HashMap<String, MessagePayload>(ids.size)
        ids.chunked(BATCH_IDS).forEach { slice ->
            dao.payloads(slice).forEach { out[it.id] = it }
        }
        return out
    }

    /**
     * Returns id -> reasoningTraceJson. SQLite `length()` counts CHARACTERS, but the CursorWindow
     * limit is in BYTES, so [LARGE_TRACE_CHARS] is set conservatively for worst-case 4-byte UTF-8.
     * Oversized rows are streamed chunk by chunk and joined.
     */
    private suspend fun loadTraces(ids: List<String>): Map<String, String> {
        val lengths = HashMap<String, Int>()
        ids.chunked(BATCH_IDS).forEach { slice ->
            dao.traceLengths(slice).forEach { lengths[it.id] = it.len }
        }
        if (lengths.isEmpty()) return emptyMap()
        val small = lengths.filterValues { it <= LARGE_TRACE_CHARS }.keys.toList()
        val big = lengths.filterValues { it > LARGE_TRACE_CHARS }
        val result = HashMap<String, String>(lengths.size)
        small.chunked(BATCH_IDS).forEach { slice ->
            dao.traces(slice).forEach { row -> row.reasoningTraceJson?.let { result[row.id] = it } }
        }
        big.forEach { (id, len) ->
            val sb = StringBuilder(len + CHUNK_CHARS)
            dao.traceChunks(id, CHUNK_CHARS).forEach { sb.append(it) }
            result[id] = sb.toString()
        }
        return result
    }

    private fun assemble(meta: MessageMeta, payload: MessagePayload?, trace: String?): MessageEntity =
        MessageEntity(
            id = meta.id,
            chatId = meta.chatId,
            role = meta.role,
            content = payload?.content ?: "",
            reasoning = payload?.reasoning,
            status = meta.status,
            errorText = payload?.errorText,
            createdAt = meta.createdAt,
            modelId = meta.modelId,
            toolCallsJson = payload?.toolCallsJson,
            toolCallId = meta.toolCallId,
            attachmentsJson = payload?.attachmentsJson,
            finishedAt = meta.finishedAt,
            promptTokens = meta.promptTokens,
            completionTokens = meta.completionTokens,
            cachedTokens = meta.cachedTokens,
            contextNote = payload?.contextNote,
            reasoningTraceJson = trace,
            parentId = meta.parentId,
        )

    private companion object {
        /** Characters per substr slice for the oversized-trace streaming read (≤ ~1 MB even at 4 B/char). */
        const val CHUNK_CHARS = 256_000
        /** Traces at/below this many CHARACTERS are read whole; conservative for 4-byte UTF-8 (≤ ~1.6 MB). */
        const val LARGE_TRACE_CHARS = 400_000
        /** Max ids per IN(...) batch — stays well under SQLite's host-parameter limit. */
        const val BATCH_IDS = 200
    }
}
