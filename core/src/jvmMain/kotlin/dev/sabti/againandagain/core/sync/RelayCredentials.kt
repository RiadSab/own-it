package dev.sabti.againandagain.core.sync

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/** Creates a relay credential: 32 random bytes in URL-safe Base64 without padding (D-099). */
fun newRelayCredential(): String =
    Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(32).also(SecureRandom()::nextBytes))

/** Derives the public name of a [credential] for one [scope], so the relay never stores the credential itself. */
fun relayDigest(scope: String, credential: String): String =
    MessageDigest.getInstance("SHA-256").digest("own-it-relay-v1/$scope/$credential".toByteArray())
        .joinToString("") { it.toUByte().toString(16).padStart(2, '0') }
