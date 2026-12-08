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
        val c = p("<INVOKE name=\"x\"><Parameter name=\"P\">1</Parameter></INVOKE>")
        assertEquals(1, c.calls.size)
        assertEquals("P", c.calls[0].parameters[0].first)
        // 11 незакрытый invoke
        assertTrue(p("<invoke name=\"x\"><parameter name=\"p\">1</parameter>").hasRejections)
        // 12 вложенный invoke не исполняется как отдельный вызов
        assertTrue(p("<invoke name=\"a\"><parameter name=\"p\"><invoke name=\"b\"><parameter name=\"q\">2</parameter></invoke></parameter></invoke>").hasRejections)
        // 13 значение свыше лимита
        assertTrue(p("<invoke name=\"x\"><parameter name=\"p\">" + "z".repeat(XmlLimits.MAX_VALUE_CHARS + 1) + "</parameter></invoke>").hasRejections)
    }

    @Test
    fun resolverBehaviour() {
        val specs = listOf(ArgumentSpec("n", "integer", true), ArgumentSpec("b", "boolean", false), ArgumentSpec("l", "array", false))
        // 8 приведение типов
        val r = XmlToolResolver.resolve("t", listOf("n" to "42", "b" to "true", "l" to "[1,2]"), listOf("t"), { specs })
        assertEquals(1, r.calls.size)
        val args = r.calls[0].arguments
        assertTrue(args.contains("\"n\":42"))
        assertTrue(args.contains("\"b\":true"))
        assertTrue(args.contains("\"l\":[1,2]"))
        // 9 неизвестный инструмент
        val u = XmlToolResolver.resolve("nope", emptyList(), listOf("run_command", "read_file"), { null })
        assertTrue(u.calls.isEmpty())
        assertTrue(u.errors[0].contains("unknown tool"))
        assertTrue(u.errors[0].contains("run_command"))
        // 10 отсутствует обязательный аргумент
        val m = XmlToolResolver.resolve("t", emptyList(), listOf("t"), { specs })
        assertTrue(m.calls.isEmpty())
        assertTrue(m.errors[0].contains("missing required argument"))
        // 15 дедупликация JSON/XML
        val jsonCall = dev.huecoder.md3agent.llm.ToolCall("id1", "t", "{\"n\":42}")
        val xmlCall = dev.huecoder.md3agent.llm.ToolCall("xml_0", "t", "{\"n\":42}")
        val (merged, logs) = XmlToolResolver.merge(listOf(jsonCall), listOf(xmlCall))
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
        // 11 реальный rt1.0-конверт владельца (154 символа, серия 48) тоже непрозрачен:
        // длина тела меньше прежнего порога 200, поэтому он просачивался в интерфейс.
        val envelope = "rt1.0.XaFHFmCPvWZeFe6pWjYIGj1qrq7xrB5X+RGcG93Ed3 SOZGTD6D9rsewglesjLIshriFkFIFpVQOVctolECMpY8// C1Twx8dyresAlocbutm3b9yzOIZVwlTaZQJUKoWhlx4JUWZj MpMHCKOjvVI="
        assertEquals(ReasoningClassifier.Kind.OPAQUE, ReasoningClassifier.classify(envelope).kind)
        // 13 конверт короче прежнего порога (86 символов) тоже отсекается по началу rt1.0
        assertEquals(ReasoningClassifier.Kind.OPAQUE, ReasoningClassifier.classify("rt1.0.+8Z3aj6VAyFjhjGKTcDj8ebA95dYohYmkt8wbz89Ih/BY6/AXdKtmHOCbqfkq5OxRzRnqwLL6r+yras=").kind)
        // 14 рассуждение не только на русском и английском: правило структурное, не языковое
        listOf(
            "我需要先检查构建日志，然后决定修复什么。",
            "أحتاج أولاً إلى فحص سجل البناء ثم أقرر ما سأصلحه.",
            "मुझे पहले बिल्ड लॉग देखना होगा, फिर तय करूंगा कि क्या ठीक करना है।",
            "まずビルドログを確認してから、何を直すか決めます。",
        ).forEach { sample ->
            assertEquals(sample, ReasoningClassifier.Kind.READABLE, ReasoningClassifier.classify(sample).kind)
        }
        // 15 английское рассуждение с длинным URL не отсекается
        val withUrl = "The apksigner jar is at /data/data/com.termux/files/usr/share/java/apksigner.jar. Let me use that."
        assertEquals(ReasoningClassifier.Kind.READABLE, ReasoningClassifier.classify(withUrl).kind)
        // 12 обычный текст-словник без знаков препинания не должен попасть под отсечение
        val prose = "Обычное рассуждение на русском языке несколько предложений подряд"
        assertEquals(ReasoningClassifier.Kind.READABLE, ReasoningClassifier.classify(prose).kind)
        // 10 кириллица и эмодзи
        val uni = ReasoningClassifier.classify("Привет 🚀 рассуждение")
        assertTrue(uni.text.contains("Привет"))
        assertTrue(uni.text.contains("🚀"))
    }
}
