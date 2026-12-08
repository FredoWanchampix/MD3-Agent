package dev.huecoder.md3agent.llm.xml

import dev.huecoder.md3agent.llm.ToolCall
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull

/**
 * What a tool schema knows about one argument.
 *
 * @param name argument name
 * @param type the JSON schema type: string, integer, boolean, array, object
 * @param required whether the tool needs it
 */
data class ArgumentSpec(val name: String, val type: String, val required: Boolean)

/** Result of turning a parsed XML block into executable calls. */
data class XmlResolution(
    val calls: List<ToolCall>,
    val errors: List<String>,
    val logs: List<String>,
)

/**
 * Turns [XmlToolCall]s into [ToolCall]s, applying the tool schemas of the session.
 *
 * Kept free of Android and of the registry itself: the caller passes a function that returns the
 * argument specs of a tool, or null when the tool does not exist. That keeps name matching,
 * required-argument checks and type coercion unit-testable on the JVM.
 */
object XmlToolResolver {
    private val json = Json { ignoreUnknownKeys = true }

    /**
     * @param available every tool name that may be called in this session
     * @param specsOf returns the declared arguments of a tool
     * @param rawParameters the parameter list exactly as written
     * @param idPrefix prefix for generated call ids, so they never collide with JSON ones
     */
    fun resolve(
        name: String,
        rawParameters: List<Pair<String, String>>,
        available: List<String>,
        specsOf: (String) -> List<ArgumentSpec>?,
        idPrefix: String = "xml_",
        index: Int = 0,
    ): XmlResolution {
        val errors = ArrayList<String>()
        val logs = ArrayList<String>()
        var tool = name
        var specs = specsOf(tool)
        if (specs == null) {
            val insensitive = available.firstOrNull { it.equals(name, ignoreCase = true) }
            if (insensitive != null) {
                logs += "xml tool name '$name' matched '$insensitive' ignoring case"
                tool = insensitive
                specs = specsOf(tool)
            }
        }
        if (specs == null) {
            val close = available.filter { similar(it, name) }.take(5)
            errors += "${XmlErrors.UNKNOWN_TOOL} '$name'. Available tools: ${available.joinToString(", ")}" +
                if (close.isNotEmpty()) ". Did you mean: ${close.joinToString(", ")}?" else ""
            return XmlResolution(emptyList(), errors, logs)
        }

        val byName = specs.associateBy { it.name.lowercase() }
        val arguments = LinkedHashMap<String, JsonElement>()
        rawParameters.forEach { (paramName, value) ->
            val spec = byName[paramName.lowercase()]
            val key = spec?.name ?: paramName
            if (spec == null) logs += "xml tool '$tool': unexpected parameter '$paramName' kept as string"
            // Duplicate names: the last occurrence wins, the same as a JSON object literal.
            arguments[key] = coerced(key, value, spec?.type)
        }
        val missing = specs.filter { it.required && it.name !in arguments }.map { it.name }
        if (missing.isNotEmpty()) {
            errors += "${XmlErrors.MISSING_ARGUMENT} for tool '$tool': ${missing.joinToString(", ")}"
            return XmlResolution(emptyList(), errors, logs)
        }
        val call = ToolCall(
            id = idPrefix + index,
            name = tool,
            arguments = JsonObject(arguments).toString(),
        )
        logs += "xml tool call: name=$tool params=${rawParameters.size} valueChars=${rawParameters.sumOf { it.second.length }}"
        return XmlResolution(listOf(call), errors, logs)
    }

    /**
     * Applies the schema type. A JSON value is parsed first for structured types, so a nested
     * object or a list inside a parameter survives untouched.
     */
    fun coerced(name: String, raw: String, type: String?): JsonElement {
        val text = raw.trim()
        val parsed = runCatching { json.parseToJsonElement(text) }.getOrNull()
        return when (type?.lowercase()) {
            "integer" -> {
                val n = when (parsed) {
                    is JsonPrimitive -> parsed.intOrNull
                    else -> null
                } ?: text.toIntOrNull()
                if (n != null) JsonPrimitive(n) else JsonPrimitive(text)
            }
            "boolean" -> {
                val b = when (parsed) {
                    is JsonPrimitive -> parsed.booleanOrNull
                    else -> null
                } ?: when (text.lowercase()) {
                    "true", "yes", "1" -> true
                    "false", "no", "0" -> false
                    else -> null
                }
                if (b != null) JsonPrimitive(b) else JsonPrimitive(text)
            }
            "array", "object" -> parsed ?: JsonPrimitive(text)
            else -> parsed ?: JsonPrimitive(text)
        }
    }

    /**
     * Merges JSON calls with XML calls from one response.
     *
     * A call that arrived in both forms is executed once: the JSON version wins and the XML copy
     * is only logged. Key is tool name plus the argument names, which is what a duplicated call
     * shares even when ids differ.
     */
    fun merge(jsonCalls: List<ToolCall>, xmlCalls: List<ToolCall>): Pair<List<ToolCall>, List<String>> {
        val logs = ArrayList<String>()
        val seen = jsonCalls.map { keyOf(it) }.toMutableSet()
        val kept = ArrayList<ToolCall>()
        xmlCalls.forEach { call ->
            val key = keyOf(call)
            if (seen.add(key)) {
                kept += call
            } else {
                logs += "xml tool call '${call.name}' ignored: the same call already arrived as JSON"
            }
        }
        return jsonCalls + kept to logs
    }

    private fun keyOf(call: ToolCall): String {
        val names = runCatching {
            (json.parseToJsonElement(call.arguments) as? JsonObject)?.keys?.sorted()?.joinToString(",")
        }.getOrNull()
        return call.name.lowercase() + "|" + (names ?: call.arguments.take(64))
    }

    /** Cheap similarity for the did-you-mean hint: shared prefix or one contains the other. */
    private fun similar(candidate: String, wanted: String): Boolean {
        val a = candidate.lowercase()
        val b = wanted.lowercase()
        if (a == b) return true
        if (a.contains(b) || b.contains(a)) return true
        var shared = 0
        while (shared < minOf(a.length, b.length) && a[shared] == b[shared]) shared++
        return shared >= 3
    }
}
