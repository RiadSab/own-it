package dev.sabti.againandagain.core.wheel

import dev.sabti.againandagain.core.appearance.Appearance
import dev.sabti.againandagain.core.card.Card
import dev.sabti.againandagain.core.card.CardSource
import dev.sabti.againandagain.core.card.ChapterSuggestion
import dev.sabti.againandagain.core.card.MIN_CHAPTER_CARDS
import dev.sabti.againandagain.core.card.NewCard
import dev.sabti.againandagain.core.card.NewCardProblem
import dev.sabti.againandagain.core.card.Recall
import dev.sabti.againandagain.core.card.SAMPLE_CARDS
import dev.sabti.againandagain.core.card.chapterKey
import dev.sabti.againandagain.core.card.chapterProblem
import dev.sabti.againandagain.core.card.newChapter
import dev.sabti.againandagain.core.card.topicSuggestions
import dev.sabti.againandagain.core.card.wheelItems
import dev.sabti.againandagain.core.reminder.ReminderSettings
import dev.sabti.againandagain.core.storage.CardRepository
import dev.sabti.againandagain.core.storage.CardUpdate
import dev.sabti.againandagain.core.storage.SettingRepository
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant
import kotlin.uuid.Uuid

/**
 * The wheel as the apps and the MCP server use it: it applies the [scheduler]'s rules at the current time
 * and stores every change in the [repository], with the shared [settings].
 *
 * @param newId creates the id of a new card; random UUIDs keep ids unique across devices.
 */
class RevisionWheel(
    private val repository: CardRepository,
    private val settings: SettingRepository,
    private val clock: Clock,
    private val scheduler: Scheduler = Scheduler(),
    private val newId: () -> String = { Uuid.random().toString() },
) {
    /** Saves a new card, which joins the wheel after the join delay from the settings (D-038). */
    suspend fun add(newCard: NewCard): AddCardResult =
        when (val result = scheduler.create(newCard, id = newId(), now = now(), joinDelay = settings.joinDelay())) {
            is NewCardResult.Invalid -> AddCardResult.Invalid(result.problems)

            is NewCardResult.Created -> {
                repository.save(result.card)
                AddCardResult.Added(result.card)
            }
        }

    /**
     * Saves the [SAMPLE_CARDS] with their own join delays, whatever the settings say, and returns them in order (D-093).
     * The first one is due right away.
     */
    suspend fun addSampleCards(): List<Card> {
        val now = now()
        val cards = SAMPLE_CARDS.map { sample ->
            when (val result = scheduler.create(sample.card, id = newId(), now = now, joinDelay = sample.dueAfter)) {
                is NewCardResult.Created -> result.card
                is NewCardResult.Invalid -> error("Sample card is invalid: ${result.problems}")
            }
        }
        cards.forEach { repository.save(it) }
        return cards
    }

    /**
     * Saves a card from a chat only after checking existing content. A related card must be compared
     * and included in [distinctFrom] before a different concept under that topic can be added.
     * Repeating identical content returns the original card without changing its schedule or history.
     */
    suspend fun remember(newCard: NewCard, distinctFrom: Set<String> = emptySet()): RememberCardResult =
        when (val result = scheduler.create(newCard, id = newId(), now = now(), joinDelay = settings.joinDelay())) {
            is NewCardResult.Invalid -> RememberCardResult.Invalid(result.problems)
            is NewCardResult.Created -> repository.remember(result.card, distinctFrom)
        }

    /** Returns the item the wheel points at now, or `null` when nothing is due. */
    suspend fun next(): Card? = items().nextAt(now())

    /** Returns every item due now, in the order of the wheel. */
    suspend fun due(): List<Card> = items().dueAt(now())

    /** Returns every item due before the end of today, in the time zone [utcOffset] away from UTC (D-031). */
    suspend fun dueToday(utcOffset: Duration): List<Card> = items().dueBefore(endOfLocalDay(now(), utcOffset))

    /**
     * Returns up to [MAX_CANDIDATES] items that contain any of the [keywords] (D-028). A chapter matches through the
     * texts of its parts too.
     */
    suspend fun search(keywords: List<String>): List<Card> = items().matching(keywords)

    /** Returns the current time as the wheel sees it, in whole milliseconds. */
    fun currentTime(): Instant = now()

    /**
     * Returns every item of the wheel, learned ones included, oldest first: the cards on their own and the chapters
     * with their parts. Cards that a chapter holds are only in its parts (D-078).
     */
    suspend fun cards(): List<Card> = items()

    /** Returns the item with this [id] (a chapter with its parts), a card a chapter holds, or `null`. */
    suspend fun find(id: String): Card? = repository.find(id)?.let { card ->
        if (card.isChapter) items().find { it.id == id } ?: card else card
    }

    /**
     * Makes one chapter named [title] of the cards with [cardIds], in one transaction (D-078). The cards leave the
     * wheel, keep their texts and history, and the chapter starts from their progress.
     */
    suspend fun makeChapter(title: String, cardIds: List<String>): MakeChapterResult {
        val ids = cardIds.distinct()
        val chapterId = newId()
        val result = repository.transaction {
            val all = all()
            all.chapterProblem(title, ids)?.let { return@transaction MakeChapterResult.Invalid(it) }
            val cards = ids.map { id -> all.first { it.id == id } }
            val chapter = newChapter(chapterId, title, cards, now())
            save(chapter)
            val parts = cards.map {
                it.copy(chapterId = chapterId, scheduleChangedAt = nextChangeTime(it.scheduleChangedAt))
            }
            parts.forEach(::save)
            MakeChapterResult.Made(
                chapter.copy(
                    parts = parts.sortedWith(
                        compareBy<Card> {
                            it.createdAt
                        }.thenBy { it.id },
                    ),
                ),
            )
        }
        if (result is MakeChapterResult.Made) {
            val key = chapterKey(ids)
            repository.chapterSuggestions().filter { it.key == key }
                .forEach { repository.deleteChapterSuggestion(it.assistantSuggestionId ?: return@forEach) }
        }
        return result
    }

    /**
     * Splits a chapter back into its cards (D-078): they return to the wheel with the chapter's schedule, so the
     * progress made on the chapter carries over, and the chapter is deleted.
     */
    suspend fun splitChapter(id: String): SplitChapterResult = repository.transaction {
        val chapter = find(id) ?: return@transaction SplitChapterResult.CardNotFound
        if (!chapter.isChapter) return@transaction SplitChapterResult.NotAChapter
        val cards = all().filter { it.chapterId == id }.map { part ->
            part.copy(
                chapterId = null,
                schedule = chapter.schedule,
                scheduleChangedAt = nextChangeTime(maxOf(part.scheduleChangedAt, chapter.scheduleChangedAt)),
            )
        }
        cards.forEach(::save)
        delete(id, now())
        SplitChapterResult.Split(cards)
    }

    /** Renames a chapter. */
    suspend fun renameChapter(id: String, title: String): RenameChapterResult {
        if (title.isBlank()) return RenameChapterResult.Invalid
        return when (
            val update = repository.update(id) { card ->
                if (!card.isChapter) return@update null
                card.copy(topic = title.trim(), textsChangedAt = nextChangeTime(card.textsChangedAt))
            }
        ) {
            is CardUpdate.Saved -> RenameChapterResult.Renamed(update.card)
            is CardUpdate.Unchanged -> RenameChapterResult.Invalid
            CardUpdate.NotFound -> RenameChapterResult.CardNotFound
        }
    }

    /**
     * Returns the chapters to propose to the user: those suggested by an assistant first, then the cards that share a
     * topic. Suggestions whose cards changed are trimmed to the cards still on their own, or dropped (D-078).
     */
    suspend fun chapterSuggestions(): List<ChapterSuggestion> {
        val all = repository.all()
        val single = all.wheelItems().filterNot { it.isChapter }.map { it.id }.toSet()
        val dismissed = repository.dismissedChapters()
        val fromAssistant = repository.chapterSuggestions().mapNotNull { suggestion ->
            val ids = suggestion.cardIds.filter { it in single }
            if (ids.size < MIN_CHAPTER_CARDS) {
                suggestion.assistantSuggestionId?.let { repository.deleteChapterSuggestion(it) }
                null
            } else {
                suggestion.copy(cardIds = ids)
            }
        }.filterNot { it.key in dismissed }
        val keys = fromAssistant.map { it.key }.toSet()
        return fromAssistant + all.topicSuggestions(dismissed).filterNot { it.key in keys }
    }

    /** Stores a chapter suggested by an assistant; the user accepts or dismisses it in the app. */
    suspend fun suggestChapter(title: String, cardIds: List<String>): SuggestChapterResult {
        val ids = cardIds.distinct()
        repository.all().chapterProblem(title, ids)?.let { return SuggestChapterResult.Invalid(it) }
        val suggestion = ChapterSuggestion(title.trim(), ids)
        val id = newId()
        repository.saveChapterSuggestion(suggestion, id, now())
        return SuggestChapterResult.Suggested(suggestion.copy(assistantSuggestionId = id))
    }

    /** Stops proposing this group of cards as a chapter. */
    suspend fun dismissChapterSuggestion(suggestion: ChapterSuggestion) {
        suggestion.assistantSuggestionId?.let { repository.deleteChapterSuggestion(it) }
        repository.dismissChapter(suggestion.key, now())
    }

    /** Replaces the texts of a card, keeping its schedule and reviews (D-040). */
    suspend fun edit(id: String, texts: NewCard): EditCardResult {
        var problems = emptyList<NewCardProblem>()
        val update = repository.update(id) { card ->
            when (val result = scheduler.edit(card, texts)) {
                is EditResult.Edited -> result.card.copy(textsChangedAt = nextChangeTime(card.textsChangedAt))

                is EditResult.Invalid -> {
                    problems = result.problems
                    null
                }
            }
        }
        return when (update) {
            is CardUpdate.Saved -> EditCardResult.Edited(update.card)
            is CardUpdate.Unchanged -> EditCardResult.Invalid(problems)
            CardUpdate.NotFound -> EditCardResult.CardNotFound
        }
    }

    /** Deletes a card and its reviews (D-040). Deleting a chapter also deletes the cards it holds (D-078). */
    suspend fun delete(id: String): DeleteCardResult = repository.transaction {
        val card = find(id) ?: return@transaction DeleteCardResult.CardNotFound
        val now = now()
        if (card.isChapter) all().filter { it.chapterId == id }.forEach { delete(it.id, now) }
        delete(id, now)
        DeleteCardResult.Deleted
    }

    /** Returns the delay before a new card joins the wheel, shared by every process (D-038). */
    suspend fun joinDelay(): Duration = settings.joinDelay()

    /** Changes the join delay for cards created from now on. Cards already saved keep their join time. */
    suspend fun setJoinDelay(delay: Duration): JoinDelayResult {
        if (!scheduler.isValidJoinDelay(delay)) return JoinDelayResult.OutOfRange
        settings.saveJoinDelay(delay)
        return JoinDelayResult.Saved(delay)
    }

    /** Returns whether the app is light, dark or follows the system on this device (D-089). */
    suspend fun appearance(): Appearance = settings.appearance()

    /** Changes the appearance of this device. */
    suspend fun setAppearance(appearance: Appearance) = settings.saveAppearance(appearance)

    /** Returns the daily reminder (D-047). */
    suspend fun reminderSettings(): ReminderSettings = settings.reminderSettings()

    /** Changes the daily reminder, unless its time is not a time of day. */
    suspend fun setReminderSettings(reminder: ReminderSettings): ReminderSettingsResult {
        if (!reminder.isValid()) return ReminderSettingsResult.InvalidTime
        settings.saveReminderSettings(reminder)
        return ReminderSettingsResult.Saved(reminder)
    }

    /** Records the answer to a review made now and reschedules the card, or the chapter that holds it. */
    suspend fun review(id: String, recall: Recall): ReviewResult {
        val now = now()
        return when (
            val update = repository.update(itemId(id)) { card ->
                scheduler.review(card, recall, now).copy(scheduleChangedAt = nextChangeTime(card.scheduleChangedAt))
            }
        ) {
            is CardUpdate.Saved -> ReviewResult.Reviewed(update.card)
            is CardUpdate.Unchanged -> ReviewResult.Reviewed(update.card)
            CardUpdate.NotFound -> ReviewResult.CardNotFound
        }
    }

    /**
     * Records a due review and returns its Undo receipt. A reading review also checks that [openedUrl]
     * still matches the card's source inside the same write transaction.
     */
    suspend fun reviewDue(id: String, recall: Recall, openedUrl: String? = null): ReviewDueResult {
        var result: ReviewDueResult = ReviewDueResult.NotDue
        val update = repository.update(itemId(id)) { card ->
            val now = now()
            if (card.statusAt(now) != CardStatus.DUE) return@update null
            if (recall == Recall.REVISED && (openedUrl == null || card.source != CardSource.Link(openedUrl))) {
                result = ReviewDueResult.SourceChanged
                return@update null
            }
            val reviewed = scheduler.review(card, recall, now)
                .copy(scheduleChangedAt = nextChangeTime(card.scheduleChangedAt))
            result = ReviewDueResult.Reviewed(ReviewUndo(card, reviewed))
            reviewed
        }
        return when (update) {
            CardUpdate.NotFound -> ReviewDueResult.CardNotFound
            else -> result
        }
    }

    /** Restores a review's previous schedule only if no later schedule change has occurred. */
    suspend fun undoReview(receipt: ReviewUndo): UndoReviewResult {
        val reviewed = receipt.reviewed
        val update = repository.update(reviewed.id) { current ->
            if (current.scheduleChangedAt != reviewed.scheduleChangedAt || current.schedule != reviewed.schedule ||
                current.reviews != reviewed.reviews || current.joinsWheelAt != reviewed.joinsWheelAt
            ) {
                return@update null
            }
            current.copy(
                schedule = receipt.before.schedule,
                joinsWheelAt = receipt.before.joinsWheelAt,
                reviews = receipt.before.reviews,
                scheduleChangedAt = nextChangeTime(current.scheduleChangedAt),
            )
        }
        return when (update) {
            is CardUpdate.Saved -> UndoReviewResult.Undone(update.card)
            is CardUpdate.Unchanged -> UndoReviewResult.Changed
            CardUpdate.NotFound -> UndoReviewResult.CardNotFound
        }
    }

    /** Replaces the answer of the card's last review, for example after a wrong grade, and reschedules the card. */
    suspend fun correctLastReview(id: String, recall: Recall): CorrectReviewResult {
        val update = repository.update(itemId(id)) { card ->
            (scheduler.correctLastReview(card, recall) as? CorrectionResult.Corrected)?.card
                ?.copy(scheduleChangedAt = nextChangeTime(card.scheduleChangedAt))
        }
        return when (update) {
            is CardUpdate.Saved -> CorrectReviewResult.Corrected(update.card)
            is CardUpdate.Unchanged -> CorrectReviewResult.NoReview
            CardUpdate.NotFound -> CorrectReviewResult.CardNotFound
        }
    }

    /** Puts a learned card back on the wheel, due now. */
    suspend fun bringBack(id: String): BringBackCardResult {
        val now = now()
        val update = repository.update(itemId(id)) { card ->
            (scheduler.bringBack(card, now) as? BringBackResult.BroughtBack)?.card
                ?.copy(scheduleChangedAt = nextChangeTime(card.scheduleChangedAt))
        }
        return when (update) {
            is CardUpdate.Saved -> BringBackCardResult.BroughtBack(update.card)
            is CardUpdate.Unchanged -> BringBackCardResult.AlreadyOnWheel(update.card)
            CardUpdate.NotFound -> BringBackCardResult.CardNotFound
        }
    }

    private suspend fun items(): List<Card> = repository.all().wheelItems()

    // A card that a chapter holds is reviewed through its chapter (D-078).
    private suspend fun itemId(id: String): String {
        val chapterId = repository.find(id)?.chapterId ?: return id
        return if (repository.find(chapterId)?.isChapter == true) chapterId else id
    }

    // The database keeps milliseconds, so the wheel works in milliseconds too and a stored card equals the one returned.
    private fun now(): Instant = Instant.fromEpochMilliseconds(clock.now().toEpochMilliseconds())

    // Two taps in one millisecond, or a clock moved backwards, must still produce distinct local changes.
    private fun nextChangeTime(previous: Instant): Instant = maxOf(now(), previous + 1.milliseconds)
}
