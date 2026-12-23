package com.heykay.snapkeymap.ui

import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import com.heykay.snapkeymap.Config
import com.heykay.snapkeymap.R
import com.heykay.snapkeymap.SnapEngine

internal enum class HomeDialog { PLAY_FEE, WHATS_NEW }

internal fun homeDialogs(config: Config, installedVersionCode: Int, hasNotes: Boolean): List<HomeDialog> = buildList {
    if (!config.playFeeAskSeen) add(HomeDialog.PLAY_FEE)
    if (config.lockNoteDue || hasNotes && hasNewNotes(config, installedVersionCode)) add(HomeDialog.WHATS_NEW)
}

private fun hasNewNotes(config: Config, installedVersionCode: Int) = installedVersionCode > config.whatsNewSeenVersionCode

/** What the What's new dialog says. The lock note comes first, because it is about something the user misses on Home. */
internal fun whatsNewText(config: Config, installedVersionCode: Int, notes: String?, lockNote: String): String =
    listOfNotNull(
        lockNote.takeIf { config.lockNoteDue },
        notes?.takeIf { hasNewNotes(config, installedVersionCode) },
    ).joinToString("\n\n")

/** The dialogs that open by themselves, each only once: the Play Store fee, then what's new after an update. */
@Composable
internal fun OneTimeHomeDialogs(config: Config, onAbout: () -> Unit) {
    val context = LocalContext.current
    val installed = remember { context.packageManager.getPackageInfo(context.packageName, 0) }
    val whatsNew = remember {
        runCatching { context.assets.open("whats_new.txt").bufferedReader().use { it.readText().trim() } }
            .getOrNull()?.takeIf { it.isNotEmpty() }
    }
    var dialogs by rememberSaveable {
        mutableStateOf(homeDialogs(config, installed.longVersionCode.toInt(), whatsNew != null))
    }
    val lockNote = stringResource(R.string.lock_note)
    // Saved, because opening the dialog marks both of its parts as seen.
    val whatsNewBody = rememberSaveable {
        whatsNewText(config, installed.longVersionCode.toInt(), whatsNew, lockNote)
    }
    when (dialogs.firstOrNull()) {
        HomeDialog.PLAY_FEE -> {
            LaunchedEffect(Unit) { SnapEngine.store.update { it.copy(playFeeAskSeen = true) } }
            PlayFeeDialog(onDismiss = { dialogs = dialogs.drop(1) })
        }
        HomeDialog.WHATS_NEW -> {
            LaunchedEffect(Unit) {
                SnapEngine.store.update {
                    it.copy(whatsNewSeenVersionCode = installed.longVersionCode.toInt(), lockNoteDue = false)
                }
            }
            WhatsNewDialog(
                versionName = installed.versionName.orEmpty(),
                notes = whatsNewBody,
                onDismiss = { dialogs = dialogs.drop(1) },
                onGetUpdates = {
                    dialogs = dialogs.drop(1)
                    onAbout()
                },
            )
        }
        null -> Unit
    }
}

@Composable
private fun WhatsNewDialog(versionName: String, notes: String, onDismiss: () -> Unit, onGetUpdates: () -> Unit) {
    SnapDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.whats_new_title, versionName),
        body = notes,
        confirm = DialogAction(stringResource(R.string.ok), onDismiss),
        dismiss = DialogAction(stringResource(R.string.updates_heading), onGetUpdates),
    )
}

@Composable
private fun PlayFeeDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val teaUrl = stringResource(R.string.buy_me_a_tea_url)
    val sponsorsUrl = stringResource(R.string.github_sponsors_url)
    fun open(url: String) {
        context.openSafely(Intent(Intent.ACTION_VIEW, url.toUri()))
        onDismiss()
    }
    // The one-off tea comes first, as the easiest yes for a one-time fee.
    SnapStackedDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.play_fee_title),
        body = stringResource(R.string.play_fee_body),
        actions = listOf(
            DialogAction(stringResource(R.string.buy_me_a_tea)) { open(teaUrl) },
            DialogAction(stringResource(R.string.github_sponsors)) { open(sponsorsUrl) },
        ),
        dismiss = DialogAction(stringResource(R.string.not_now), onDismiss),
    )
}
