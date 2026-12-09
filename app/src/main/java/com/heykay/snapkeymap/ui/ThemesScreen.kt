package com.heykay.snapkeymap.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.heykay.snapkeymap.SnapEngine
import com.heykay.snapkeymap.ThemeColors
import com.heykay.snapkeymap.ThemeMode

@Composable
fun ThemesScreen(onDone: () -> Unit) {
    val config by SnapEngine.store.config.collectAsStateWithLifecycle()
    val dark = resolveDark(config.theme)
    val selectedColors = config.themeColors.takeIf { it in availableThemeColors } ?: ThemeColors.BLUE
    SnapScaffold(title = "Themes", onBack = onDone) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(padding)
                .padding(horizontal = 16.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SectionHeader("Mode")
            ThemeCard {
                ThemeMode.entries.forEachIndexed { index, mode ->
                    if (index > 0) HorizontalDivider()
                    ListItem(
                        modifier = Modifier.selectable(
                            selected = mode == config.theme,
                            role = Role.RadioButton,
                            onClick = { SnapEngine.store.update { it.copy(theme = mode) } },
                        ),
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text(mode.label) },
                        leadingContent = { Icon(mode.icon, contentDescription = null) },
                        trailingContent = { RadioButton(selected = mode == config.theme, onClick = null) },
                    )
                }
            }
            SectionHeader("Colours")
            ThemeCard {
                availableThemeColors.forEachIndexed { index, colors ->
                    if (index > 0) HorizontalDivider()
                    val scheme = themeColorScheme(colors, dark, config.pureBlack)
                    ListItem(
                        modifier = Modifier.selectable(
                            selected = colors == selectedColors,
                            role = Role.RadioButton,
                            onClick = { SnapEngine.store.update { it.copy(themeColors = colors) } },
                        ),
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text(colors.label) },
                        leadingContent = {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                listOf(scheme.primary, scheme.secondaryContainer, scheme.surface).forEach {
                                    Box(
                                        Modifier.size(24.dp).border(1.dp, scheme.outlineVariant, CircleShape)
                                            .padding(1.dp).background(it, CircleShape),
                                    )
                                }
                            }
                        },
                        trailingContent = { RadioButton(selected = colors == selectedColors, onClick = null) },
                    )
                }
            }
            SectionHeader("Dark mode")
            ThemeCard {
                ListItem(
                    modifier = Modifier.toggleable(
                        value = config.pureBlack,
                        enabled = dark,
                        role = Role.Switch,
                        onValueChange = { on -> SnapEngine.store.update { it.copy(pureBlack = on) } },
                    ),
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    headlineContent = { Text("Pure black (AMOLED)") },
                    supportingContent = {
                        Text(if (dark) "Black background in dark mode." else "Only applies in dark mode.")
                    },
                    trailingContent = { Switch(checked = config.pureBlack, onCheckedChange = null, enabled = dark) },
                )
            }
        }
    }
}

@Composable
private fun ThemeCard(content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.selectableGroup()) { content() }
    }
}
