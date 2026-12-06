package dev.sabti.againandagain.core.sync

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PairingOfferTest {
    private val pin = "0123456789abcdef".repeat(4)

    @Test
    fun qrPayloadRoundTripsEveryAddressTheSecretAndTheCertificate() {
        val offer = PairingOffer(
            listOf("https://192.168.1.2:53217", "https://10.0.0.2:53217"),
            SyncIdentity("database", "a".repeat(64)),
            pin,
        )
        assertEquals(offer, assertIs<SyncDecode.Valid<PairingOffer>>(PairingOffer.decode(offer.toJson())).value)
        assertEquals(SyncDecode.Invalid, PairingOffer.decode(offer.copy(app = "another-app").toJson()))
        assertEquals("own-it", offer.app)
        // A desktop of an earlier version still names the app again-and-again (D-095).
        val legacy = offer.copy(app = "again-and-again")
        assertEquals(SyncDecode.Valid(legacy), PairingOffer.decode(legacy.toJson()))
        assertEquals(SyncDecode.UnsupportedVersion, PairingOffer.decode(offer.copy(version = 1).toJson()))
        assertEquals(SyncDecode.Invalid, PairingOffer.decode(offer.copy(addresses = emptyList()).toJson()))
        assertEquals(SyncDecode.Invalid, PairingOffer.decode(offer.copy(certificateSha256 = "ABC").toJson()))
        assertEquals(SyncDecode.Invalid, PairingOffer.decode(offer.copy(certificateSha256 = pin.uppercase()).toJson()))
        assertEquals(SyncDecode.Invalid, PairingOffer.decode("https://example.org"))
    }

    @Test
    fun typedAddressAllowsOnlyAnIpOrLocalhostAndAPortAndBecomesHttps() {
        assertEquals("https://192.168.1.2:53217", normalizeSyncAddress(" 192.168.1.2:53217/ "))
        assertEquals("https://10.0.2.2:53217", normalizeSyncAddress("http://10.0.2.2:53217"))
        assertEquals("https://10.0.2.2:53217", normalizeSyncAddress("https://10.0.2.2:53217"))
        assertEquals("https://localhost:1234", normalizeSyncAddress("localhost:1234"))
        listOf(
            "", "192.168.1.2", "256.1.2.3:80", "1.2.3.4:0", "1.2.3.4:65536", "1.2.3.4:80/path",
            "ftp://1.2.3.4:80", "user:pass@1.2.3.4:80", "1.2.3.4:80?token=x",
        ).forEach {
            assertNull(normalizeSyncAddress(it))
        }
    }

    @Test
    fun theTrustAcceptsOnlyThePinnedCertificateAndRecordsWhatItSaw() {
        val pinned = CertificateTrust(pin)
        val firstUse = CertificateTrust(null)

        assertTrue(pinned.accept(pin.uppercase()))
        assertFalse(pinned.isMismatch)
        assertFalse(pinned.accept("f".repeat(64)))
        assertTrue(pinned.isMismatch)
        assertTrue(firstUse.accept(pin))
        assertEquals(pin, firstUse.seenSha256)
        assertFalse(firstUse.isMismatch)
    }

    @Test
    fun fingerprintsAre64LowercaseHexDigits() {
        assertTrue(isCertificateFingerprint(pin))
        assertFalse(isCertificateFingerprint(pin.uppercase()))
        assertFalse(isCertificateFingerprint(pin.drop(1)))
        assertEquals("00ff10", hex(byteArrayOf(0, -1, 16)))
    }
}
