package org.aurex

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import org.aurex.ui.AurexApp
import org.aurex.ui.AurexTheme

class MainActivity : ComponentActivity() {
    // Text shared to Aurex from another app. It opens the "Save to Aurex" dialog.
    private var shared by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Android 15 forces edge to edge. The app is always dark, so the system bars are transparent
        // with light icons, whatever the phone's own light or dark setting is.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        // A new launch reads the shared text. A restart (for example a rotation) keeps what was still open.
        shared = if (savedInstanceState == null) {
            sharedTextOf(intent)
        } else {
            savedInstanceState.getString(STATE_SHARED)
        }
        setContent {
            AurexTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AurexApp(sharedText = shared, onSharedHandled = { shared = null })
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        shared?.let { outState.putString(STATE_SHARED, it) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        // Only a new share replaces the waiting text. Opening the app from the launcher keeps it.
        sharedTextOf(intent)?.let { shared = it }
    }

    private fun sharedTextOf(intent: Intent?): String? {
        if (intent == null || intent.action != Intent.ACTION_SEND) return null
        val text = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim()
        return if (text.isNullOrEmpty()) null else text
    }

    private companion object {
        const val STATE_SHARED = "shared_text"
    }
}
