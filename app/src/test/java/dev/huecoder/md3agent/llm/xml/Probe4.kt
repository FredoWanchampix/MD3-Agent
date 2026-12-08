package dev.huecoder.md3agent.llm.xml

import org.junit.Test

class Probe4 {
    @Test
    fun raw() {
        XmlToolCallParser.parse("<invoke name=\"run_command\"><parameter name=\"command\">ls -la</parameter></invoke>")
        XmlToolCallParser.parse("<invoke name=\"a\"><parameter name=\"p\"><invoke name=\"b\"><parameter name=\"q\">2</parameter></invoke></parameter></invoke>")
    }
}
