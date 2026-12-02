package dev.sabti.againandagain.core.assistant

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull

// Reading the arguments of a tool call. Each function returns null when the argument is missing or has the wrong type.

internal fun JsonObject?.string(name: String): String? = (this?.get(name) as? JsonPrimitive)
    ?.takeIf { it.isString }
    ?.contentOrNull

internal fun JsonObject?.boolean(name: String): Boolean? = (this?.get(name) as? JsonPrimitive)
    ?.let { it.booleanOrNull ?: it.contentOrNull?.toBooleanStrictOrNull() }

/** Reads a list of strings. A single string is accepted too and split at commas, as some assistants send it. */
internal fun JsonObject?.stringList(name: String): List<String>? = when (val value = this?.get(name)) {
    is JsonArray -> value.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
    is JsonPrimitive -> value.contentOrNull?.split(',')
    else -> null
}

/** Reads an optional comparison list strictly: missing means empty; malformed values are rejected. */
internal fun JsonObject?.optionalStringArray(name: String): List<String>? {
    val value = this?.get(name) ?: return emptyList()
    if (value !is JsonArray) return null
    return value.map {
        val text = (it as? JsonPrimitive)?.takeIf { primitive -> primitive.isString }?.contentOrNull
        if (text.isNullOrBlank()) return null
        text
    }
}
