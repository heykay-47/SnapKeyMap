package com.heykay.snapkeymap.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
        setContent {
            val config by SnapEngine.store.config.collectAsStateWithLifecycle()
            SnapTheme(config.theme) {
                if (need == AccessNeed.DO_NOT_DISTURB) DndAccessDialog(
                    onDone = ::finish,
                    onDontAskAgain = {
                        AccessPrompts.dontAskAgain(need)
                        finish()
                    },
                ) else AlertDialog(
                    onDismissRequest = ::finish,
                    title = { Text("Turn on the SnapKey Map service?") },
                    text = { Text("This action runs through the SnapKey Map service. Turn it on in Accessibility settings.") },
                    confirmButton = {
                        TextButton(onClick = {
                            openAccessibilitySettings()
                            finish()
                        }) { Text("Allow") }
                    },
                    dismissButton = {
                        Row {
                            TextButton(onClick = {
                                AccessPrompts.dontAskAgain(need)
                                finish()
                            }) { Text("Don't ask again") }
                            TextButton(onClick = ::finish) { Text("Not now") }
                        }
                    },
                )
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
