package dev.huecoder.md3agent.llm.xml

import org.junit.Assert.assertEquals
import org.junit.Test

class Probe2 {
    private val raw = "&lt;invoke name=\"run_command\"&gt;&lt;parameter name=\"command\"&gt;ls -la&lt;/parameter&gt;&lt;/invoke&gt;"

    @Test
    fun minimal() {
        val r = XmlToolCallParser.parse(raw)
        assertEquals(1, r.calls.size)
        assertEquals("run_command", r.calls[0].name)
    }
}
