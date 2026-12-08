package dev.huecoder.md3agent.llm.xml

/** Limits that keep a hostile or runaway block from exhausting memory. */
object XmlLimits {
    const val MAX_VALUE_CHARS = 1_000_000
    const val MAX_PARAMS = 32
    const val PREVIEW_CHARS = 200
}
