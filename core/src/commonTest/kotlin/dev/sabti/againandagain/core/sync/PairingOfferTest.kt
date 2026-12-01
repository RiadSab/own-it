package dev.sabti.againandagain.core.sync

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class PairingOfferTest {
    @Test
    fun qrPayloadRoundTripsEveryAddressAndTheSecret() {
        val offer = PairingOffer(
            listOf("http://192.168.1.2:53217", "http://10.0.0.2:53217"),
            SyncIdentity("database", "a".repeat(64)),
        )
        assertEquals(offer, assertIs<SyncDecode.Valid<PairingOffer>>(PairingOffer.decode(offer.toJson())).value)
        assertEquals(SyncDecode.Invalid, PairingOffer.decode(offer.copy(app = "another-app").toJson()))
        assertEquals(SyncDecode.UnsupportedVersion, PairingOffer.decode(offer.copy(version = 2).toJson()))
        assertEquals(SyncDecode.Invalid, PairingOffer.decode(offer.copy(addresses = emptyList()).toJson()))
        assertEquals(SyncDecode.Invalid, PairingOffer.decode("https://example.org"))
    }

    @Test
    fun typedAddressAllowsOnlyAnIpOrLocalhostAndAPort() {
        assertEquals("http://192.168.1.2:53217", normalizeSyncAddress(" 192.168.1.2:53217/ "))
        assertEquals("http://10.0.2.2:53217", normalizeSyncAddress("http://10.0.2.2:53217"))
        assertEquals("http://localhost:1234", normalizeSyncAddress("localhost:1234"))
        listOf(
            "", "192.168.1.2", "256.1.2.3:80", "1.2.3.4:0", "1.2.3.4:65536", "1.2.3.4:80/path",
            "https://1.2.3.4:80", "user:pass@1.2.3.4:80", "1.2.3.4:80?token=x",
        ).forEach {
            assertNull(normalizeSyncAddress(it))
        }
    }
}
