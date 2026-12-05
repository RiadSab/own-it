package dev.sabti.againandagain.core.sync

import io.ktor.network.tls.certificates.buildKeyStore
import io.ktor.network.tls.extensions.HashAlgorithm
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.cert.X509Certificate
import java.util.Base64
import javax.security.auth.x500.X500Principal
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/**
 * The desktop's self-signed HTTPS certificate and its private key (D-085). Phones pin [sha256], which the QR code
 * carries, so the certificate needs no certificate authority and is the same whatever the computer's address.
 */
class DesktopCertificate private constructor(
    /** The key store holding the key and certificate under [ALIAS], protected by [password]. */
    val keyStore: KeyStore,
    private val password: String,
) {
    /** The certificate phones check. */
    val certificate: X509Certificate = keyStore.getCertificate(ALIAS) as X509Certificate

    /** The SHA-256 fingerprint of [certificate], as lowercase hex. */
    val sha256: String = certificateSha256(certificate)

    /** The password of [keyStore] and of the key in it. */
    fun password(): CharArray = password.toCharArray()

    /** Writes the key store and its password as one string for the device-local settings. */
    fun encode(): String {
        val bytes = ByteArrayOutputStream().also { keyStore.store(it, password()) }.toByteArray()
        return "$password:${Base64.getEncoder().encodeToString(bytes)}"
    }

    /** Whether the certificate is still valid for at least another 30 days, so it never expires during a sync. */
    fun isUsableAt(now: Instant): Boolean =
        certificate.notAfter.toInstant().toEpochMilli() > (now + RENEW_BEFORE).toEpochMilliseconds()

    companion object {
        /** The key store alias of the sync certificate. */
        const val ALIAS = "sync"

        private val RENEW_BEFORE = 30.days
        private const val DAYS_VALID = 3650L
        private const val KEY_SIZE = 2048
        private const val KEY_STORE_TYPE = "PKCS12"

        /**
         * Creates a new certificate: an RSA key of 2048 bits, signed with SHA-256 and valid for ten years, for the
         * name [SYNC_CERTIFICATE_NAME]. Ktor's defaults (SHA-1, 1024 bits, 3 days) are too weak for this.
         */
        fun create(): DesktopCertificate {
            val password = newSyncSecret()
            val keyStore = buildKeyStore {
                certificate(ALIAS) {
                    this.password = password
                    subject = X500Principal("CN=$SYNC_CERTIFICATE_NAME")
                    domains = listOf(SYNC_CERTIFICATE_NAME)
                    ipAddresses = emptyList()
                    daysValid = DAYS_VALID
                    keySizeInBits = KEY_SIZE
                    hash = HashAlgorithm.SHA256
                }
            }
            // The key moves to a PKCS #12 store, the standard format, protected by the same password as the key.
            val copy = KeyStore.getInstance(KEY_STORE_TYPE).apply { load(null, null) }
            copy.setEntry(
                ALIAS,
                keyStore.getEntry(ALIAS, KeyStore.PasswordProtection(password.toCharArray())),
                KeyStore.PasswordProtection(password.toCharArray()),
            )
            return DesktopCertificate(copy, password)
        }

        /** Reads a certificate written by [encode], or returns `null` when the text is not one. */
        fun decode(text: String): DesktopCertificate? {
            val password = text.substringBefore(':', missingDelimiterValue = "")
            val encoded = text.substringAfter(':', missingDelimiterValue = "")
            if (password.isEmpty() || encoded.isEmpty()) return null
            return try {
                val keyStore = KeyStore.getInstance(KEY_STORE_TYPE)
                keyStore.load(ByteArrayInputStream(Base64.getDecoder().decode(encoded)), password.toCharArray())
                if (keyStore.getCertificate(ALIAS) !is X509Certificate) null else DesktopCertificate(keyStore, password)
            } catch (_: IOException) {
                null
            } catch (_: GeneralSecurityException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            }
        }

        /** Loads the stored certificate through [settings], creating and storing a new one when it is missing or ends soon. */
        suspend fun load(settings: SyncSettings, clock: Clock): DesktopCertificate {
            val text = settings.desktopCertificate(
                create = { create().encode() },
                isUsable = { decode(it)?.isUsableAt(clock.now()) == true },
            )
            return checkNotNull(decode(text)) { "The stored sync certificate could not be read." }
        }
    }
}
