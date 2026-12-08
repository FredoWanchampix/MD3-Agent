package dev.huecoder.md3agent.llm.xml

/**
 * Separates real reasoning text from opaque encoded envelopes.
 *
 * Some providers return a reasoning field that is not prose but a signed or encrypted blob:
 * long runs of base64 characters such as the rt1.0. or HA1. families, with spaces and newlines
 * sprinkled in every few dozen characters. Decoding it to look for meaning, or rendering it, is
 * wrong: it has no readable content and can be megabytes long.
 *
 * The classifier looks only at the characters of the string, so the same input always gets the
 * same answer. It never decodes the blob and never looks for tags inside it.
 */
object ReasoningClassifier {
    /** Blobs shorter than this are ordinary words, ids or hashes inside prose. */
    const val MIN_BLOB = 120

    /** Share of base64-alphabet characters above which the string is a blob. */
    const val MIN_RATIO = 0.90

    /**
     * Longest run without a space that counts as a blob marker. Prose never has runs this long:
     * ordinary words top out around 12-15 characters, while an encoded envelope wrapped every 40
     * characters already reaches 40-48 (measured on a real rt1.0 blob: 48).
     */
    const val MIN_RUN = 48

    enum class Kind { EMPTY, OPAQUE, READABLE }

    data class Result(val kind: Kind, val text: String) {
        /** True when there is readable text worth rendering. */
        val showable: Boolean get() = kind == Kind.READABLE && text.isNotBlank()
    }

    fun classify(raw: String?): Result {
        val text = raw.orEmpty()
        if (text.isBlank()) return Result(Kind.EMPTY, "")
        val stats = Stats.of(text)
        if (stats.core == 0) return Result(Kind.EMPTY, "")
        val isBlob = stats.core >= MIN_BLOB && stats.ratio() >= MIN_RATIO && stats.run >= MIN_RUN
        if (!isBlob) return Result(Kind.READABLE, text.trim())
        // Mixed block: keep the readable lines, drop the encoded ones.
        val readable = text.lineSequence()
            .filterNot { line -> Stats.of(line).let { it.core >= MIN_BLOB / 2 && it.ratio() >= MIN_RATIO && it.run >= MIN_RUN } }
            .joinToString("\n")
            .trim()
        return if (readable.isEmpty()) Result(Kind.OPAQUE, "") else Result(Kind.READABLE, readable)
    }

    /** One linear pass: non-space characters, how many are base64, and the longest base64 run. */
    private class Stats {
        var core = 0
        var b64 = 0
        var run = 0

        fun ratio(): Double = if (core == 0) 0.0 else b64.toDouble() / core

        companion object {
            fun isBase64(c: Char): Boolean =
                c in 'A'..'Z' || c in 'a'..'z' || c in '0'..'9' || c == '+' || c == '/' || c == '='

            fun of(text: CharSequence): Stats {
                val s = Stats()
                var current = 0
                for (c in text) {
                    if (c.isWhitespace()) {
                        current = 0
                        continue
                    }
                    s.core++
                    if (Stats.isBase64(c)) {
                        s.b64++
                        current++
                        if (current > s.run) s.run = current
                    } else if (c == '.' || c == '_' || c == '-') {
                        // Separators inside an encoded envelope keep the run going.
                        current++
                        if (current > s.run) s.run = current
                    } else {
                        current = 0
                    }
                }
                return s
            }
        }
    }
}
