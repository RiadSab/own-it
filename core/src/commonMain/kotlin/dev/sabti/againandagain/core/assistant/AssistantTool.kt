package dev.sabti.againandagain.core.assistant

import kotlinx.serialization.json.JsonObject

/**
 * A tool that an assistant app can call, described the way MCP lists it.
 *
 * @property properties the JSON Schema of each argument, keyed by argument name.
 * @property required the names of the arguments the assistant must always send.
 * @property readOnly whether the tool only reads the wheel.
 */
data class AssistantTool(
    val name: String,
    val description: String,
    val properties: JsonObject,
    val required: List<String> = emptyList(),
    val readOnly: Boolean = false,
)

/** What a tool sends back to the assistant: text for the model to read, and whether the call failed. */
data class ToolReply(val text: String, val isError: Boolean = false)
