package com.heykay.snapkeymap.ui

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import com.heykay.snapkeymap.AppShortcut
import com.heykay.snapkeymap.shortcutMessage
import com.heykay.snapkeymap.toggleMapping
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Runs an [AppShortcut] or opens the widget's [PageRequest], and shows nothing itself. It isn't exported: Android
 * starts shortcuts and widget taps as this app, so the launcher can still use them and other apps can't.
 */
class ShortcutActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        when (AppShortcut.entries.firstOrNull { it.id == intent.action }) {
            AppShortcut.ON_OFF -> {
                val state = toggleMapping()
                Toast.makeText(applicationContext, shortcutMessage(state), Toast.LENGTH_SHORT).show()
                if (state.opensApp) openApp()
            }
            AppShortcut.TEACH -> {
                teachRequested.value = true
                openApp()
            }
            null -> PageRequest.entries.firstOrNull { it.id == intent.action }?.let {
                pageRequested.value = it
                openApp()
            }
        }
        finish()
    }

    private fun openApp() = startActivity(Intent(this, MainActivity::class.java))

    companion object {
        /**
         * Asks [MainActivity] for the teaching page. It's not an intent extra, because other apps can start that
         * activity, and because Android delivers an intent again after a rotation or from Recents.
         */
        internal val teachRequested = MutableStateFlow(false)

        /** Asks [MainActivity] for the page of a widget tap, in the same way. */
        internal val pageRequested = MutableStateFlow<PageRequest?>(null)
    }
}
