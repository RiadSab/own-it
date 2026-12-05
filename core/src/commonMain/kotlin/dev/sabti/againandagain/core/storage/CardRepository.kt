package dev.sabti.againandagain.core.storage

import dev.sabti.againandagain.core.card.Card
import dev.sabti.againandagain.core.card.CardDeletion
import dev.sabti.againandagain.core.card.ChapterSuggestion
import dev.sabti.againandagain.core.card.duplicateOf
import dev.sabti.againandagain.core.card.relatedTo
import dev.sabti.againandagain.core.storage.db.WheelDatabase
import dev.sabti.againandagain.core.sync.CardChanges
import dev.sabti.againandagain.core.sync.ChangeBatch
import dev.sabti.againandagain.core.sync.mergeCardChanges
import dev.sabti.againandagain.core.wheel.RememberCardResult
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlin.time.Instant

/**
 * Stores cards and their review history in the SQLite database.
 *
 * @param dispatcher where the blocking database calls run, usually `Dispatchers.IO`.
 */
class CardRepository(database: WheelDatabase, private val dispatcher: CoroutineDispatcher) {
    private val queries = database.cardQueries
    private val syncQueries = database.syncQueries
    private val chapterQueries = database.chapterQueries
    private val _changes = MutableStateFlow(0L)

    /** Emits a new value after a change made through this repository, including a received sync change. */
    val changes: StateFlow<Long> = _changes.asStateFlow()

    /** Inserts [card], or replaces the stored card with the same id, together with its whole review history. */
    suspend fun save(card: Card) {
        withContext(dispatcher) {
            queries.transaction {
                queries.takeWriteLock()
                if (syncQueries.selectDeletion(card.id).executeAsOneOrNull() == null) write(card)
            }
            signalChanges()
        }
    }

    /**
     * Checks duplicates and inserts a new card under one write lock. [distinctFrom] lists the related
     * cards whose concepts the caller has compared; identical content is never inserted twice.
     */
    suspend fun remember(card: Card, distinctFrom: Set<String>): RememberCardResult = withContext(dispatcher) {
        queries.transactionWithResult {
            queries.takeWriteLock()
            val cards = readAll()
            cards.duplicateOf(card)?.let { return@transactionWithResult RememberCardResult.AlreadySaved(it) }
            val unchecked = cards.relatedTo(card).filterNot { it.id in distinctFrom }
            if (unchecked.isNotEmpty()) return@transactionWithResult RememberCardResult.NeedsComparison(unchecked)
            if (cards.any { it.id == card.id } || readDeletion(card.id) != null) {
                return@transactionWithResult RememberCardResult.IdConflict
            }
            write(card)
            RememberCardResult.Added(card)
        }.also { if (it is RememberCardResult.Added) signalChanges() }
    }

    /**
     * Reads the card with this [id], applies [change] and saves the card it returns, all in one transaction,
     * so that another process cannot change the card in between (D-030). [change] returns `null` to keep the card.
     */
    suspend fun update(id: String, change: (Card) -> Card?): CardUpdate = withContext(dispatcher) {
        queries.transactionWithResult {
            queries.takeWriteLock()
            val card = read(id) ?: return@transactionWithResult CardUpdate.NotFound
            val changed = change(card) ?: return@transactionWithResult CardUpdate.Unchanged(card)
            write(changed)
            CardUpdate.Saved(changed)
        }.also { signalChanges() }
    }

    /** Deletes the card and its reviews, leaving a permanent mark at [deletedAt] for sync (D-049). */
    suspend fun delete(id: String, deletedAt: Instant): Boolean = withContext(dispatcher) {
        queries.transactionWithResult {
            queries.takeWriteLock()
            val exists = queries.selectCard(id).executeAsOneOrNull() != null
            if (exists) {
                queries.deleteReviewsOfCard(id)
                queries.deleteCard(id)
                syncQueries.saveDeletion(id, deletedAt.toEpochMilliseconds())
                syncQueries.recordChange(id)
            }
            exists
        }.also { signalChanges() }
    }

    /**
     * Runs [block] in one write transaction, for a change that spans several cards, such as making or splitting a
     * chapter (D-078). Nothing is stored when [block] throws.
     */
    suspend fun <T> transaction(block: CardTransaction.() -> T): T = withContext(dispatcher) {
        queries.transactionWithResult {
            queries.takeWriteLock()
            CardTransaction().block()
        }.also { signalChanges() }
    }

    /** Stores a chapter suggested by an assistant, until the user accepts or dismisses it in the app. */
    suspend fun saveChapterSuggestion(suggestion: ChapterSuggestion, id: String, suggestedAt: Instant) {
        withContext(dispatcher) {
            chapterQueries.saveSuggestion(
                id,
                suggestion.title,
                suggestion.cardIds.joinToString(","),
                suggestedAt.toEpochMilliseconds(),
            )
        }
    }

    /** Returns the stored assistant suggestions, oldest first, as they were made. */
    suspend fun chapterSuggestions(): List<ChapterSuggestion> = withContext(dispatcher) {
        chapterQueries.selectSuggestions().executeAsList().map { row ->
            ChapterSuggestion(row.title, row.card_ids.split(",").filter { it.isNotBlank() }, row.id)
        }
    }

    /** Forgets an assistant suggestion. */
    suspend fun deleteChapterSuggestion(id: String) {
        withContext(dispatcher) { chapterQueries.deleteSuggestion(id) }
    }

    /** Remembers that the user does not want the group with this [key] as a chapter. */
    suspend fun dismissChapter(key: String, dismissedAt: Instant) {
        withContext(dispatcher) { chapterQueries.saveDismissal(key, dismissedAt.toEpochMilliseconds()) }
    }

    /** Returns the keys of the groups the user dismissed. */
    suspend fun dismissedChapters(): Set<String> = withContext(dispatcher) {
        chapterQueries.selectDismissals().executeAsList().toSet()
    }

    /** Returns the card with this [id], or `null` when there is none. */
    suspend fun find(id: String): Card? = withContext(dispatcher) {
        queries.transactionWithResult { read(id) }
    }

    /** Returns every card, learned ones included, oldest first. */
    suspend fun all(): List<Card> = withContext(dispatcher) {
        queries.transactionWithResult { readAll() }
    }

    /** Reads all changes after [sequence], with a cursor captured in the same transaction (D-054). */
    suspend fun changesSince(sequence: Long = 0): ChangeBatch = withContext(dispatcher) {
        queries.transactionWithResult { readBatch(sequence) }
    }

    /** Merges and stores a whole batch under the write lock, then reads the reply without an intervening writer. */
    suspend fun exchange(incoming: CardChanges, since: Long = 0): ChangeBatch = withContext(dispatcher) {
        queries.transactionWithResult {
            queries.takeWriteLock()
            val ids = (incoming.cards.map { it.id } + incoming.deletions.map { it.id }).toSet()
            val existing = CardChanges(ids.mapNotNull(::read), ids.mapNotNull(::readDeletion))
            val merged = mergeCardChanges(existing, incoming)
            merged.cards.filter { it != existing.cards.find { old -> old.id == it.id } }.forEach(::write)
            merged.deletions.filter { it != existing.deletions.find { old -> old.id == it.id } }.forEach { mark ->
                queries.deleteReviewsOfCard(mark.id)
                queries.deleteCard(mark.id)
                syncQueries.saveDeletion(mark.id, mark.deletedAt.toEpochMilliseconds())
                syncQueries.recordChange(mark.id)
            }
            readBatch(since)
        }.also { signalChanges() }
    }

    /** The cards as one write transaction sees them. */
    inner class CardTransaction internal constructor() {
        /** Returns every card, as stored. */
        fun all(): List<Card> = readAll()

        /** Returns the card with this [id], or `null`. */
        fun find(id: String): Card? = read(id)

        /** Inserts or replaces [card], unless it was deleted. */
        fun save(card: Card) {
            if (readDeletion(card.id) == null) write(card)
        }

        /** Deletes the card and its reviews, leaving a mark at [deletedAt] for sync. */
        fun delete(id: String, deletedAt: Instant) {
            if (queries.selectCard(id).executeAsOneOrNull() == null) return
            queries.deleteReviewsOfCard(id)
            queries.deleteCard(id)
            syncQueries.saveDeletion(id, deletedAt.toEpochMilliseconds())
            syncQueries.recordChange(id)
        }
    }

    private fun readDeletion(id: String): CardDeletion? = syncQueries.selectDeletion(id).executeAsOneOrNull()
        ?.let { CardDeletion(it.id, Instant.fromEpochMilliseconds(it.deleted_at)) }

    private fun readBatch(sequence: Long): ChangeBatch {
        val ids = syncQueries.changesAfter(sequence).executeAsList()
        return ChangeBatch(
            syncQueries.lastSequence().executeAsOne(),
            CardChanges(
                ids.mapNotNull(::read),
                ids.mapNotNull(::readDeletion),
            ),
        )
    }

    private fun read(id: String): Card? =
        queries.selectCard(id).executeAsOneOrNull()?.toCard(queries.selectReviewsOfCard(id).executeAsList())

    private fun readAll(): List<Card> {
        val reviewsByCard = queries.selectAllReviews().executeAsList().groupBy { it.card_id }
        return queries.selectAllCards().executeAsList().map { row -> row.toCard(reviewsByCard[row.id].orEmpty()) }
    }

    private fun write(card: Card) {
        queries.deleteReviewsOfCard(card.id)
        queries.saveCard(card.toRow())
        card.reviews.forEach { review ->
            queries.insertReview(
                card_id = card.id,
                reviewed_at = review.reviewedAt.toEpochMilliseconds(),
                recall = review.recall.toText(),
                ladder_step_before = review.ladderStepBefore.toLong(),
            )
        }
        syncQueries.recordChange(card.id)
    }

    private fun signalChanges() {
        _changes.value = syncQueries.lastSequence().executeAsOne()
    }
}
