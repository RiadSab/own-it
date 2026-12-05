package dev.sabti.againandagain.core.card

import kotlin.time.Instant

// Chapters (D-078): related cards revised as one wheel item. A chapter is a card of kind CHAPTER; the cards it holds
// point at it through chapterId and leave the wheel until the chapter is split.

/** The fewest cards that make a chapter. */
const val MIN_CHAPTER_CARDS = 2

/**
 * A proposal to make one chapter of several cards.
 *
 * @property title the proposed name of the chapter, such as "Systole architecture".
 * @property cardIds the cards to hold, oldest first.
 * @property assistantSuggestionId the stored suggestion when an assistant made it, `null` when the app found it.
 */
data class ChapterSuggestion(val title: String, val cardIds: List<String>, val assistantSuggestionId: String? = null) {
    /** Identifies the group of cards, whatever its title, so that a dismissed group is not suggested again. */
    val key: String get() = chapterKey(cardIds)
}

/** Why cards cannot become a chapter. */
enum class ChapterProblem {
    /** The chapter needs a name. */
    BLANK_TITLE,

    /** A chapter holds at least [MIN_CHAPTER_CARDS] cards. */
    TOO_FEW_CARDS,

    /** One of the cards does not exist. */
    UNKNOWN_CARD,

    /** One of the cards is a chapter or already belongs to one. */
    NOT_A_SINGLE_CARD,
}

/** Returns the key of a group of cards: its sorted ids. */
fun chapterKey(cardIds: Collection<String>): String = cardIds.sorted().joinToString(",")

/**
 * Returns the items of the wheel: every card on its own and every chapter, with the cards each chapter holds as its
 * parts. A card whose chapter no longer exists is on its own again, so a split received before its cards still works.
 */
fun List<Card>.wheelItems(): List<Card> {
    val chapterIds = filter { it.isChapter }.map { it.id }.toSet()
    val partsByChapter = filter { it.chapterId in chapterIds }.groupBy { it.chapterId }
    return filterNot { it.chapterId in chapterIds }.map { card ->
        if (card.isChapter) card.copy(parts = partsByChapter[card.id].orEmpty().sortedWith(oldestFirst)) else card
    }
}

/** Returns why the cards with [cardIds] cannot become a chapter named [title], or `null` when they can. */
fun List<Card>.chapterProblem(title: String, cardIds: List<String>): ChapterProblem? {
    if (title.isBlank()) return ChapterProblem.BLANK_TITLE
    if (cardIds.distinct().size < MIN_CHAPTER_CARDS) return ChapterProblem.TOO_FEW_CARDS
    val items = wheelItems().associateBy { it.id }
    val all = associateBy { it.id }
    cardIds.forEach { id ->
        if (id !in all) return ChapterProblem.UNKNOWN_CARD
        if (items[id]?.isChapter != false) return ChapterProblem.NOT_A_SINGLE_CARD
    }
    return null
}

/**
 * Creates the chapter named [title] that holds [cards]. It keeps their progress: it is due when the earliest of them
 * is due, at the lowest ladder step among them, and learned only when all of them are learned.
 */
fun newChapter(id: String, title: String, cards: List<Card>, now: Instant): Card {
    val active = cards.mapNotNull { it.schedule as? CardSchedule.Active }
    val schedule = if (active.isEmpty()) {
        CardSchedule.Learned(cards.maxOf { (it.schedule as CardSchedule.Learned).learnedAt })
    } else {
        CardSchedule.Active(active.minOf { it.nextReviewAt }, active.minOf { it.ladderStep })
    }
    return Card(
        id = id,
        topic = title.trim(),
        question = "",
        answer = "",
        source = CardSource.Chat,
        createdAt = now,
        joinsWheelAt = cards.minOf { it.joinsWheelAt },
        schedule = schedule,
        kind = CardKind.CHAPTER,
    )
}

/**
 * Returns the cards on their own that share a topic, ignoring case and spacing, as suggested chapters: the largest
 * groups first. Groups whose [chapterKey] is in [dismissed] are left out.
 */
fun List<Card>.topicSuggestions(dismissed: Set<String> = emptySet()): List<ChapterSuggestion> = wheelItems()
    .filterNot { it.isChapter }
    .groupBy { it.topic.trim().lowercase().split(WHITESPACE).joinToString(" ") }
    .values
    .filter { it.size >= MIN_CHAPTER_CARDS }
    .map { group ->
        val sorted = group.sortedWith(oldestFirst)
        ChapterSuggestion(title = sorted.first().topic, cardIds = sorted.map { it.id })
    }
    .filterNot { it.key in dismissed }
    .sortedWith(compareByDescending<ChapterSuggestion> { it.cardIds.size }.thenBy { it.title.lowercase() })

private val oldestFirst: Comparator<Card> = compareBy<Card> { it.createdAt }.thenBy { it.id }

private val WHITESPACE = Regex("\\s+")
