package dev.sabti.againandagain.core.sync

import dev.sabti.againandagain.core.storage.SettingRepository
import dev.sabti.againandagain.core.storage.db.WheelDatabase
import dev.sabti.againandagain.core.storage.withTestSqlDriver
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

// The rules of the optional sync relay (D-099): what a relay route and a relay-capable QR code may hold, and what a
// phone keeps of them.
class RelayTest {
    private val pin = "0123456789abcdef".repeat(4)
    private val identity = SyncIdentity("database", "a".repeat(64))
    private val route = RelayRoute(room = "ab".repeat(32), token = "Ab_-".repeat(10) + "xyz")

    @Test
    fun aRouteNeedsAHexRoomAndAUrlSafeToken() {
        assertTrue(route.isValid())
        assertFalse(route.copy(room = "AB".repeat(32)).isValid())
        assertFalse(route.copy(room = "ab".repeat(31)).isValid())
        assertFalse(route.copy(token = route.token.dropLast(1)).isValid())
        assertFalse(route.copy(token = route.token.dropLast(1) + "/").isValid())
    }

    @Test
    fun aVersionThreeOfferNeedsAValidRelayAndMayHaveNoLocalAddress() {
        val relayOnly = PairingOffer(emptyList(), identity, pin, version = 3, relay = route)
        val both = relayOnly.copy(addresses = listOf("https://192.168.1.2:53217"))

        assertEquals(relayOnly, assertIs<SyncDecode.Valid<PairingOffer>>(PairingOffer.decode(relayOnly.toJson())).value)
        assertEquals(both, assertIs<SyncDecode.Valid<PairingOffer>>(PairingOffer.decode(both.toJson())).value)
        assertEquals(SyncDecode.Invalid, PairingOffer.decode(relayOnly.copy(relay = null).toJson()))
        assertEquals(
            SyncDecode.Invalid,
            PairingOffer.decode(relayOnly.copy(relay = route.copy(token = "short")).toJson()),
        )
        assertEquals(SyncDecode.UnsupportedVersion, PairingOffer.decode(relayOnly.copy(version = 4).toJson()))
    }

    @Test
    fun aVersionTwoOfferStaysLocalOnly() {
        val local = PairingOffer(listOf("https://192.168.1.2:53217"), identity, pin)

        assertEquals(2, local.version)
        assertIs<SyncDecode.Valid<PairingOffer>>(PairingOffer.decode(local.toJson()))
        assertEquals(SyncDecode.Invalid, PairingOffer.decode(local.copy(relay = route).toJson()))
        assertEquals(SyncDecode.Invalid, PairingOffer.decode(local.copy(addresses = emptyList()).toJson()))
    }

    @Test
    fun savedPairingsLoadWithOrWithoutTheRelayFields() = runTest {
        withTestSqlDriver { driver ->
            val storage = SettingRepository(WheelDatabase(driver), StandardTestDispatcher(testScheduler))
            val settings = SyncSettings(storage)
            // A pairing saved before the relay existed has neither field.
            storage.saveLocalValue(
                "sync_phone_pairing",
                """{"address":"https://192.168.1.2:53217","identity":{"databaseId":"database",""" +
                    """"secret":"${"a".repeat(64)}"},"certificateSha256":"$pin","sentThrough":4}""",
            )
            val legacy = settings.phonePairing()
            assertEquals("https://192.168.1.2:53217", legacy?.address)
            assertNull(legacy?.relay)
            assertEquals(4, legacy?.sentThrough)

            val relayOnly = PhonePairing("", identity, pin, relay = route)
            settings.savePhonePairing(relayOnly)
            assertEquals(relayOnly, settings.phonePairing())

            settings.savePhonePairing(relayOnly.copy(relay = null))
            assertNull(settings.phonePairing(), "An empty address needs a relay")
            settings.savePhonePairing(relayOnly.copy(relay = route.copy(room = "not a room")))
            assertNull(settings.phonePairing())
            settings.savePhonePairing(relayOnly.copy(alternatives = listOf("192.168.1.2:53217")))
            assertNull(settings.phonePairing(), "Alternative addresses are stored normalized")
        }
    }

    @Test
    fun theDesktopKeepsItsRelayCredentialsUntilTheyAreRotated() = runTest {
        withTestSqlDriver { driver ->
            val settings = SyncSettings(SettingRepository(WheelDatabase(driver), StandardTestDispatcher(testScheduler)))
            var next = 0
            val create = { (++next).toString().padStart(43, 'c') }

            val first = settings.desktopRelayCredentials(create)
            assertEquals(first, settings.desktopRelayCredentials(create))
            assertNotEquals(first.first, first.second, "Registration and phone access use different credentials")

            val rotated = settings.rotateDesktopRelayCredentials(create)
            assertNotEquals(first, rotated)
            assertEquals(rotated, settings.desktopRelayCredentials(create))
        }
    }
}
