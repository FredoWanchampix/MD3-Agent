package dev.huecoder.md3agent.llm.xml

import org.junit.Test

class Probe4 {
    @Test
    fun raw() {
        XmlToolCallParser.parse("&lt;invoke name=\"run_command\"&gt;&lt;parameter name=\"command\"&gt;ls -la&lt;/parameter&gt;&lt;/invoke&gt;")
        XmlToolCallParser.parse("&lt;invoke name=\"a\"&gt;&lt;parameter name=\"p\"&gt;&lt;invoke name=\"b\"&gt;&lt;parameter name=\"q\"&gt;2&lt;/parameter&gt;&lt;/invoke&gt;&lt;/parameter&gt;&lt;/invoke&gt;")
    }
}
