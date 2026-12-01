package dev.sabti.againandagain.core.card

import kotlin.time.Instant

/** A permanent deletion mark that prevents another device from sending the card back (D-049). */
data class CardDeletion(val id: String, val deletedAt: Instant)
