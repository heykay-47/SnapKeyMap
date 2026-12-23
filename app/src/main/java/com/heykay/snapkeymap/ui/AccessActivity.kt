package com.heykay.snapkeymap.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.heykay.snapkeymap.AccessNeed
import com.heykay.snapkeymap.AccessPrompts
import com.heykay.snapkeymap.SnapEngine

class AccessActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val need = AccessNeed.entries.firstOrNull { it.name == intent.getStringExtra(EXTRA_NEED) }
        if (need == null) {
            finish()
            return
        }
        enableEdgeToEdge()
        setContent {
            val config by SnapEngine.store.config.collectAsStateWithLifecycle()
            SnapTheme(config) {
                // Saved when it's ticked, so it holds however the user leaves the dialog.
                val dontAskAgain = need in config.dontAskAccess
                val onDontAskAgainChange = { on: Boolean -> AccessPrompts.setDontAskAgain(need, on) }
                when (need) {
                    AccessNeed.DO_NOT_DISTURB -> DndAccessDialog(
                        onDone = ::finish,
                        dontAskAgain = dontAskAgain,
                        onDontAskAgainChange = onDontAskAgainChange,
                    )
                    AccessNeed.TASKER -> TaskerAccessDialog(::finish, dontAskAgain, onDontAskAgainChange)
                    AccessNeed.SERVICE -> SnapDialog(
                        onDismissRequest = ::finish,
                        title = "Turn on the SnapKey Map service?",
                        body = "This action runs through the SnapKey Map service. Turn it on in Accessibility settings.",
                        confirm = DialogAction("Open settings") {
                            openAccessibilitySettings()
                            finish()
                        },
                        dismiss = DialogAction("Not now", ::finish),
                    ) {
                        DontAskAgainCheckbox(dontAskAgain, onDontAskAgainChange)
                    }
                }
            }
        }
    }

    companion object {
        private const val EXTRA_NEED = "need"

        fun intent(context: Context, need: AccessNeed): Intent =
            Intent(context, AccessActivity::class.java)
                .putExtra(EXTRA_NEED, need.name)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
