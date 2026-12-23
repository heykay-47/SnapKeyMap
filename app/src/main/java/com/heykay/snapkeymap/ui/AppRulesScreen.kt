package com.heykay.snapkeymap.ui

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.heykay.snapkeymap.ActionPlace
import com.heykay.snapkeymap.AppRule
import com.heykay.snapkeymap.Gesture
import com.heykay.snapkeymap.R
import com.heykay.snapkeymap.SnapAccessibilityService
import com.heykay.snapkeymap.SnapAction
import com.heykay.snapkeymap.SnapEngine
import com.heykay.snapkeymap.Texts
import com.heykay.snapkeymap.actionAt
import com.heykay.snapkeymap.sameInEveryProfile
import com.heykay.snapkeymap.texts
import com.heykay.snapkeymap.withPaused
import com.heykay.snapkeymap.withoutAppRule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** An app that has an App rule or can get one. [name] is null when it isn't installed, [icon] also when it can't be opened. */
internal data class RuleApp(
    val packageName: String,
    val name: String?,
    val icon: ComponentName?,
    /** One app can have several icons, such as Phone and Contacts, and a search finds it by each name. */
    val iconNames: List<String> = emptyList(),
) {
    val shownName: String get() = name ?: packageName
}

/** The apps with these package names, by name, or null while they load. They are read again when the user returns. */
@Composable
internal fun rememberRuleApps(packageNames: Set<String>): List<RuleApp>? {
    val context = LocalContext.current
    val resumes by SnapEngine.uiResumes.collectAsStateWithLifecycle()
    val apps by produceState<List<RuleApp>?>(null, packageNames, resumes) {
        value = withContext(Dispatchers.IO) {
            packageNames.map { packageName ->
                RuleApp(
                    packageName,
                    context.appLabel(packageName),
                    runCatching { context.packageManager.getLaunchIntentForPackage(packageName)?.component }.getOrNull(),
                )
            }.sortedBy { it.shownName.lowercase() }
        }
    }
    return apps
}

private fun loadRuleApps(context: Context): List<RuleApp> =
    loadActivities(
        context.packageManager, Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), context.packageName,
    ).groupBy { it.packageName }.map { (packageName, icons) ->
        RuleApp(
            packageName, context.appLabel(packageName) ?: icons.first().label, icons.first().component,
            icons.map { it.label },
        )
    }.sortedBy { it.shownName.lowercase() }

/** What the rule changes, one entry per Gesture, or that the app is paused. */
internal fun AppRule.changes(texts: Texts, spoken: Boolean = false): List<String> = when (this) {
    AppRule.Pause -> listOf(texts.get(R.string.app_rule_paused))
    is AppRule.Use -> actionLines(actions, texts, spoken)
}

/** Such as "Press: Camera", one entry per Gesture in [actions]. */
internal fun actionLines(actions: Map<Gesture, SnapAction>, texts: Texts, spoken: Boolean = false): List<String> =
    Gesture.entries.mapNotNull { gesture ->
        actions[gesture]?.let { "${texts.get(gesture.title)}: ${if (spoken) it.spokenLabel(texts) else it.label(texts)}" }
    }

/** The apps with an App rule. */
@Composable
internal fun AppRulesScreen(onDone: () -> Unit, onAdd: () -> Unit, onOpen: (String) -> Unit) {
    val context = LocalContext.current
    val config by SnapEngine.store.config.collectAsStateWithLifecycle()
    val serviceOn by SnapAccessibilityService.running.collectAsStateWithLifecycle()
    val apps = rememberRuleApps(config.appRules.keys)
    var askRemoveAll by rememberSaveable { mutableStateOf(false) }

    SnapScaffold(title = stringResource(R.string.app_rules), onBack = onDone) { padding ->
        // No list until it is complete, because one that is still short would forget where the user had scrolled to.
        if (apps == null) Box(Modifier.padding(padding)) { Loading() }
        else LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = pagePadding(padding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "about") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.app_rules_about), style = MaterialTheme.typography.bodyMedium)
                    if (!serviceOn) NoteCard(
                        icon = Icons.Rounded.Info,
                        title = stringResource(R.string.app_rules_service_off),
                        body = stringResource(R.string.app_rules_service_off_body),
                    ) {
                        CardTextButton(stringResource(R.string.open_settings)) { context.openAccessibilitySettings() }
                    }
                }
            }
            // Above the apps, so a long list doesn't hide it.
            item(key = "add") {
                SettingsCard { SettingsRow(Icons.Rounded.Add, stringResource(R.string.app_rules_add), onClick = onAdd) }
            }
            if (config.appRules.isEmpty()) item(key = "empty") {
                Text(
                    stringResource(R.string.app_rules_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(apps.filter { it.packageName in config.appRules }, key = { "app:" + it.packageName }) { app ->
                SettingsCard {
                    RuleAppRow(app, config.appRules[app.packageName], stringResource(R.string.app_rule_open_label)) {
                        onOpen(app.packageName)
                    }
                }
            }
            if (config.appRules.size > 1) item(key = "remove-all") {
                CardTextButton(stringResource(R.string.app_rules_remove_all), Modifier.heightIn(min = 48.dp)) {
                    askRemoveAll = true
                }
            }
        }
    }
    if (askRemoveAll) SnapDialog(
        onDismissRequest = { askRemoveAll = false },
        title = stringResource(R.string.app_rules_remove_all_title),
        body = stringResource(R.string.app_rules_remove_all_body, config.appRules.size),
        confirm = DialogAction(stringResource(R.string.remove)) {
            askRemoveAll = false
            SnapEngine.store.update { it.copy(appRules = emptyMap()) }
        },
        dismiss = DialogAction(stringResource(R.string.cancel)) { askRemoveAll = false },
    )
}

/** Every app the user can open. An app that already has a rule shows it, so coming back here confirms what was set. */
@Composable
internal fun AddAppRuleScreen(onDone: () -> Unit, onOpen: (String) -> Unit) {
    val config by SnapEngine.store.config.collectAsStateWithLifecycle()
    AppListScreen(stringResource(R.string.app_rules_add), onDone) { app ->
        val rule = config.appRules[app.packageName]
        val label = if (rule == null) R.string.app_rule_add_label else R.string.app_rule_open_label
        RuleAppRow(app, rule, stringResource(label)) { onOpen(app.packageName) }
    }
}

/** Every app the user can open, with a search. [first] is a choice above the apps, hidden during a search. */
@Composable
internal fun AppListScreen(
    title: String,
    onDone: () -> Unit,
    first: (@Composable () -> Unit)? = null,
    row: @Composable (RuleApp) -> Unit,
) {
    val context = LocalContext.current
    var query by rememberSaveable { mutableStateOf("") }
    // Read again when the user returns. The old list stays until then, and with it the scroll position.
    val resumes by SnapEngine.uiResumes.collectAsStateWithLifecycle()
    val apps by produceState<List<RuleApp>?>(null, resumes) {
        value = withContext(Dispatchers.IO) { loadRuleApps(context) }
    }
    val search = query.trim()

    SnapScaffold(title = title, onBack = onDone) { padding ->
        val found = apps?.filter { app -> (app.iconNames + app.shownName).any { it.contains(search, ignoreCase = true) } }
        if (found == null) Box(Modifier.padding(padding)) { Loading() }
        else LazyColumn(
            modifier = Modifier.fillMaxSize().consumeWindowInsets(padding).imePadding(),
            contentPadding = padding,
        ) {
            item(key = "search") {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(R.string.app_rules_search)) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
            if (first != null && search.isEmpty()) item(key = "first") { first() }
            if (found.isEmpty()) item(key = "none") {
                Text(stringResource(R.string.app_rules_none_found), Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            }
            items(found, key = { "app:" + it.packageName }) { app -> row(app) }
        }
    }
}

/** What is different in one app. Until something is, the app has no rule. */
@Composable
internal fun AppRuleScreen(packageName: String, onPick: (Gesture) -> Unit, onDone: () -> Unit) {
    val config by SnapEngine.store.config.collectAsStateWithLifecycle()
    val rule = config.appRules[packageName]
    val paused = rule == AppRule.Pause
    val app = rememberRuleApps(setOf(packageName))?.single()
    var askPause by rememberSaveable { mutableStateOf(false) }
    var askRemove by rememberSaveable { mutableStateOf(false) }
    val setPaused = { on: Boolean -> SnapEngine.store.update { it.withPaused(packageName, on) } }
    val remove = {
        SnapEngine.store.update { it.withoutAppRule(packageName) }
        onDone()
    }

    SnapScaffold(title = stringResource(R.string.app_rule), onBack = onDone) { padding ->
        if (app == null) Box(Modifier.padding(padding)) { Loading() }
        else Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(pagePadding(padding)),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Here and not in the title bar, which would cut off a long name.
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(bottom = 8.dp),
            ) {
                RuleAppIcon(app)
                Text(
                    app.shownName,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
            }
            if (app.name == null) Text(
                stringResource(R.string.app_rule_not_installed), style = MaterialTheme.typography.bodyMedium,
            )
            SettingsCard {
                ListItem(
                    modifier = Modifier.toggleable(value = paused, role = Role.Switch) { on ->
                        if (on && rule is AppRule.Use) askPause = true else setPaused(on)
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    headlineContent = { Text(stringResource(R.string.app_rule_pause)) },
                    supportingContent = { Text(stringResource(R.string.app_rule_pause_summary)) },
                    trailingContent = { Switch(checked = paused, onCheckedChange = null) },
                )
            }
            if (!paused) {
                SectionHeader(stringResource(R.string.app_rule_actions))
                if (rule == null) Text(
                    stringResource(R.string.app_rule_none),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SettingsCard {
                    Gesture.entries.forEachIndexed { index, gesture ->
                        if (index > 0) HorizontalDivider()
                        val own = config.actionAt(gesture, ActionPlace.App(packageName))
                        GestureRow(
                            gesture = gesture,
                            action = own ?: config.sameInEveryProfile(gesture),
                            available = config.canDetect(gesture),
                            lockScreenAction = null,
                            screenOffAction = null,
                            onClick = { onPick(gesture) },
                            sameAsNormal = own == null,
                            clickLabel = stringResource(R.string.app_rule_change_label, app.shownName),
                        )
                    }
                }
            }
            if (rule != null) CardTextButton(stringResource(R.string.app_rule_remove), Modifier.heightIn(min = 48.dp)) {
                if (rule is AppRule.Use) askRemove = true else remove()
            }
        }
    }
    if (app != null && rule is AppRule.Use) {
        if (askPause) LostActionsDialog(
            app, rule, stringResource(R.string.app_rule_pause_title), stringResource(R.string.pause),
            onConfirm = {
                askPause = false
                setPaused(true)
            },
            onDismiss = { askPause = false },
        )
        if (askRemove) LostActionsDialog(
            app, rule, stringResource(R.string.app_rule_remove_title), stringResource(R.string.remove),
            onConfirm = {
                askRemove = false
                remove()
            },
            onDismiss = { askRemove = false },
        )
    }
}

/** Asks before a change that deletes the Actions of [rule], and lists them. */
@Composable
private fun LostActionsDialog(
    app: RuleApp, rule: AppRule.Use, title: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit,
) {
    val texts = LocalContext.current.texts
    val spoken = rule.changes(texts, spoken = true)
    SnapDialog(
        onDismissRequest = onDismiss,
        title = title,
        body = stringResource(R.string.app_rule_lost_actions, app.shownName),
        confirm = DialogAction(confirm, onConfirm),
        dismiss = DialogAction(stringResource(R.string.cancel), onDismiss),
    ) {
        rule.changes(texts).forEachIndexed { index, change ->
            Text(change, modifier = Modifier.semantics { contentDescription = spoken[index] })
        }
    }
}

/** [clickLabel] is what TalkBack says a tap does. */
@Composable
internal fun RuleAppRow(app: RuleApp, rule: AppRule?, clickLabel: String, onClick: () -> Unit) {
    val texts = LocalContext.current.texts
    val missing = if (app.name == null) listOf(stringResource(R.string.app_not_installed)) else emptyList()
    val summary = missing + rule?.changes(texts).orEmpty()
    val spokenSummary = (missing + rule?.changes(texts, spoken = true).orEmpty()).joinToString(". ")
    ListItem(
        modifier = Modifier.clickable(onClickLabel = clickLabel, role = Role.Button, onClick = onClick),
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        leadingContent = { RuleAppIcon(app) },
        headlineContent = { Text(app.shownName, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        supportingContent = if (summary.isEmpty()) null else {
            {
                Text(
                    summary.joinToString(" · "),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { contentDescription = spokenSummary },
                )
            }
        },
        trailingContent = { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null) },
    )
}

@Composable
private fun RuleAppIcon(app: RuleApp) {
    if (app.icon != null) AppIcon(app.icon)
    else Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Apps, contentDescription = null) }
}

@Composable
internal fun pagePadding(padding: PaddingValues): PaddingValues {
    val layoutDirection = LocalLayoutDirection.current
    return PaddingValues(
        start = padding.calculateStartPadding(layoutDirection) + 16.dp,
        top = padding.calculateTopPadding() + 16.dp,
        end = padding.calculateEndPadding(layoutDirection) + 16.dp,
        bottom = padding.calculateBottomPadding() + 16.dp,
    )
}
