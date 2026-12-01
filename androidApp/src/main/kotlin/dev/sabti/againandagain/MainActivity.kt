package dev.sabti.againandagain

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dev.sabti.againandagain.ui.App

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val dependencies = PhoneWheel.dependencies(applicationContext)
        setContent {
            App(dependencies)
        }
    }
}
