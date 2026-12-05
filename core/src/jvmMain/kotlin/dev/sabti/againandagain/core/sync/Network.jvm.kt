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

/** Lists the computer's current IPv4 addresses. Typed pairing stays available if enumeration fails. */
fun localSyncAddresses(port: Int): List<String> = try {
    NetworkInterface.getNetworkInterfaces()?.toList().orEmpty().filter { it.isUp && !it.isLoopback }
        .flatMap { it.inetAddresses.toList() }.filterIsInstance<Inet4Address>()
        .filter { it.isSiteLocalAddress }.map { "https://${it.hostAddress}:$port" }.distinct().sorted()
} catch (_: SocketException) {
    emptyList()
}
