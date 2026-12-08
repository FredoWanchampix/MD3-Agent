package dev.huecoder.md3agent.llm.xml

import org.junit.Test

class Probe5 {
    @Test
    fun raw() {
        XmlToolCallParser.parse("&lt;invoke name=\"run_command\"&gt;&lt;parameter name=\"command\"&gt;ls -la&lt;/parameter&gt;&lt;/invoke&gt;")
        XmlToolCallParser.parse("&lt;invoke name=\"a\"&gt;&lt;parameter name=\"p\"&gt;&lt;invoke name=\"b\"&gt;&lt;parameter name=\"q\"&gt;2&lt;/parameter&gt;&lt;/invoke&gt;&lt;/parameter&gt;&lt;/invoke&gt;")
        XmlToolCallParser.parse("&lt;invoke name=\"run_command\"&gt;&lt;parameter name=\"command\"&gt;line1\n  line2&lt;/parameter&gt;&lt;/invoke&gt;")
        XmlToolCallParser.parse("&lt;invoke name=\"x\"&gt;&lt;parameter name=\"flag\"&gt;&lt;/parameter&gt;&lt;/invoke&gt;")
        XmlToolCallParser.parse("&lt;INVOKE name=\"x\"&gt;&lt;Parameter name=\"P\"&gt;1&lt;/Parameter&gt;&lt;/INVOKE&gt;")
    }
}
