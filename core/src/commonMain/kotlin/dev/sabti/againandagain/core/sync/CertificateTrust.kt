package dev.sabti.againandagain.core.sync

import kotlin.concurrent.Volatile

/**
 * Which certificate the phone accepts from the desktop's HTTPS sync server (D-085). The desktop signs its own
 * certificate, so no certificate authority vouches for it: the phone compares its SHA-256 fingerprint instead.
 *
 * @property pinnedSha256 the fingerprint from the QR code or an earlier pairing, as lowercase hex; `null` when typed
 * pairing trusts the first certificate it sees and pins it from then on.
 */
class CertificateTrust(val pinnedSha256: String?) {
    /** The fingerprint of the last certificate the server presented. */
    @Volatile
    var seenSha256: String? = null
        private set

    /** True when the server presented another certificate than the pinned one, so the phone has to pair again. */
    val isMismatch: Boolean
        get() = pinnedSha256 != null && seenSha256 != null && seenSha256 != pinnedSha256

    /** Records the server's certificate fingerprint and says whether the connection may go on. */
    fun accept(sha256: String): Boolean {
        val normalized = sha256.lowercase()
        seenSha256 = normalized
        return pinnedSha256 == null || pinnedSha256 == normalized
    }
}

/**
 * The name in the desktop's certificate, which the phone checks instead of the computer's IP address, since that
 * address can change while the certificate stays the same (D-085).
 */
const val SYNC_CERTIFICATE_NAME = "again-and-again.local"

/** Whether [text] is a SHA-256 fingerprint written as 64 lowercase hexadecimal digits. */
fun isCertificateFingerprint(text: String): Boolean = text.length == 64 && text.all { it in '0'..'9' || it in 'a'..'f' }

/** Writes [bytes] as lowercase hexadecimal, as fingerprints are compared. */
fun hex(bytes: ByteArray): String = bytes.joinToString("") { it.toUByte().toString(16).padStart(2, '0') }
