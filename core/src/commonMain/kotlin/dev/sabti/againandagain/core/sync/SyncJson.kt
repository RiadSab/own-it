package dev.sabti.againandagain.core.sync

import dev.sabti.againandagain.core.card.Card
import dev.sabti.againandagain.core.card.CardDeletion
import dev.sabti.againandagain.core.card.CardKind
import dev.sabti.againandagain.core.card.CardSchedule
import dev.sabti.againandagain.core.card.CardSource
import dev.sabti.againandagain.core.card.NewCard
import dev.sabti.againandagain.core.card.Recall
import dev.sabti.againandagain.core.card.Review
import dev.sabti.againandagain.core.card.problems
import dev.sabti.againandagain.core.wheel.Scheduler
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.time.Instant

/** Versioned JSON at the transport boundary. Domain models have no serialization annotations (D-056). */
object SyncJson {
    /** Largest JSON message accepted by either endpoint, in bytes on the wire. */
    const val MAX_MESSAGE_BYTES: Int = 8 * 1024 * 1024

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    /** Encodes the phone's single sync request. */
    fun encodeRequest(request: SyncRequest): String = json.encodeToString(
        Message(
            version = request.changes.protocolVersion(),
            databaseId = request.databaseId,
            cursor = request.since,
            cards = request.changes.cards.map(Card::toDto),
            deletions = request.changes.deletions.map { DeletionDto(it.id, it.deletedAt.toEpochMilliseconds()) },
        ),
    )

    /** Decodes and validates the whole request, so invalid batches cannot partly change the wheel. */
    fun decodeRequest(text: String): SyncDecode<SyncRequest> = decode(text) { message, changes ->
        SyncRequest(message.databaseId, message.cursor, changes)
    }

    /** Encodes the desktop's reply after merging. */
    fun encodeReply(reply: SyncReply): String = json.encodeToString(
        Message(
            version = reply.changes.protocolVersion(),
            databaseId = reply.databaseId,
            cursor = reply.through,
            cards = reply.changes.cards.map(Card::toDto),
            deletions = reply.changes.deletions.map { DeletionDto(it.id, it.deletedAt.toEpochMilliseconds()) },
        ),
    )

    /** Decodes and validates a reply before any of its changes are stored. */
    fun decodeReply(text: String): SyncDecode<SyncReply> = decode(text) { message, changes ->
        SyncReply(message.databaseId, message.cursor, changes)
    }

    private fun <T> decode(text: String, create: (Message, CardChanges) -> T): SyncDecode<T> {
        if (text.length > MAX_MESSAGE_BYTES) return SyncDecode.Invalid
        return try {
            val message = json.decodeFromString<Message>(text)
            if (message.version !in 1..3) return SyncDecode.UnsupportedVersion
            if (message.databaseId.isBlank() || message.cursor < 0) return SyncDecode.Invalid
            val cards = message.cards.map { it.toCard() ?: return SyncDecode.Invalid }
            if (message.version < cards.protocolVersion()) return SyncDecode.Invalid
            if (message.deletions.any { it.id.isBlank() }) return SyncDecode.Invalid
            val deletions = message.deletions.map { CardDeletion(it.id, Instant.fromEpochMilliseconds(it.deletedAt)) }
            SyncDecode.Valid(create(message, CardChanges(cards, deletions)))
        } catch (_: IllegalArgumentException) {
            SyncDecode.Invalid
        }
    }
}

private fun Card.hasReadingReview(): Boolean = reviews.any { it.recall == Recall.REVISED }

private fun Card.hasChapter(): Boolean = isChapter || chapterId != null

// Version 2 added reading reviews (D-073) and version 3 chapters (D-078); other batches keep the oldest version.
private fun List<Card>.protocolVersion(): Int = when {
    any { it.hasChapter() } -> 3
    any { it.hasReadingReview() } -> 2
    else -> 1
}

private fun CardChanges.protocolVersion(): Int = cards.protocolVersion()

@Serializable
private data class Message(
    val version: Int = 1,
    val databaseId: String,
    val cursor: Long,
    val cards: List<CardDto> = emptyList(),
    val deletions: List<DeletionDto> = emptyList(),
)

@Serializable
private data class DeletionDto(val id: String, val deletedAt: Long)

@Serializable
private data class ReviewDto(val reviewedAt: Long, val recall: String, val ladderStepBefore: Int)

@Serializable
private data class CardDto(
    val id: String,
    val topic: String,
    val question: String,
    val answer: String,
    val sourceUrl: String? = null,
    val createdAt: Long,
    val joinsWheelAt: Long,
    val nextReviewAt: Long? = null,
    val ladderStep: Int = 0,
    val learnedAt: Long? = null,
    val reviews: List<ReviewDto> = emptyList(),
    val textsChangedAt: Long,
    val scheduleChangedAt: Long,
    val kind: String = "QUESTION",
    val chapterId: String? = null,
)

private fun Card.toDto(): CardDto = CardDto(
    id = id,
    topic = topic,
    question = question,
    answer = answer,
    sourceUrl = (source as? CardSource.Link)?.url,
    createdAt = createdAt.toEpochMilliseconds(),
    joinsWheelAt = joinsWheelAt.toEpochMilliseconds(),
    nextReviewAt = (schedule as? CardSchedule.Active)?.nextReviewAt?.toEpochMilliseconds(),
    ladderStep = (schedule as? CardSchedule.Active)?.ladderStep ?: 0,
    learnedAt = (schedule as? CardSchedule.Learned)?.learnedAt?.toEpochMilliseconds(),
    reviews = reviews.map { ReviewDto(it.reviewedAt.toEpochMilliseconds(), it.recall.name, it.ladderStepBefore) },
    textsChangedAt = textsChangedAt.toEpochMilliseconds(),
    scheduleChangedAt = scheduleChangedAt.toEpochMilliseconds(),
    kind = kind.name,
    chapterId = chapterId,
)

private fun CardDto.toCard(): Card? {
    val source = sourceUrl?.let(CardSource::Link) ?: CardSource.Chat
    val cardKind = CardKind.entries.find { it.name == kind } ?: return null
    if (id.isBlank()) return null
    // A chapter has only a name; its questions are the cards it holds (D-078).
    val valid = if (cardKind == CardKind.CHAPTER) {
        topic.isNotBlank() && chapterId == null
    } else {
        NewCard(topic = topic, question = question, answer = answer, source = source).problems().isEmpty() &&
            chapterId != id && chapterId?.isBlank() != true
    }
    if (!valid) return null
    if ((nextReviewAt == null) == (learnedAt == null) || ladderStep !in 0..Scheduler.DEFAULT_GAPS.size) return null
    if (reviews.any { it.ladderStepBefore !in 0..Scheduler.DEFAULT_GAPS.size }) return null
    if (reviews.zipWithNext().any { (a, b) -> a.reviewedAt > b.reviewedAt }) return null
    val history = reviews.map { review ->
        val recall = Recall.entries.find { it.name == review.recall } ?: return null
        Review(Instant.fromEpochMilliseconds(review.reviewedAt), recall, review.ladderStepBefore)
    }
    val schedule = if (learnedAt != null) {
        CardSchedule.Learned(Instant.fromEpochMilliseconds(learnedAt))
    } else {
        CardSchedule.Active(Instant.fromEpochMilliseconds(nextReviewAt ?: return null), ladderStep)
    }
    return Card(
        id = id,
        topic = topic,
        question = question,
        answer = answer,
        source = source,
        createdAt = Instant.fromEpochMilliseconds(createdAt),
        joinsWheelAt = Instant.fromEpochMilliseconds(joinsWheelAt),
        schedule = schedule,
        reviews = history,
        textsChangedAt = Instant.fromEpochMilliseconds(textsChangedAt),
        scheduleChangedAt = Instant.fromEpochMilliseconds(scheduleChangedAt),
        kind = cardKind,
        chapterId = chapterId,
    )
}
