package dev.sabti.againandagain.core.assistant

/** What a tool sends back to the assistant: text for the model to read, and whether the call failed. */
data class ToolReply(val text: String, val isError: Boolean = false)
