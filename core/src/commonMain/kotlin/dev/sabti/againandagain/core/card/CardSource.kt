package dev.sabti.againandagain.core.card

import io.ktor.http.parseUrl

/** Where the knowledge on a card came from. */
sealed interface CardSource {
    /** Saved from a conversation with an assistant, or typed by hand. */
    data object Chat : CardSource

    /** Taken from a page, such as documentation the user was reading. */
    data class Link(val url: String) : CardSource
}

/** Returns the host a user will open in a browser, or null for an unsupported or incomplete address. */
fun CardSource.Link.webHost(): String? {
    if (!url.startsWith("https://", ignoreCase = true) && !url.startsWith("http://", ignoreCase = true)) return null
    if (url.any { it.isWhitespace() || it.isISOControl() || it == '\\' }) return null
    if (url.substringAfter("://").firstOrNull() in listOf(null, '/', '?', '#')) return null
    val parsed = parseUrl(url) ?: return null
    return parsed.host.takeIf { it.isNotBlank() && parsed.user == null && parsed.password == null }
}
