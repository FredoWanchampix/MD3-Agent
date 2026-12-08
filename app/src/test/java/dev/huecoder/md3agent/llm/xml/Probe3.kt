package dev.huecoder.md3agent.llm.xml

import org.junit.Test

class Probe3 {
    @Test
    fun raw() {
        XmlToolCallParser.parse("&lt;invoke name=\"run_command\"&gt;&lt;parameter name=\"command\"&gt;ls -la&lt;/parameter&gt;&lt;/invoke&gt;")
    }
}
