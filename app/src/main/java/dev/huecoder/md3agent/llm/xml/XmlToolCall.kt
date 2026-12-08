package dev.huecoder.md3agent.llm.xml

/**
 * One tool call recovered from XML-style markup.
 *
 * @param name the tool name exactly as written in the attribute
 * @param parameters parameter name to raw text, in document order
 */
data class XmlToolCall(val name: String, val parameters: List<Pair<String, String>>)

/** Outcome of [XmlToolCallParser.parse]: the recovered calls plus the blocks that were rejected. */
data class XmlParseResult(
    val calls: List<XmlToolCall>,
    val rejections: List<XmlRejection>,
) {
    val hasRejections: Boolean get() = rejections.isNotEmpty()
}

/**
 * A block that looked like a tool call but was not executed.
 *
 * @param code machine-readable reason, see the constants in [XmlErrors]
 * @param preview first characters of the block, never the whole text
 */
data class XmlRejection(val code: String, val preview: String)

object XmlErrors {
    const val MALFORMED = "malformed tool call"
    const val TOO_LARGE = "tool call value too large"
    const val TOO_MANY_PARAMETERS = "too many parameters"
    const val NESTED_INVOKE = "nested invoke block"
    const val UNKNOWN_TOOL = "unknown tool"
    const val MISSING_ARGUMENT = "missing required argument"
    const val UNEXPECTED_ARGUMENT = "unexpected argument"
}
