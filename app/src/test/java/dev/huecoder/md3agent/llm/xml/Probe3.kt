package dev.huecoder.md3agent.llm.xml

import org.junit.Test

class Probe3 {
    @Test
    fun raw() {
        XmlToolCallParser.parse("<invoke name=\"run_command\"><parameter name=\"command\">ls -la</parameter></invoke>")
    }
}
