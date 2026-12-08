package dev.huecoder.md3agent.llm.xml

import org.junit.Test

class Probe5 {
    @Test
    fun raw() {
        XmlToolCallParser.parse("<invoke name=\"run_command\"><parameter name=\"command\">ls -la</parameter></invoke>")
        XmlToolCallParser.parse("<invoke name=\"a\"><parameter name=\"p\"><invoke name=\"b\"><parameter name=\"q\">2</parameter></invoke></parameter></invoke>")
        XmlToolCallParser.parse("<invoke name=\"run_command\"><parameter name=\"command\">line1\n  line2</parameter></invoke>")
        XmlToolCallParser.parse("<invoke name=\"x\"><parameter name=\"flag\"></parameter></invoke>")
        XmlToolCallParser.parse("<INVOKE name=\"x\"><Parameter name=\"P\">1</Parameter></INVOKE>")
    }
}
