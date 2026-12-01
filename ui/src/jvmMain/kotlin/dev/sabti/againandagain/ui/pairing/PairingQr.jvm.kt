package dev.sabti.againandagain.ui.pairing

import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter

/** Encodes the QR on the JVM, keeping drawing and the screen in shared Compose code. */
fun encodePairingQr(payload: String): QrCode {
    val matrix = QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, 0, 0)
    return QrCode(List(matrix.height) { y -> List(matrix.width) { x -> matrix[x, y] } })
}
