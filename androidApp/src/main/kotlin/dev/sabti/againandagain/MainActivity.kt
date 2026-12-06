package dev.sabti.againandagain

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dev.sabti.againandagain.ui.App
import dev.sabti.againandagain.ui.editor.CardDraft
import dev.sabti.againandagain.ui.editor.cardDraftFromShare
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow

class MainActivity : ComponentActivity() {
    // Shares wait here until the screens collect them, even when they arrive before the first frame.
    private val sharedDrafts = Channel<CardDraft>(Channel.BUFFERED)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        // A recreated activity, after a rotation for example, has already handled its intent.
        if (savedInstanceState == null) handleShare(intent)
        val dependencies = PhoneWheel.dependencies(applicationContext)
        val reminders = PhoneReminders(this)
        val scanner = PhoneQrScanner(this)
        setContent {
            App(
                dependencies,
                sharedDrafts = sharedDrafts.receiveAsFlow(),
                reminders = reminders,
                qrScanner = scanner,
                onThemeApplied = { _, isDark -> matchSystemBars(isDark) },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShare(intent)
    }

    // The status and navigation bar icons follow the app's colors, which may differ from the system's (D-089).
    private fun matchSystemBars(isDark: Boolean) {
        val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { isDark }
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }

    /** Opens the card editor filled in when another app shared text or a link with this app (D-046). */
    private fun handleShare(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND || intent.type?.startsWith("text/") != true) return
        val draft = cardDraftFromShare(
            text = intent.getStringExtra(Intent.EXTRA_TEXT),
            subject = intent.getStringExtra(Intent.EXTRA_SUBJECT),
        )
        if (draft != null) sharedDrafts.trySend(draft)
    }
}
