package dev.sabti.againandagain.core.assistant.connect

import dev.sabti.againandagain.core.AppInfo
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

// The `mcpServers` JSON format that Claude Desktop's configuration file and Claude Code's `~/.claude.json` share.

/** The result of editing a configuration file's text. */
sealed interface ConfigEdit {
    /** The new text of the file. */
    data class Changed(val text: String) : ConfigEdit

    /** The file is not in a format that can be edited without risk of losing the user's settings. */
    data object Unreadable : ConfigEdit
}

private val prettyJson = Json { prettyPrint = true }

/**
 * Returns how the `mcpServers` JSON [text] starts the wheel, or `null` when it has no readable entry for it.
 * A missing or blank file has no entry.
 */
fun jsonServerLaunch(text: String?, name: String = AppInfo.TECHNICAL_NAME): ServerLaunch? {
    val entry = parseRoot(text)?.servers()?.get(name) as? JsonObject ?: return null
    val command = (entry["command"] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: return null
    val args = when (val value = entry["args"]) {
        null -> emptyList()
        is JsonArray -> value.map { (it as? JsonPrimitive)?.contentOrNull ?: return null }
        else -> return null
    }
    val env = when (val value = entry["env"]) {
        null -> emptyMap()
        is JsonObject -> value.mapValues { (_, it) -> (it as? JsonPrimitive)?.contentOrNull ?: return null }
        else -> return null
    }
    return ServerLaunch(command, args, env)
}

/**
 * Adds or replaces the wheel's entry in the `mcpServers` JSON [text], keeping every other setting and server.
 *
 * @param extra fields added to the entry, such as Claude Code's `alwaysLoad` (D-083).
 */
fun jsonWithServer(
    text: String?,
    launch: ServerLaunch,
    extra: Map<String, JsonElement> = emptyMap(),
    name: String = AppInfo.TECHNICAL_NAME,
): ConfigEdit {
    val root = parseRoot(text) ?: return ConfigEdit.Unreadable
    val servers = root.servers() ?: return ConfigEdit.Unreadable
    val updated = JsonObject(servers + (name to jsonServerEntry(launch, extra)))
    return ConfigEdit.Changed(prettyJson.encodeToString(JsonObject(root + ("mcpServers" to updated))) + "\n")
}

/** Removes the wheel's entry from the `mcpServers` JSON [text], keeping every other setting and server. */
fun jsonWithoutServer(text: String?, name: String = AppInfo.TECHNICAL_NAME): ConfigEdit {
    val root = parseRoot(text) ?: return ConfigEdit.Unreadable
    val servers = root.servers() ?: return ConfigEdit.Unreadable
    if (name !in servers) return ConfigEdit.Changed(text.orEmpty())
    val updated = JsonObject(servers - name)
    return ConfigEdit.Changed(prettyJson.encodeToString(JsonObject(root + ("mcpServers" to updated))) + "\n")
}

/** The JSON object that starts the wheel, as an `mcpServers` entry: `command`, `args`, `env` and any [extra] fields. */
fun jsonServerEntry(launch: ServerLaunch, extra: Map<String, JsonElement> = emptyMap()): JsonObject = buildJsonObject {
    extra.forEach { (key, value) -> put(key, value) }
    put("command", launch.command)
    put("args", JsonArray(launch.args.map(::JsonPrimitive)))
    if (launch.env.isNotEmpty()) put("env", JsonObject(launch.env.mapValues { JsonPrimitive(it.value) }))
}

/** A complete `mcpServers` block for MCP clients that the app does not configure itself. */
fun manualSetupJson(launch: ServerLaunch, name: String = AppInfo.TECHNICAL_NAME): String = prettyJson.encodeToString(
    buildJsonObject {
        put("mcpServers", buildJsonObject { put(name, jsonServerEntry(launch)) })
    },
)

private fun parseRoot(text: String?): JsonObject? {
    if (text.isNullOrBlank()) return JsonObject(emptyMap())
    return try {
        Json.parseToJsonElement(text) as? JsonObject
    } catch (_: SerializationException) {
        null
    }
}

// A missing `mcpServers` is an empty one; anything other than an object cannot be edited safely.
private fun JsonObject.servers(): JsonObject? = when (val servers = this["mcpServers"]) {
    null -> JsonObject(emptyMap())
    is JsonObject -> servers
    else -> null
}
