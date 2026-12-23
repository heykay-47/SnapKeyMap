package com.heykay.snapkeymap.ui

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.heykay.snapkeymap.R
import com.heykay.snapkeymap.SnapEngine

@Composable
fun HelpScreen(onDone: () -> Unit, onRunSetup: () -> Unit, onPressHistory: () -> Unit) {
    val context = LocalContext.current
    val config by SnapEngine.store.config.collectAsStateWithLifecycle()
    val precise by SnapEngine.preciseDetection.collectAsStateWithLifecycle()
    val repoUrl = stringResource(R.string.repository_url)
    val websiteUrl = stringResource(R.string.website_help_url)
    val telegramUrl = stringResource(R.string.telegram_group_url)
    fun open(url: String) = context.openSafely(Intent(Intent.ACTION_VIEW, url.toUri()))

    SnapScaffold(title = stringResource(R.string.help_title), onBack = onDone) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(padding)
                .padding(horizontal = 16.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SectionHeader(stringResource(R.string.help_getting_started))
            NoteCard(
                icon = Icons.Rounded.RestartAlt,
                title = stringResource(R.string.run_setup_title),
                body = stringResource(R.string.run_setup_body),
                container = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Button(onClick = onRunSetup) { Text(stringResource(R.string.run_setup)) }
            }
            SettingsCard {
                HelpItem(
                    title = stringResource(R.string.help_setup_title),
                    summary = stringResource(R.string.help_setup_summary),
                    body = stringResource(R.string.help_setup_body),
                )
            }

            SectionHeader(stringResource(R.string.help_troubleshooting))
            SettingsCard {
                SettingsRow(
                    Icons.Rounded.History,
                    stringResource(R.string.press_history),
                    stringResource(R.string.press_history_summary),
                    onClick = onPressHistory,
                )
            }
            SettingsCard {
                HelpItem(stringResource(R.string.help_paused_title), stringResource(R.string.help_paused_body))
                HorizontalDivider()
                HelpItem(stringResource(R.string.help_not_detected_title), stringResource(R.string.help_not_detected_body))
                HorizontalDivider()
                HelpItem(stringResource(R.string.help_two_singles_title), stringResource(R.string.help_two_singles_body))
                HorizontalDivider()
                HelpItem(stringResource(R.string.help_app_rule_title), stringResource(R.string.help_app_rule_body))
                HorizontalDivider()
                HelpItem(stringResource(R.string.help_profile_title), stringResource(R.string.help_profile_body))
                HorizontalDivider()
                HelpItem(stringResource(R.string.help_closing_title), stringResource(R.string.help_closing_body))
                HorizontalDivider()
                HelpItem(
                    stringResource(R.string.help_grant_title),
                    stringResource(R.string.help_grant_body) + "\n\n" + stringResource(R.string.help_grant_refused),
                )
            }

            SectionHeader(stringResource(R.string.help_questions))
            SettingsCard {
                HelpItem(
                    title = stringResource(R.string.help_silent_title),
                    summary = stringResource(R.string.help_silent_summary),
                    body = stringResource(R.string.silent_dnd_explanation),
                )
                HorizontalDivider()
                HelpItem(
                    title = stringResource(R.string.help_safe_title),
                    summary = stringResource(R.string.help_safe_summary),
                    body = stringResource(R.string.help_safe_body),
                ) {
                    CardTextButton(stringResource(R.string.view_repository)) { open(repoUrl) }
                }
            }
            Button(onClick = { open(websiteUrl) }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.help_website))
            }

            SectionHeader(stringResource(R.string.help_contact))
            NoteCard(
                icon = Icons.Rounded.Forum,
                title = stringResource(R.string.telegram_group),
                body = stringResource(R.string.telegram_body),
            ) {
                CardTextButton(stringResource(R.string.telegram_join)) { open(telegramUrl) }
            }
            NoteCard(
                icon = Icons.Rounded.BugReport,
                title = stringResource(R.string.report_bug),
                body = stringResource(R.string.report_bug_body),
            ) {
                CardTextButton(stringResource(R.string.open_bug_form)) { context.openBugForm(config, precise) }
            }
        }
    }
}

/** A row that opens its answer below itself. */
@Composable
private fun HelpItem(
    title: String,
    body: String,
    summary: String? = null,
    action: (@Composable () -> Unit)? = null,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val state = stringResource(if (expanded) R.string.help_expanded else R.string.help_collapsed)
    ListItem(
        modifier = Modifier.clickable(role = Role.Button) { expanded = !expanded }.semantics { stateDescription = state },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        headlineContent = { Text(title) },
        supportingContent = if (summary != null && !expanded) { { Text(summary) } } else null,
        trailingContent = {
            Icon(if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, contentDescription = null)
        },
    )
    if (expanded) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
            Text(body, style = MaterialTheme.typography.bodyMedium)
            action?.invoke()
        }
    }
}
