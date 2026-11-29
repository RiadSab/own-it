package dev.sabti.againandagain.core.assistant

/**
 * What a tool sends back to the assistant.
 *
 * @property text the reply for the model to read.
 * @property isError whether the call failed, for example because of a missing argument or an unknown card.
 */
data class ToolReply(val text: String, val isError: Boolean = false)
