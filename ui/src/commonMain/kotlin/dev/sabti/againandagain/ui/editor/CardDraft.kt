package dev.sabti.againandagain.ui.editor

/**
 * Texts that fill in the card editor before the user writes the rest, for example from a share (D-046).
 *
 * @property sourceUrl a link; empty when there is none.
 */
data class CardDraft(
    val topic: String = "",
    val question: String = "",
    val answer: String = "",
    val sourceUrl: String = "",
)

/**
 * Turns what another app shared into a draft (D-046): a link goes to the link and its [subject] (such as a page
 * title) to the topic; other text goes to the answer. Returns `null` when nothing useful was shared.
 *
 * Some apps share "Page title https://…" without a subject; then the title becomes the topic.
 */
fun cardDraftFromShare(text: String?, subject: String?): CardDraft? {
    val shared = text?.trim().orEmpty()
    val title = subject?.trim().orEmpty().take(MAX_TOPIC_LENGTH)
    if (shared.isEmpty()) return if (title.isEmpty()) null else CardDraft(topic = title)

    val lastWord = shared.split(WHITESPACE).last()
    if (!lastWord.isWebLink()) return CardDraft(topic = title, answer = shared)

    val rest = shared.removeSuffix(lastWord).trim()
    return when {
        rest.isEmpty() -> CardDraft(topic = title, sourceUrl = lastWord)

        title.isEmpty() && rest.length <= MAX_TOPIC_LENGTH && '\n' !in rest -> CardDraft(
            topic = rest,
            sourceUrl = lastWord,
        )

        else -> CardDraft(topic = title, answer = rest, sourceUrl = lastWord)
    }
}

private fun String.isWebLink(): Boolean = (startsWith("https://") || startsWith("http://")) && length > 8

private val WHITESPACE = Regex("\\s+")

/** Topics are short labels; a longer shared title is cut. */
private const val MAX_TOPIC_LENGTH = 80
