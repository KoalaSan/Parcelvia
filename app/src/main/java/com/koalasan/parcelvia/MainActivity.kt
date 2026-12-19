package com.koalasan.parcelvia

import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.koalasan.parcelvia.ui.ParcelviaApp
import java.util.Locale

class ParcelviaApp : Application()

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        // Language is mirrored to plain prefs so it can apply before DataStore loads.
        val lang = newBase.getSharedPreferences("ui", MODE_PRIVATE).getString("language", "SYSTEM")
        if (lang == "ES" || lang == "EN") {
            val locale = Locale(lang.lowercase())
            Locale.setDefault(locale)
            val config = Configuration(newBase.resources.configuration).apply { setLocale(locale) }
            super.attachBaseContext(newBase.createConfigurationContext(config))
        } else super.attachBaseContext(newBase)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val sharedText = extractSharedText(intent)
        val parcelId = intent?.getLongExtra("parcelId", -1L)?.takeIf { it > 0 }
        setContent { ParcelviaApp(initialImportText = sharedText, initialParcelId = parcelId,
            initialShortcut = intent?.getStringExtra("shortcut")) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        recreate()
    }

    private fun extractSharedText(intent: Intent?): String? {
        if (intent == null) return null
        return when (intent.action) {
            Intent.ACTION_SEND, Intent.ACTION_PROCESS_TEXT ->
                intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
                    ?: intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()
            else -> null
        }
    }
}
