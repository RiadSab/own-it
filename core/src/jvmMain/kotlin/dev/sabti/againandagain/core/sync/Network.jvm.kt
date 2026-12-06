package dev.sabti.againandagain.core.sync

import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.SocketException
import java.security.SecureRandom

/** Creates the desktop's 256-bit bearer secret with the platform's cryptographic random generator. */
fun newSyncSecret(): String = ByteArray(32).also(SecureRandom()::nextBytes)
    .joinToString("") { it.toUByte().toString(16).padStart(2, '0') }

/** Creates the typed fallback without characters that are easily confused, such as O and 0. */
fun newPairingCode(): String {
    val random = SecureRandom()
    val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    return (1..8).map { alphabet[random.nextInt(alphabet.length)] }.joinToString("")
}

/**
 * Lists the computer's current private IPv4 addresses, Wi-Fi and Ethernet first (D-091). Typed pairing stays
 * available if enumeration fails.
 */
fun localSyncAddresses(port: Int): List<String> = try {
    val addresses = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
        .filter { it.isUp && !it.isLoopback }
        .flatMap { network ->
            network.inetAddresses.toList().filterIsInstance<Inet4Address>().filter { it.isSiteLocalAddress }
                .map { LocalAddress(network.name, network.displayName.orEmpty(), it.hostAddress) }
        }
    syncAddresses(addresses, port)
} catch (_: SocketException) {
    emptyList()
}
