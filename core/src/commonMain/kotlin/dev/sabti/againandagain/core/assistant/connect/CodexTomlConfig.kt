package dev.sabti.againandagain.core.assistant.connect

import dev.sabti.againandagain.core.AppInfo

// Codex's `config.toml`, shared by the Codex CLI, its IDE extension and the ChatGPT desktop app. The wheel owns two
// tables, `[mcp_servers.again-and-again]` and its `.env` table, and edits only those lines (D-084).

/** Returns how Codex's `config.toml` [text] starts the wheel, or `null` when it has no readable entry for it. */
fun tomlServerLaunch(text: String?, name: String = AppInfo.TECHNICAL_NAME): ServerLaunch? {
    val lines = text.orEmpty().lines()
    val main = tableBody(lines, name, isEnv = false) ?: return null
    val values = main.mapNotNull(::keyValue).toMap()
    val command = values["command"]?.let(::parseTomlString) ?: return null
    val args = values["args"]?.let { parseTomlStringArray(it) ?: return null }.orEmpty()
    val env = tableBody(lines, name, isEnv = true).orEmpty().mapNotNull(::keyValue).associate { (key, value) ->
        key to (parseTomlString(value) ?: return null)
    }
    return ServerLaunch(command, args, env)
}

/** Adds or replaces the wheel's tables in Codex's `config.toml` [text], keeping every other line as it was. */
fun tomlWithServer(text: String?, launch: ServerLaunch, name: String = AppInfo.TECHNICAL_NAME): ConfigEdit {
    val kept = linesWithoutServer(text, name) ?: return ConfigEdit.Unreadable
    val table = buildList {
        add("[mcp_servers.$name]")
        add("command = ${tomlString(launch.command)}")
        add("args = [${launch.args.joinToString(", ", transform = ::tomlString)}]")
        if (launch.env.isNotEmpty()) {
            add("")
            add("[mcp_servers.$name.env]")
            launch.env.forEach { (key, value) -> add("${tomlKey(key)} = ${tomlString(value)}") }
        }
    }
    val before = kept.dropLastWhile { it.isBlank() }
    val separator = if (before.isEmpty()) emptyList() else listOf("")
    return ConfigEdit.Changed((before + separator + table).joinToString("\n") + "\n")
}

/** Removes the wheel's tables from Codex's `config.toml` [text], keeping every other line as it was. */
fun tomlWithoutServer(text: String?, name: String = AppInfo.TECHNICAL_NAME): ConfigEdit {
    val kept = linesWithoutServer(text, name) ?: return ConfigEdit.Unreadable
    if (kept.size == text.orEmpty().lines().size) return ConfigEdit.Changed(text.orEmpty())
    val trimmed = kept.dropLastWhile { it.isBlank() }
    return ConfigEdit.Changed(if (trimmed.isEmpty()) "" else trimmed.joinToString("\n") + "\n")
}

/** Writes [value] as a TOML basic string, escaping quotes, backslashes and control characters. */
fun tomlString(value: String): String = buildString {
    append('"')
    value.forEach { char ->
        when {
            char == '"' -> append("\\\"")
            char == '\\' -> append("\\\\")
            char == '\n' -> append("\\n")
            char == '\t' -> append("\\t")
            char == '\r' -> append("\\r")
            char < ' ' || char == '\u007F' -> append("\\u").append(char.code.toString(16).padStart(4, '0'))
            else -> append(char)
        }
    }
    append('"')
}

/**
 * Returns [text]'s lines without the wheel's tables, or `null` when the wheel is also configured in a form this
 * app does not edit, such as an inline table or dotted keys, so that a second entry is never added.
 */
private fun linesWithoutServer(text: String?, name: String): List<String>? {
    val kept = mutableListOf<String>()
    var skipping = false
    text.orEmpty().lines().forEach { line ->
        if (isTableHeader(line)) skipping = headerName(line)?.let { isServerTable(it, name) } == true
        if (!skipping) kept += line
    }
    val elsewhere = kept.any { line -> "mcp_servers" in line && name in line && !line.trimStart().startsWith("#") }
    return if (elsewhere) null else kept.let { if (text.isNullOrEmpty()) emptyList() else it }
}

// The lines of the wheel's main table, or of its `.env` table, without the header.
private fun tableBody(lines: List<String>, name: String, isEnv: Boolean): List<String>? {
    val wanted = if (isEnv) listOf("mcp_servers", name, "env") else listOf("mcp_servers", name)
    val start = lines.indexOfFirst { isTableHeader(it) && headerName(it) == wanted }
    if (start < 0) return null
    return lines.drop(start + 1).takeWhile { !isTableHeader(it) }
}

private fun isTableHeader(line: String): Boolean = line.trimStart().let { it.startsWith("[") && !it.startsWith("[[") }

private fun isServerTable(keys: List<String>, name: String): Boolean =
    keys.size >= 2 && keys[0] == "mcp_servers" && keys[1] == name

// The dotted key of a table header such as `[mcp_servers."again-and-again".env]`, with quotes removed.
private fun headerName(line: String): List<String>? {
    val inside = line.trim().substringBefore('#').trim()
    if (!inside.startsWith("[") || !inside.endsWith("]")) return null
    return inside.removePrefix("[").removeSuffix("]").split('.').map { key ->
        key.trim().let {
            when {
                it.length >= 2 && it.startsWith('"') && it.endsWith('"') -> it.substring(1, it.length - 1)
                it.length >= 2 && it.startsWith('\'') && it.endsWith('\'') -> it.substring(1, it.length - 1)
                else -> it
            }
        }
    }
}

private fun keyValue(line: String): Pair<String, String>? {
    val trimmed = line.trim()
    if (trimmed.isEmpty() || trimmed.startsWith("#")) return null
    val equals = trimmed.indexOf('=')
    if (equals <= 0) return null
    val key = trimmed.substring(0, equals).trim().removeSurrounding("\"")
    return key to trimmed.substring(equals + 1).trim()
}

private fun tomlKey(key: String): String = if (key.all { it.isLetterOrDigit() || it == '_' || it == '-' }) {
    key
} else {
    tomlString(key)
}

// Reads one TOML string at the start of [value]: a basic string with escapes, or a literal string.
private fun parseTomlString(value: String): String? = readTomlString(value, 0)?.takeIf { (_, end) ->
    value.substring(end).trim().let { it.isEmpty() || it.startsWith("#") }
}?.first

private fun parseTomlStringArray(value: String): List<String>? {
    val text = value.trim()
    if (!text.startsWith("[")) return null
    val items = mutableListOf<String>()
    var index = 1
    while (true) {
        while (index < text.length && (text[index].isWhitespace() || text[index] == ',')) index++
        if (index >= text.length) return null
        if (text[index] == ']') return items
        val (item, end) = readTomlString(text, index) ?: return null
        items += item
        index = end
    }
}

// Returns the string that starts at [start] and the index just after its closing quote.
private fun readTomlString(text: String, start: Int): Pair<String, Int>? {
    val quote = text.getOrNull(start)?.takeIf { it == '"' || it == '\'' } ?: return null
    val result = StringBuilder()
    var index = start + 1
    while (index < text.length) {
        val char = text[index]
        when {
            char == quote -> return result.toString() to index + 1

            char == '\\' && quote == '"' -> {
                val escaped = text.getOrNull(index + 1) ?: return null
                when (escaped) {
                    '"', '\\' -> result.append(escaped)

                    'n' -> result.append('\n')

                    't' -> result.append('\t')

                    'r' -> result.append('\r')

                    'b' -> result.append('\b')

                    'f' -> result.append('\u000C')

                    'u' -> {
                        val code =
                            text.substring(index + 2, minOf(index + 6, text.length)).toIntOrNull(16) ?: return null
                        result.append(code.toChar())
                        index += 4
                    }

                    else -> return null
                }
                index += 2
            }

            else -> {
                result.append(char)
                index++
            }
        }
    }
    return null
}
