package dev.huecoder.md3agent.llm.xml

/**
 * Extracts XML-style tool calls from one assistant response.
 *
 * Only the agent's own message text is ever passed here, never tool output, so markup coming out
 * of a file or a command log cannot trigger a call. The returned text has the recognised blocks
 * removed, so the same markup is not shown to the user twice.
 */
object XmlToolExtractor {
    data class Extracted(
        val calls: List<XmlToolCall>,
        val rejections: List<XmlRejection>,
        val text: String,
    ) {
        val hasCalls: Boolean get() = calls.isNotEmpty()
    }

    fun extract(text: String): Extracted {
        if (!XmlToolCallParser.looksLikeToolCall(text)) return Extracted(emptyList(), emptyList(), text)
        val parsed = XmlToolCallParser.parse(text)
        return Extracted(parsed.calls, parsed.rejections, strip(text))
    }

    /** Removes complete invoke blocks; a malformed block is kept so the user can see what happened. */
    private fun strip(text: String): String {
        val open = Regex("""<\s*invoke\b[^>]*>""", RegexOption.IGNORE_CASE)
        val close = Regex("""<\s*/\s*invoke\s*>""", RegexOption.IGNORE_CASE)
        val out = StringBuilder(text.length)
        var from = 0
        while (true) {
            val o = open.find(text, from) ?: break
            val c = close.find(text, o.range.last + 1) ?: break
            out.append(text, from, o.range.first)
            from = c.range.last + 1
        }
        out.append(text, from, text.length)
        return out.toString().trim()
    }
}
