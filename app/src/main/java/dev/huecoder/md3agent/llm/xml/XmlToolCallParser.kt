package dev.huecoder.md3agent.llm.xml

/**
 * Recovering parser for XML-style tool calls.
 *
 * Some models answer with markup instead of a JSON tool call, for example an invoke tag with
 * name attribute holding parameter tags whose name attribute names the argument and whose body
 * is the value. This parser turns that back into [XmlToolCall]s so the chat does not end just
 * because the call was not JSON.
 *
 * Rules implemented here, matching the specification:
 *  - tag names are matched case-insensitively, parameter names are kept verbatim;
 *  - the value is the literal text between an opening parameter tag and the next closing tag,
 *    so raw angle brackets inside a value (code, JSON, diffs) are preserved;
 *  - entities are decoded exactly once;
 *  - multi-line values keep their newlines and indentation, only the edges are trimmed;
 *  - several invoke blocks are returned in document order;
 *  - a block with an unclosed tag, a nested invoke, too many parameters or an oversized value is
 *    rejected instead of executed.
 *
 * The parser is pure: same input, same output, no settings and no side effects.
 */
object XmlToolCallParser {
    private const val INVOKE = "invoke"
    private const val PARAMETER = "parameter"
    private const val NAME = "name"

    private val INVOKE_OPEN = Regex("""<\s*invoke\b([^>]*)>""", RegexOption.IGNORE_CASE)
    private val INVOKE_CLOSE = Regex("""<\s*/\s*invoke\s*>""", RegexOption.IGNORE_CASE)
    private val PARAM_OPEN = Regex("""<\s*parameter\b([^>]*)>""", RegexOption.IGNORE_CASE)
    private val PARAM_CLOSE = Regex("""<\s*/\s*parameter\s*>""", RegexOption.IGNORE_CASE)
    private val ATTR = Regex("""([\w-]+)\s*=\s*"([^"]*)"""")
    private val TAG_LIKE = Regex("""<\s*/?\s*($INVOKE|$PARAMETER)\b""", RegexOption.IGNORE_CASE)

    /** True when the text contains any invoke or parameter tag at all. */
    fun looksLikeToolCall(text: String): Boolean = TAG_LIKE.containsMatchIn(text)

    fun parse(text: String): XmlParseResult {
        val calls = ArrayList<XmlToolCall>()
        val rejected = ArrayList<XmlRejection>()
        var from = 0
        while (true) {
            val open = INVOKE_OPEN.find(text, from) ?: break
            val close = INVOKE_CLOSE.find(text, open.range.last + 1)
            if (close == null) {
                rejected += XmlRejection(XmlErrors.MALFORMED, preview(text.substring(open.range.first)))
                break
            }
            val whole = text.substring(open.range.first, close.range.last + 1)
            val inner = text.substring(open.range.last + 1, close.range.first)
            val name = ATTR.findAll(open.groupValues[1]).firstOrNull { it.groupValues[1].equals(NAME, true) }?.groupValues?.get(2)?.trim()
            if (name.isNullOrEmpty()) {
                rejected += XmlRejection(XmlErrors.MALFORMED, preview(whole))
                from = close.range.last + 1
                continue
            }
            if (INVOKE_OPEN.containsMatchIn(inner)) {
                rejected += XmlRejection(XmlErrors.NESTED_INVOKE, preview(whole))
                from = close.range.last + 1
                continue
            }
            val parameters = ArrayList<Pair<String, String>>()
            var problem: String? = null
            var cursor = 0
            while (true) {
                val pOpen = PARAM_OPEN.find(inner, cursor) ?: break
                val pClose = PARAM_CLOSE.find(inner, pOpen.range.last + 1)
                if (pClose == null) { problem = XmlErrors.MALFORMED; break }
                val pName = ATTR.findAll(pOpen.groupValues[1]).firstOrNull { it.groupValues[1].equals(NAME, true) }?.groupValues?.get(2)?.trim()
                if (pName.isNullOrEmpty()) { problem = XmlErrors.MALFORMED; break }
                val raw = inner.substring(pOpen.range.last + 1, pClose.range.first)
                if (raw.length > XmlLimits.MAX_VALUE_CHARS) { problem = XmlErrors.TOO_LARGE; break }
                if (parameters.size >= XmlLimits.MAX_PARAMS) { problem = XmlErrors.TOO_MANY_PARAMETERS; break }
                parameters += pName to Entities.decodeOnce(raw).trim()
                cursor = pClose.range.last + 1
            }
            if (problem != null) rejected += XmlRejection(problem, preview(whole))
            else calls += XmlToolCall(name, parameters)
            from = close.range.last + 1
        }
        return XmlParseResult(calls, rejected)
    }

    private fun preview(text: String): String = text.trim().take(XmlLimits.PREVIEW_CHARS)
}

/** Decodes the five XML entities exactly once, leaving anything else untouched. */
internal object Entities {
    fun decodeOnce(raw: String): String {
        if (!raw.contains('&')) return raw
        val out = StringBuilder(raw.length)
        var i = 0
        while (i < raw.length) {
            val c = raw[i]
            if (c == '&') {
                val semi = raw.indexOf(';', i + 1)
                val decoded = if (semi > i && semi - i <= 6) named(raw.substring(i + 1, semi)) else null
                if (decoded != null) {
                    out.append(decoded)
                    i = semi + 1
                    continue
                }
            }
            out.append(c)
            i++
        }
        return out.toString()
    }

    private fun named(name: String): String? = when (name) {
        "lt" -> "<"
        "gt" -> ">"
        "amp" -> "&"
        "quot" -> "\""
        "apos" -> "'"
        else -> null
    }
}
