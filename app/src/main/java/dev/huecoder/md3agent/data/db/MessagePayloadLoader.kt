package dev.huecoder.md3agent.data.db

/**
 * Reassembles full [MessageEntity] objects from the window-safe projections in [MessageDao].
 *
 * A single message row can exceed Android's ~2 MB CursorWindow (observed on-device: a 2.2 MB
 * `reasoningTraceJson`, and a 500 KB `content`). Reading it with `SELECT *` throws
 * [android.database.sqlite.SQLiteBlobTooBigException] and crashes the app the moment a chat is
 * opened.
 *
 * The loader reads the small columns ([MessageMeta]) first, measures every heavy column with
 * [MessageDao.rowSizes], and then splits the rows via [MessageLoadPlan.classify]:
 *  - rows whose total size is window-safe are read whole in batched [MessageDao.payloads] calls;
 *  - oversized rows are streamed column by column through `substr` chunk queries
 *    ([MessageDao.contentChunks], [MessageDao.reasoningChunks], [MessageDao.toolCallsChunks],
 *    [MessageDao.traceChunks]), so no single cursor row can blow the window.
 *
 * Two assembly modes:
 *  - [loadFull] includes `reasoningTraceJson` — for the conversation/history path (prompt building
 *    and reasoning replay).
 *  - [loadForUi] drops `reasoningTraceJson` (the chat UI never renders it), which both avoids the
 *    oversized-row crash and keeps a multi-megabyte string off the UI thread.
 */
class MessagePayloadLoader(private val dao: MessageDao) {

    suspend fun loadFull(metas: List<MessageMeta>): List<MessageEntity> =
        load(metas, includeTrace = true)

    suspend fun loadForUi(metas: List<MessageMeta>): List<MessageEntity> =
        load(metas, includeTrace = false)

    private suspend fun load(metas: List<MessageMeta>, includeTrace: Boolean): List<MessageEntity> {
        if (metas.isEmpty()) return emptyList()
        val ids = metas.map { it.id }

        val sizes = HashMap<String, MessageRowSize>(ids.size)
        ids.chunked(MessageLoadPlan.BATCH_IDS).forEach { slice ->
            dao.rowSizes(slice).forEach { sizes[it.id] = it }
        }
        val plan = MessageLoadPlan.classify(ids.mapNotNull { sizes[it] })

        val payloads = HashMap<String, MessagePayload>()
        plan.safeIds.chunked(MessageLoadPlan.BATCH_IDS).forEach { slice ->
            dao.payloads(slice).forEach { payloads[it.id] = it }
        }

        val traces = if (includeTrace) loadTraces(plan, sizes) else emptyMap()
        val oversized = if (plan.oversizedIds.isNotEmpty()) loadOversized(plan.oversizedIds, sizes, includeTrace) else emptyMap()

        return metas.map { meta ->
            val payload = payloads[meta.id] ?: oversized[meta.id]?.payload
            val trace = if (includeTrace) (oversized[meta.id]?.trace ?: traces[meta.id]) else null
            assemble(meta, payload, trace)
        }
    }

    /** Whole traces for the batch-safe rows only (oversized traces are streamed in [loadOversized]). */
    private suspend fun loadTraces(plan: MessageLoadPlan.Plan, sizes: Map<String, MessageRowSize>): Map<String, String> {
        val ids = plan.safeIds.filter { (sizes[it]?.traceLen ?: 0) > 0 }
        if (ids.isEmpty()) return emptyMap()
        val out = HashMap<String, String>(ids.size)
        // Safe rows are small, but still batch to keep IN(...) bounded.
        ids.chunked(MessageLoadPlan.BATCH_IDS).forEach { slice ->
            dao.traces(slice).forEach { row -> row.reasoningTraceJson?.let { out[row.id] = it } }
        }
        return out
    }

    private data class Oversized(val payload: MessagePayload?, val trace: String?)

    /**
     * Streams the heavy columns of an oversized row in chunks and rebuilds a [MessagePayload].
     * Columns measured as empty are skipped entirely, so a row that is oversized because of one
     * column costs a single chunk query rather than four.
     */
    private suspend fun loadOversized(
        ids: List<String>,
        sizes: Map<String, MessageRowSize>,
        includeTrace: Boolean,
    ): Map<String, Oversized> {
        val out = HashMap<String, Oversized>(ids.size)
        ids.forEach { id ->
            val size = sizes[id]
            val extras = dao.extras(id)
            val content = if ((size?.contentLen ?: 0) > 0) readChunks { dao.contentChunks(id, it) } else ""
            val reasoning = if ((size?.reasoningLen ?: 0) > 0) readChunks { dao.reasoningChunks(id, it) }.ifEmpty { null } else null
            val toolCalls = if ((size?.toolCallsLen ?: 0) > 0) readChunks { dao.toolCallsChunks(id, it) }.ifEmpty { null } else null
            val trace = if (includeTrace && (size?.traceLen ?: 0) > 0) readChunks { dao.traceChunks(id, it) }.ifEmpty { null } else null
            val payload = MessagePayload(
                id = id,
                content = content,
                reasoning = reasoning,
                toolCallsJson = toolCalls,
                attachmentsJson = extras?.attachmentsJson,
                errorText = extras?.errorText,
                contextNote = extras?.contextNote,
            )
            out[id] = Oversized(payload, trace)
        }
        return out
    }

    /** Reads a chunked column query into one String. The lambda is suspending (it hits the DAO). */
    private suspend fun readChunks(read: suspend (Int) -> List<String>): String {
        val sb = StringBuilder()
        read(MessageLoadPlan.CHUNK_CHARS).forEach { sb.append(it) }
        return sb.toString()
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
            costUsd = meta.costUsd,
            contextNote = payload?.contextNote,
            reasoningTraceJson = trace,
            parentId = meta.parentId,
        )
}
