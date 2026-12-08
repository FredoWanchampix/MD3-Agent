package dev.huecoder.md3agent.llm.xml

import org.junit.Assert.assertEquals
import org.junit.Test

class Probe1 {
    @Test
    fun minimal() {
        val r = XmlToolCallParser.parse("<invoke name=\"run_command\"><parameter name=\"command\">ls -la</parameter></invoke>")
        assertEquals(1, r.calls.size)
    }
}
