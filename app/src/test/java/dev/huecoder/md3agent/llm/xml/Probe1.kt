package dev.huecoder.md3agent.llm.xml

import org.junit.Assert.assertEquals
import org.junit.Test

class Probe1 {
    @Test
    fun minimal() {
        val r = XmlToolCallParser.parse("&lt;invoke name=\"run_command\"&gt;&lt;parameter name=\"command\"&gt;ls -la&lt;/parameter&gt;&lt;/invoke&gt;")
        assertEquals(1, r.calls.size)
    }
}
