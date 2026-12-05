package dev.sabti.againandagain.core.sync

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.plugins.HttpTimeout

/**
 * Creates the phone's HTTPS client for the desktop's sync server, accepting only certificates that [trust] accepts
 * (D-085), with bounded timeouts and no redirects that could carry the secret elsewhere.
 */
fun syncHttpClient(trust: CertificateTrust): HttpClient = platformSyncHttpClient(trust) {
    followRedirects = false
    install(HttpTimeout) {
        connectTimeoutMillis = 3000
        requestTimeoutMillis = 15000
        socketTimeoutMillis = 10000
    }
}

/**
 * The platform's HTTPS engine with certificate pinning: CIO with a trust manager on the desktop and Android, and
 * Darwin with a server trust check on iOS, where CIO has no TLS.
 */
internal expect fun platformSyncHttpClient(
    trust: CertificateTrust,
    configure: HttpClientConfig<*>.() -> Unit,
): HttpClient
