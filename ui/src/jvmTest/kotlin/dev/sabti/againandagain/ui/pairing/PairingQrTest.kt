package dev.sabti.againandagain.ui.pairing

import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import dev.sabti.againandagain.core.sync.PairingOffer
import dev.sabti.againandagain.core.sync.SyncIdentity
import kotlin.test.Test
import kotlin.test.assertEquals

class PairingQrTest {
    @Test
    fun generatedQrDecodesToTheExactPairingPayload() {
        val offer =
            PairingOffer(
                listOf("https://192.168.1.2:53217"),
                SyncIdentity("test-database", "a".repeat(64)),
                "b".repeat(64),
            )
        val code = encodePairingQr(offer.toJson())
        val width = code.rows.size * 4
        val pixels =
            IntArray(width * width) { i ->
                if (code.rows[i / width / 4][i % width / 4]) 0xff000000.toInt() else 0xffffffff.toInt()
            }
        val bitmap = BinaryBitmap(HybridBinarizer(RGBLuminanceSource(width, width, pixels)))
        assertEquals(offer.toJson(), QRCodeReader().decode(bitmap).text)
    }
}
