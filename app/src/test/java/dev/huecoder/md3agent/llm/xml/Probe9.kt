package dev.huecoder.md3agent.llm.xml

import org.junit.Test

class Probe9 {
    @Test
    fun raw() {
        XmlToolCallParser.parse("&lt;invoke name=\"a\"&gt;&lt;parameter name=\"p\"&gt;1&lt;/parameter&gt;&lt;/invoke&gt;")
        XmlToolCallParser.parse("&lt;invoke name=\"run_command\"&gt;&lt;parameter name=\"command\"&gt;a &amp;lt; b &amp;amp;&amp;amp; c &amp;gt; d&lt;/parameter&gt;&lt;/invoke&gt;")
        XmlToolCallResolver.resolve("x", listOf("p" to "1"), listOf("x"), { emptyList() })
        XmlToolCallResolver.coerced("n", "42", "integer")
        XmlToolCallResolver.coerced("b", "true", "boolean")
        XmlToolCallResolver.coerced("l", "[&quot;a&quot;,&quot;b&quot;]", "array")
        XmlToolCallResolver.merge(emptyList(), emptyList())
        ReasoningClassifier.classify("text")
        ReasoningClassifier.classify("rt1.0." + "A".repeat(400))
        XmlLimits.MAX_PARAMS
        XmlErrors.MALFORMED
        XmlToolExtractor.extract("plain")
        XmlToolExtractor.extract("&lt;invoke name=\"a\"&gt;&lt;parameter name=\"p\"&gt;1&lt;/parameter&gt;&lt;/invoke&gt;")
    }
}
