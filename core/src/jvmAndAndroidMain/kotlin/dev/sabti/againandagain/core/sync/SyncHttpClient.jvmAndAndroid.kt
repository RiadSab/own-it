package dev.sabti.againandagain.core.sync

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.cio.CIO
import java.security.MessageDigest
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import javax.net.ssl.X509TrustManager

// CIO checks the certificate's name against `serverName`, which is the fixed name in the desktop's certificate, and
// the trust manager compares the certificate's fingerprint (D-085).
internal actual fun platformSyncHttpClient(
    trust: CertificateTrust,
    configure: HttpClientConfig<*>.() -> Unit,
): HttpClient = HttpClient(CIO) {
    engine {
        https {
            serverName = SYNC_CERTIFICATE_NAME
            trustManager = PinningTrustManager(trust)
        }
    }
    configure()
}

/** Accepts the server's certificate only when [trust] accepts its SHA-256 fingerprint. */
internal class PinningTrustManager(private val trust: CertificateTrust) : X509TrustManager {
    override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {
        val leaf = chain?.firstOrNull() ?: throw CertificateException("The computer sent no certificate.")
        leaf.checkValidity()
        if (!trust.accept(certificateSha256(leaf))) throw CertificateException("The computer's certificate changed.")
    }

    override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?): Unit =
        throw CertificateException("The phone does not accept client certificates.")

    override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
}

/** The SHA-256 fingerprint of [certificate]'s encoded form, as lowercase hex. */
fun certificateSha256(certificate: X509Certificate): String =
    hex(MessageDigest.getInstance("SHA-256").digest(certificate.encoded))

internal actual fun platformRelayClient(configure: HttpClientConfig<*>.() -> Unit): HttpClient =
    HttpClient(CIO, configure)
