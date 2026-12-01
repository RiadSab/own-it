package dev.sabti.againandagain.core.storage

import dev.sabti.againandagain.core.card.Card
import dev.sabti.againandagain.core.storage.db.WheelDatabase
import kotlinx.coroutines.CoroutineDispatcher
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

    /** Inserts [card], or replaces the stored card with the same id, together with its whole review history. */
    suspend fun save(card: Card) {
        withContext(dispatcher) {
            queries.transaction {
                queries.takeWriteLock()
                if (syncQueries.selectDeletion(card.id).executeAsOneOrNull() == null) write(card)
            }
        }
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
        }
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
        }
    }

    /** Returns the card with this [id], or `null` when there is none. */
    suspend fun find(id: String): Card? = withContext(dispatcher) {
        queries.transactionWithResult { read(id) }
    }

    /** Returns every card, learned ones included, oldest first. */
    suspend fun all(): List<Card> = withContext(dispatcher) {
        queries.transactionWithResult {
            val reviewsByCard = queries.selectAllReviews().executeAsList().groupBy { it.card_id }
            queries.selectAllCards().executeAsList().map { row -> row.toCard(reviewsByCard[row.id].orEmpty()) }
        }
    }

    private fun read(id: String): Card? =
        queries.selectCard(id).executeAsOneOrNull()?.toCard(queries.selectReviewsOfCard(id).executeAsList())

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
}
