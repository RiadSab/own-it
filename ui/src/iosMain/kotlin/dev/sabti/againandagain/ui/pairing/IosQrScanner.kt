package dev.sabti.againandagain.ui.pairing

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.AVFoundation.AVAuthorizationStatusAuthorized
import platform.AVFoundation.AVAuthorizationStatusNotDetermined
import platform.AVFoundation.AVCaptureConnection
import platform.AVFoundation.AVCaptureDevice
import platform.AVFoundation.AVCaptureDeviceInput
import platform.AVFoundation.AVCaptureMetadataOutput
import platform.AVFoundation.AVCaptureMetadataOutputObjectsDelegateProtocol
import platform.AVFoundation.AVCaptureOutput
import platform.AVFoundation.AVCaptureSession
import platform.AVFoundation.AVCaptureVideoPreviewLayer
import platform.AVFoundation.AVLayerVideoGravityResizeAspectFill
import platform.AVFoundation.AVMediaTypeVideo
import platform.AVFoundation.AVMetadataMachineReadableCodeObject
import platform.AVFoundation.AVMetadataObjectTypeQRCode
import platform.AVFoundation.authorizationStatusForMediaType
import platform.AVFoundation.requestAccessForMediaType
import platform.CoreGraphics.CGRectMake
import platform.UIKit.NSTextAlignmentCenter
import platform.UIKit.UIAction
import platform.UIKit.UIButton
import platform.UIKit.UIButtonTypeSystem
import platform.UIKit.UIColor
import platform.UIKit.UIControlStateNormal
import platform.UIKit.UIFont
import platform.UIKit.UILabel
import platform.UIKit.UIViewController
import platform.darwin.DISPATCH_QUEUE_PRIORITY_DEFAULT
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_global_queue
import platform.darwin.dispatch_get_main_queue
import kotlin.coroutines.resume

/**
 * Scans the desktop's pairing QR code with the iPhone camera (D-090). The camera permission is asked only when the
 * scanner opens. `null` means cancelled or no camera; typed pairing stays available.
 *
 * @param host the view controller that presents the scanner.
 */
internal class IosQrScanner(private val host: () -> UIViewController?) : QrScanner {
    override suspend fun scan(): String? {
        val presenter = host() ?: return null
        if (!isCameraAllowed()) return null
        return suspendCancellableCoroutine { continuation ->
            val scanner = QrScannerViewController { result -> if (continuation.isActive) continuation.resume(result) }
            continuation.invokeOnCancellation { dispatch_async(dispatch_get_main_queue()) { scanner.close(null) } }
            presenter.presentViewController(scanner, animated = true, completion = null)
        }
    }

    private suspend fun isCameraAllowed(): Boolean =
        when (AVCaptureDevice.authorizationStatusForMediaType(AVMediaTypeVideo)) {
            AVAuthorizationStatusAuthorized -> true

            AVAuthorizationStatusNotDetermined -> suspendCancellableCoroutine { continuation ->
                AVCaptureDevice.requestAccessForMediaType(AVMediaTypeVideo) { granted -> continuation.resume(granted) }
            }

            else -> false
        }
}

// A sheet with the camera preview, a short prompt and a Cancel button. Swiping the sheet down also cancels.
@OptIn(ExperimentalForeignApi::class)
private class QrScannerViewController(private val onResult: (String?) -> Unit) :
    UIViewController(nibName = null, bundle = null),
    AVCaptureMetadataOutputObjectsDelegateProtocol {
    private val session = AVCaptureSession()
    private val preview = AVCaptureVideoPreviewLayer(session = session)
    private val prompt = UILabel()
    private val cancel = UIButton.buttonWithType(
        buttonType = UIButtonTypeSystem,
        primaryAction = UIAction.actionWithHandler { close(null) },
    )
    private var isFinished = false

    override fun viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = UIColor.blackColor
        preview.videoGravity = AVLayerVideoGravityResizeAspectFill
        view.layer.addSublayer(preview)

        prompt.text = "Scan the code shown by own it on your computer"
        prompt.textColor = UIColor.whiteColor
        prompt.textAlignment = NSTextAlignmentCenter
        prompt.numberOfLines = 0
        prompt.font = UIFont.systemFontOfSize(17.0)
        view.addSubview(prompt)

        cancel.setTitle("Cancel", forState = UIControlStateNormal)
        cancel.setTitleColor(UIColor.whiteColor, forState = UIControlStateNormal)
        cancel.titleLabel?.font = UIFont.systemFontOfSize(19.0)
        view.addSubview(cancel)

        if (!configureSession()) {
            prompt.text = "The camera is not available. Type the address and code instead."
            return
        }
        // startRunning blocks until the camera is ready, so it runs off the main thread.
        dispatch_async(dispatch_get_global_queue(DISPATCH_QUEUE_PRIORITY_DEFAULT.toLong(), 0u)) {
            session.startRunning()
        }
    }

    override fun viewDidLayoutSubviews() {
        super.viewDidLayoutSubviews()
        preview.frame = view.bounds
        view.bounds.useContents {
            val margin = 24.0
            prompt.setFrame(CGRectMake(margin, margin * 2, size.width - margin * 2, 60.0))
            cancel.setFrame(CGRectMake(margin, size.height - 110.0, size.width - margin * 2, 50.0))
        }
    }

    override fun viewDidDisappear(animated: Boolean) {
        super.viewDidDisappear(animated)
        // A swipe down closes the sheet without a result.
        finish(null)
    }

    override fun captureOutput(
        output: AVCaptureOutput,
        didOutputMetadataObjects: List<*>,
        fromConnection: AVCaptureConnection,
    ) {
        val text = didOutputMetadataObjects.filterIsInstance<AVMetadataMachineReadableCodeObject>()
            .firstNotNullOfOrNull { it.stringValue }
        if (text != null) close(text)
    }

    /** Ends the scan with [result] and closes the sheet. Only the first result counts. */
    fun close(result: String?) {
        finish(result)
        if (presentingViewController != null) dismissViewControllerAnimated(true, completion = null)
    }

    private fun finish(result: String?) {
        if (isFinished) return
        isFinished = true
        dispatch_async(dispatch_get_global_queue(DISPATCH_QUEUE_PRIORITY_DEFAULT.toLong(), 0u)) {
            session.stopRunning()
        }
        onResult(result)
    }

    private fun configureSession(): Boolean {
        val camera = AVCaptureDevice.defaultDeviceWithMediaType(AVMediaTypeVideo) ?: return false
        val input = AVCaptureDeviceInput.deviceInputWithDevice(camera, error = null) ?: return false
        if (!session.canAddInput(input)) return false
        session.addInput(input)
        val output = AVCaptureMetadataOutput()
        if (!session.canAddOutput(output)) return false
        session.addOutput(output)
        output.setMetadataObjectsDelegate(this, queue = dispatch_get_main_queue())
        // The QR type is available only once the output belongs to a session with a camera.
        output.metadataObjectTypes = listOf(AVMetadataObjectTypeQRCode)
        return true
    }
}
