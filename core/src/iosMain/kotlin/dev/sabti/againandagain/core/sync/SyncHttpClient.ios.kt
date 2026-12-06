package dev.sabti.againandagain.core.sync

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.darwin.Darwin
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.convert
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.usePinned
import platform.CoreCrypto.CC_SHA256
import platform.CoreCrypto.CC_SHA256_DIGEST_LENGTH
import platform.CoreFoundation.CFDataGetBytePtr
import platform.CoreFoundation.CFDataGetLength
import platform.CoreFoundation.CFRelease
import platform.Foundation.NSURLAuthenticationMethodServerTrust
import platform.Foundation.NSURLCredential
import platform.Foundation.NSURLSessionAuthChallengeCancelAuthenticationChallenge
import platform.Foundation.NSURLSessionAuthChallengePerformDefaultHandling
import platform.Foundation.NSURLSessionAuthChallengeUseCredential
import platform.Foundation.credentialForTrust
import platform.Foundation.serverTrust
import platform.Security.SecCertificateCopyData
import platform.Security.SecTrustGetCertificateAtIndex

// NSURLSession asks how to treat the server's certificate. The desktop's certificate is accepted only when its
// fingerprint matches; the system's certificate authorities play no part, since the desktop signs its own (D-085).
@OptIn(ExperimentalForeignApi::class)
internal actual fun platformSyncHttpClient(
    trust: CertificateTrust,
    configure: HttpClientConfig<*>.() -> Unit,
): HttpClient = HttpClient(Darwin) {
    engine {
        handleChallenge { _, _, challenge, completionHandler ->
            val space = challenge.protectionSpace
            val serverTrust = space.serverTrust
            when {
                space.authenticationMethod != NSURLAuthenticationMethodServerTrust ->
                    completionHandler(NSURLSessionAuthChallengePerformDefaultHandling, null)

                serverTrust != null && leafSha256(serverTrust)?.let(trust::accept) == true ->
                    completionHandler(
                        NSURLSessionAuthChallengeUseCredential,
                        NSURLCredential.credentialForTrust(serverTrust),
                    )

                else -> completionHandler(NSURLSessionAuthChallengeCancelAuthenticationChallenge, null)
            }
        }
    }
    configure()
}

@OptIn(ExperimentalForeignApi::class)
private fun leafSha256(serverTrust: platform.Security.SecTrustRef): String? {
    val certificate = SecTrustGetCertificateAtIndex(serverTrust, 0) ?: return null
    val data = SecCertificateCopyData(certificate) ?: return null
    try {
        val length = CFDataGetLength(data).toInt()
        val bytes = CFDataGetBytePtr(data) ?: return null
        val digest = ByteArray(CC_SHA256_DIGEST_LENGTH)
        digest.usePinned { pinned ->
            CC_SHA256(bytes, length.convert(), pinned.addressOf(0).reinterpret())
        }
        return hex(digest)
    } finally {
        CFRelease(data)
    }
}

internal actual fun platformRelayClient(configure: HttpClientConfig<*>.() -> Unit): HttpClient =
    HttpClient(Darwin, configure)
