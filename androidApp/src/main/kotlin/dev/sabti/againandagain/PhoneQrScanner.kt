package dev.sabti.againandagain

import android.content.ActivityNotFoundException
import androidx.activity.ComponentActivity
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import dev.sabti.againandagain.ui.pairing.QrScanner
import kotlinx.coroutines.CompletableDeferred

/** The camera entry point. The scanner asks for permission only when opened, and works without Play services. */
class PhoneQrScanner(activity: ComponentActivity) : QrScanner {
    private var pending: CompletableDeferred<String?>? = null
    private val launcher = activity.registerForActivityResult(ScanContract()) { result ->
        pending?.complete(result.contents)
    }

    override suspend fun scan(): String? {
        if (pending != null) return null
        val result = CompletableDeferred<String?>()
        pending = result
        return try {
            launcher.launch(
                ScanOptions().setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                    .setPrompt("Scan the code shown by again&again on your computer")
                    .setBeepEnabled(false).setOrientationLocked(false),
            )
            result.await()
        } catch (_: ActivityNotFoundException) {
            null
        } finally {
            pending = null
            result.cancel()
        }
    }
}
