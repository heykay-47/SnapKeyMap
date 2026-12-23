package com.heykay.snapkeymap.ui

import android.content.Context
import android.text.format.DateFormat
import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.heykay.snapkeymap.ActionResult
import com.heykay.snapkeymap.PRESS_HISTORY_SIZE
import com.heykay.snapkeymap.Press
import com.heykay.snapkeymap.PressOutcome
import com.heykay.snapkeymap.R
import com.heykay.snapkeymap.SnapEngine
import com.heykay.snapkeymap.lines
import com.heykay.snapkeymap.newestFirst
import com.heykay.snapkeymap.texts
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PressHistoryScreen(onDone: () -> Unit) {
    val presses by SnapEngine.presses.collectAsStateWithLifecycle()
    val listeningSince by SnapEngine.listeningSince.collectAsStateWithLifecycle()
    val shown = remember(presses) { presses.newestFirst() }
    val layoutDirection = LocalLayoutDirection.current

    SnapScaffold(title = stringResource(R.string.press_history), onBack = onDone) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = padding.calculateStartPadding(layoutDirection) + 16.dp,
                top = padding.calculateTopPadding() + 16.dp,
                end = padding.calculateEndPadding(layoutDirection) + 16.dp,
                bottom = padding.calculateBottomPadding() + 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // The keyed first item keeps the list at the top, so a press made on this page shows up at once.
            item(key = "about") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        pluralStringResource(R.plurals.press_history_about, PRESS_HISTORY_SIZE, PRESS_HISTORY_SIZE),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        stringResource(R.string.press_history_left_out),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (listeningSince == null) NoteCard(
                        icon = Icons.Rounded.Info,
                        title = stringResource(R.string.press_history_not_listening),
                        body = stringResource(R.string.press_history_not_listening_body),
                    )
                    if (shown.isNotEmpty()) CardTextButton(
                        stringResource(R.string.press_history_clear),
                        Modifier.heightIn(min = 48.dp),
                        onClick = SnapEngine::clearPressHistory,
                    )
                }
            }
            if (shown.isEmpty()) item(key = "empty") {
                NoteCard(
                    icon = Icons.Rounded.TouchApp,
                    title = stringResource(R.string.press_history_empty),
                    body = stringResource(R.string.press_history_empty_body),
                )
            }
            items(shown, key = { it.id }) { press -> SettingsCard { PressRow(press) } }
        }
    }
}

@Composable
private fun PressRow(press: Press) {
    val context = LocalContext.current
    val title = stringResource(press.gesture?.title ?: R.string.press_not_a_gesture)
    val time = pressTime(context, pressClockTime(press.atMs, System.currentTimeMillis(), SnapEngine.now()))
    val lines = remember(press.outcome, context) { press.outcome.lines(context.texts) { context.appLabel(it) } }
    val spokenLines = remember(press.outcome, context) {
        press.outcome.lines(context.texts, spoken = true) { context.appLabel(it) }
    }
    val spoken = (listOf(title, time) + spokenLines).joinToString(". ")
    ListItem(
        modifier = Modifier.clearAndSetSemantics { contentDescription = spoken },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        leadingContent = { Icon(outcomeIcon(press.outcome), contentDescription = null) },
        overlineContent = { Text(time) },
        headlineContent = { Text(title) },
        supportingContent = {
            Column {
                lines.forEachIndexed { index, line ->
                    Text(line, color = if (index == 0) MaterialTheme.colorScheme.onSurface else Color.Unspecified)
                }
            }
        },
    )
}

private fun outcomeIcon(outcome: PressOutcome): ImageVector =
    if (outcome is PressOutcome.Ran && outcome.result !is ActionResult.NotRun) actionIcon(outcome.action)
    else Icons.Rounded.Block

/** With seconds, to tell quick presses apart, and with the date when it wasn't today. */
private fun pressTime(context: Context, wallMs: Long): String {
    val time = if (DateFormat.is24HourFormat(context)) "Hms" else "hms"
    val skeleton = if (DateUtils.isToday(wallMs)) time else "MMMd$time"
    val locale = Locale.getDefault()
    return SimpleDateFormat(DateFormat.getBestDateTimePattern(locale, skeleton), locale).format(Date(wallMs))
}

/** The app's name, or null if it isn't installed. */
internal fun Context.appLabel(packageName: String): String? = runCatching {
    packageManager.getApplicationLabel(packageManager.getApplicationInfo(packageName, 0)).toString()
}.getOrNull()?.ifBlank { packageName }
