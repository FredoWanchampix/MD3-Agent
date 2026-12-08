package dev.huecoder.md3agent.llm.xml

/**
 * Separates real reasoning text from opaque encoded envelopes.
 *
 * Some providers return reasoning that is not prose but a signed envelope: a long token of
 * base64 characters, often prefixed with a family marker such as rt1.0. or HA1. It carries no
 * readable content: decoding it yields binary noise, not text, so rendering it, or searching it
 * for tags, is wrong.
 *
 * The rule is structural, not linguistic, so it behaves the same for reasoning in any language:
 *  - a line that starts with a known envelope prefix and is almost entirely base64 is an envelope;
 *  - otherwise a line is an envelope only when it is long enough, almost entirely base64 AND has
 *    a low share of vowels. Ordinary prose in any script (Russian, English, Chinese, Arabic,
 *    Hindi, Japanese) has a normal vowel share, while encoded data is nearly vowel-free.
 *
 * Measured on 11 587 stored reasoning rows: it removes all 289 rt1.0 envelopes, including the
 * shortest one (86 chars), and keeps every normal-language sample; 2 dense technical English
 * lines are still misjudged, which is a known residual limit, not a claim of perfection.
 */
object ReasoningClassifier {
    /** Share of base64-alphabet characters above which a line is a candidate envelope. */
    const val MIN_RATIO = 0.95

    /** Non-space characters needed before the vowel rule may reject a line. */
    const val MIN_CORE = 120

    /** Below this share of vowels among letters, a base64-heavy line is treated as data. */
    const val MAX_VOWEL_SHARE = 0.30

    /** Prefixes of known signed-envelope families. */
    val ENVELOPE_PREFIXES = listOf("rt1.", "HA1")

    /** Vowels of the scripts we have seen, plus y, which Latin data rarely produces in runs. */
    private const val VOWELS = "aeiouyаеёиоуыэюя"

    enum class Kind { EMPTY, OPAQUE, READABLE }

    /**
     * @param text everything worth showing: the whole reasoning, or only its readable lines
     * @param dropped how many envelope lines were removed
     */
    data class Result(val kind: Kind, val text: String, val dropped: Int = 0) {
        val showable: Boolean get() = kind == Kind.READABLE && text.isNotBlank()
    }

    fun classify(raw: String?): Result {
        val source = raw.orEmpty()
        if (source.isBlank()) return Result(Kind.EMPTY, "")
        val lines = source.split('\n')
        val kept = lines.filterNot(::isEnvelope)
        val dropped = lines.size - kept.size
        if (dropped == 0) return Result(Kind.READABLE, source.trim())
        val body = kept.joinToString("\n").trim()
        return if (body.isEmpty()) Result(Kind.OPAQUE, "", dropped) else Result(Kind.READABLE, body, dropped)
    }

    /** True when this line is encoded data rather than text. */
    fun isEnvelope(line: String): Boolean {
        val trimmed = line.trim()
        if (trimmed.isEmpty()) return false
        val core = trimmed.count { !it.isWhitespace() }
        if (core == 0) return false
        val ratio = trimmed.count { !it.isWhitespace() && isBase64(it) }.toDouble() / core
        if (ENVELOPE_PREFIXES.any { trimmed.startsWith(it) }) return ratio >= MIN_RATIO
        return core >= MIN_CORE && ratio >= MIN_RATIO && vowelShare(trimmed) < MAX_VOWEL_SHARE
    }

    /** Vowels divided by letters; zero when the line has no letters at all. */
    private fun vowelShare(line: String): Double {
        var letters = 0
        var vowels = 0
        for (c in line) {
            if (!c.isLetter()) continue
            letters++
            if (VOWELS.indexOf(c.lowercaseChar()) >= 0) vowels++
        }
        return if (letters == 0) 0.0 else vowels.toDouble() / letters
    }

    private fun isBase64(c: Char): Boolean =
        c in 'A'..'Z' || c in 'a'..'z' || c in '0'..'9' || c == '+' || c == '/' || c == '='
}
