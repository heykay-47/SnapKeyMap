package com.heykay.snapkeymap.ui

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.heykay.snapkeymap.R
import com.heykay.snapkeymap.SnapEngine
import com.heykay.snapkeymap.ThemeColors
import com.heykay.snapkeymap.ThemeMode

@Composable
fun ThemesScreen(onDone: () -> Unit) {
    val config by SnapEngine.store.config.collectAsStateWithLifecycle()
    val dark = resolveDark(config.theme)
    val selectedColors = shownThemeColors(config.themeColors, Build.VERSION.SDK_INT)
    SnapScaffold(title = stringResource(R.string.themes_title), onBack = onDone) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(padding)
                .padding(horizontal = 16.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SectionHeader(stringResource(R.string.theme_mode_heading))
            SettingsCard(Modifier.selectableGroup()) {
                ThemeMode.entries.forEachIndexed { index, mode ->
                    if (index > 0) HorizontalDivider()
                    ListItem(
                        modifier = Modifier.selectable(
                            selected = mode == config.theme,
                            role = Role.RadioButton,
                            onClick = { SnapEngine.store.update { it.copy(theme = mode) } },
                        ),
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text(stringResource(mode.label)) },
                        leadingContent = { Icon(mode.icon, contentDescription = null) },
                        trailingContent = { RadioButton(selected = mode == config.theme, onClick = null) },
                    )
                }
            }
            SectionHeader(stringResource(R.string.theme_colours_heading))
            SettingsCard(Modifier.selectableGroup()) {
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
                        headlineContent = { Text(stringResource(colors.label)) },
                        supportingContent = if (colors == ThemeColors.WALLPAPER) {
                            { Text(stringResource(R.string.theme_wallpaper_summary)) }
                        } else {
                            null
                        },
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
            SectionHeader(stringResource(R.string.theme_dark_heading))
            SettingsCard {
                ListItem(
                    modifier = Modifier.toggleable(
                        value = config.pureBlack,
                        enabled = dark,
                        role = Role.Switch,
                        onValueChange = { on -> SnapEngine.store.update { it.copy(pureBlack = on) } },
                    ),
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    headlineContent = { Text(stringResource(R.string.pure_black)) },
                    supportingContent = {
                        Text(stringResource(if (dark) R.string.pure_black_summary else R.string.pure_black_unavailable))
                    },
                    trailingContent = { Switch(checked = config.pureBlack, onCheckedChange = null, enabled = dark) },
                )
            }
        }
    }
}
