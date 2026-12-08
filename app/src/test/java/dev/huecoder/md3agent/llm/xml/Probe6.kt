package dev.huecoder.md3agent.llm.xml

import org.junit.Test

class Probe6 {
    @Test
    fun raw() {
        XmlToolCallParser.parse("<invoke name=\"a\"><parameter name=\"p\">1</parameter></invoke>")
        XmlToolCallParser.parse("<invoke name=\"run_command\"><parameter name=\"command\">a &lt; b &amp;&amp; c &gt; d</parameter></invoke>")
        XmlToolResolver.resolve("x", listOf("p" to "1"), listOf("x"), { emptyList() })
    }
}
