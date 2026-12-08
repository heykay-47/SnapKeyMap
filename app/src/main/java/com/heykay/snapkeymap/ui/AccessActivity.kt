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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
                var granting by remember { mutableStateOf(false) }
                if (granting) DndAccessDialog(onDone = ::finish) else AlertDialog(
                    onDismissRequest = ::finish,
                    title = {
                        Text(when (need) {
                            AccessNeed.DO_NOT_DISTURB -> "Allow Do Not Disturb access?"
                            AccessNeed.SERVICE -> "Turn on the SnapKey Map service?"
                        })
                    },
                    text = {
                        Text(when (need) {
                            AccessNeed.DO_NOT_DISTURB -> "SnapKey Map needs it to change Do Not Disturb and to switch to Silent."
                            AccessNeed.SERVICE -> "This action runs through the SnapKey Map service. Turn it on in Accessibility settings."
                        })
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            when (need) {
                                AccessNeed.DO_NOT_DISTURB -> granting = true
                                AccessNeed.SERVICE -> {
                                    openAccessibilitySettings()
                                    finish()
                                }
                            }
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
