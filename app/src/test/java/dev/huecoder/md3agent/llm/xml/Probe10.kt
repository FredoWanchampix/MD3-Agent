package dev.huecoder.md3agent.llm.xml

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Probe10 {
    private fun p(text: String) = XmlToolCallParser.parse(text)

    @Test
    fun parserBehaviour() {
        // 16 регистр тегов, имена параметров как есть
        val c = p("&lt;INVOKE name=\"x\"&gt;&lt;Parameter name=\"P\"&gt;1&lt;/Parameter&gt;&lt;/INVOKE&gt;")
        assertEquals(1, c.calls.size)
        assertEquals("P", c.calls[0].parameters[0].first)
        // 11 незакрытый invoke
        assertTrue(p("&lt;invoke name=\"x\"&gt;&lt;parameter name=\"p\"&gt;1&lt;/parameter&gt;").hasRejections)
        // 12 вложенный invoke не исполняется как отдельный вызов
        assertTrue(p("&lt;invoke name=\"a\"&gt;&lt;parameter name=\"p\"&gt;&lt;invoke name=\"b\"&gt;&lt;parameter name=\"q\"&gt;2&lt;/parameter&gt;&lt;/invoke&gt;&lt;/parameter&gt;&lt;/invoke&gt;").hasRejections)
        // 13 значение свыше лимита
        assertTrue(p("&lt;invoke name=\"x\"&gt;&lt;parameter name=\"p\"&gt;" + "z".repeat(XmlLimits.MAX_VALUE_CHARS + 1) + "&lt;/parameter&gt;&lt;/invoke&gt;").hasRejections)
    }

    @Test
    fun resolverBehaviour() {
        val specs = listOf(ArgumentSpec("n", "integer", true), ArgumentSpec("b", "boolean", false), ArgumentSpec("l", "array", false))
        // 8 приведение типов
        val r = XmlToolCallResolver.resolve("t", listOf("n" to "42", "b" to "true", "l" to "[1,2]"), listOf("t"), { specs })
        assertEquals(1, r.calls.size)
        val args = r.calls[0].arguments
        assertTrue(args.contains("\"n\":42"))
        assertTrue(args.contains("\"b\":true"))
        assertTrue(args.contains("\"l\":[1,2]"))
        // 9 неизвестный инструмент
        val u = XmlToolCallResolver.resolve("nope", emptyList(), listOf("run_command", "read_file"), { null })
        assertTrue(u.calls.isEmpty())
        assertTrue(u.errors[0].contains("unknown tool"))
        assertTrue(u.errors[0].contains("run_command"))
        // 10 отсутствует обязательный аргумент
        val m = XmlToolCallResolver.resolve("t", emptyList(), listOf("t"), { specs })
        assertTrue(m.calls.isEmpty())
        assertTrue(m.errors[0].contains("missing required argument"))
        // 15 дедупликация JSON/XML
        val jsonCall = dev.huecoder.md3agent.llm.ToolCall("id1", "t", "{\"n\":42}")
        val xmlCall = dev.huecoder.md3agent.llm.ToolCall("xml_0", "t", "{\"n\":42}")
        val (merged, logs) = XmlToolCallResolver.merge(listOf(jsonCall), listOf(xmlCall))
        assertEquals(1, merged.size)
        assertTrue(logs.isNotEmpty())
    }

    @Test
    fun extractorBehaviour() {
        // 14 разметка внутри вывода инструмента не исполняется: extractor вызывается только на тексте агента,
        // но проверяем, что текст без invoke не даёт вызовов
        val plain = XmlToolExtractor.extract("просто текст, без разметки")
        assertFalse(plain.hasCalls)
    }

    @Test
    fun reasoningBehaviour() {
        val blob = "rt1.0." + "A".repeat(400)
        val opaque = ReasoningClassifier.classify(blob)
        assertEquals(ReasoningClassifier.Kind.OPAQUE, opaque.kind)
        val mixed = ReasoningClassifier.classify("Обычное рассуждение на русском.\n" + blob)
        assertEquals(ReasoningClassifier.Kind.READABLE, mixed.kind)
        assertTrue(mixed.text.contains("рассуждение"))
        assertFalse(mixed.text.contains("rt1.0."))
        // 3 короткий base64 не отбрасывается
        val short = ReasoningClassifier.classify("id abc123 в тексте")
        assertTrue(short.text.contains("abc123"))
        // 4 пустая строка
        assertEquals(ReasoningClassifier.Kind.EMPTY, ReasoningClassifier.classify("").kind)
        // 6 код не считается base64
        assertEquals(ReasoningClassifier.Kind.READABLE, ReasoningClassifier.classify("fun main() { val x = mapOf(\"a\" to 1) }").kind)
        // 7 детерминизм
        assertEquals(opaque, ReasoningClassifier.classify(blob))
        // 10 кириллица и эмодзи
        val uni = ReasoningClassifier.classify("Привет 🚀 рассуждение")
        assertTrue(uni.text.contains("Привет"))
        assertTrue(uni.text.contains("🚀"))
    }
}
