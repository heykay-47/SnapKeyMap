package com.heykay.snapkeymap.ui

import android.app.UiModeManager
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import com.heykay.snapkeymap.AccessPrompts
import com.heykay.snapkeymap.ActionPlace
import com.heykay.snapkeymap.SnapEngine
import com.heykay.snapkeymap.ThemeMode

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val theme = SnapEngine.store.config.value.theme
        val systemDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        applyWindowTheme(theme, isDark(theme, systemDark))
        setContent {
            val config by SnapEngine.store.config.collectAsStateWithLifecycle()
            val dark = resolveDark(config.theme)
            LaunchedEffect(config.theme, dark) { applyWindowTheme(config.theme, dark) }
            SnapTheme(config) { SnapKeyMapApp() }
        }
    }

    // onCreate calls this before the first frame, so a cold start never shows the phone's theme instead of the app's.
    private fun applyWindowTheme(theme: ThemeMode, dark: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // The system draws the starting window before the app runs, so it needs the app's night mode.
            getSystemService(UiModeManager::class.java).setApplicationNightMode(theme.appNightMode)
        }
        window.setBackgroundDrawable(ColorDrawable(if (dark) Color.BLACK else Color.WHITE))
        val bars = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
    }

    override fun onStart() {
        super.onStart()
        AccessPrompts.onAppOpened(this)
    }

    override fun onResume() {
        super.onResume()
        SnapEngine.onUiResumed()
    }

    override fun onStop() {
        SnapEngine.onUiStopped()
        super.onStop()
    }
}

@Composable
private fun SnapKeyMapApp() {
    val config by SnapEngine.store.config.collectAsStateWithLifecycle()
    val teachRequested by ShortcutActivity.teachRequested.collectAsStateWithLifecycle()
    val pageRequested by ShortcutActivity.pageRequested.collectAsStateWithLifecycle()
    var pages by rememberSaveable {
        val start = listOf(initialAppRoute(config.introSeen))
        val first = pageRequested?.let(start::showing) ?: start
        mutableStateOf(if (teachRequested) first.teaching() else first)
    }
    LaunchedEffect(teachRequested) {
        if (teachRequested) {
            pages = pages.teaching()
            ShortcutActivity.teachRequested.value = false
        }
    }
    val route = pages.last()
    val picked = pickedIn(route)
    val ruleApp = appRuleIn(route)
    val profile = profileIn(route)
    var setupPage by rememberSaveable { mutableStateOf<String?>(null) }
    // Keeps each screen's saved state, such as Home's scroll and Help's open sections, while another screen shows.
    val screens = rememberSaveableStateHolder()
    // A new number opens Home fresh even if it already shows. Saved, so a rotation keeps Home's scroll.
    var homeOpened by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(pageRequested) {
        pageRequested?.let { request ->
            val next = pages.showing(request)
            // They open fresh, so Home shows its Profile card and no old dialog is in the way.
            (pages + next).filter { it != route || it !in next }.forEach(screens::removeState)
            pages = next
            if (request == PageRequest.HOME) homeOpened++
            ShortcutActivity.pageRequested.value = null
        }
    }
    val open = { page: String -> pages = pages.opened(from = route, page = page) }
    val close = {
        // These open fresh each time, without the last search, message or dialog.
        if (picked != null || ruleApp != null || profile != null || route == "add-app-rule" || route == "log-access") {
            screens.removeState(route)
        }
        pages = pages.closed(route)
    }
    if (pages.size > 1) BackHandler(onBack = close)

    val screen = if (route == "home" && !config.setupComplete) "setup" else route
    screens.SaveableStateProvider(screen) {
        when {
            route == "intro" -> {
                LaunchedEffect(Unit) {
                    SnapEngine.store.update { it.copy(introSeen = true) }
                }
                IntroScreen(onContinue = { pages = listOf("home") })
            }
            route == "help" -> HelpScreen(onDone = close, onPressHistory = { open("press-history") }, onRunSetup = {
                setupPage = null
                screens.removeState("setup")
                SnapEngine.store.update {
                    it.copy(setupComplete = false, grantMethod = null, setupSkipped = emptySet())
                }
                pages = listOf("home")
            })
            route == "press-history" -> PressHistoryScreen(onDone = close)
            route == "settings" -> SettingsScreen(
                onDone = close,
                onLearn = { open("learn") },
                onProfiles = { open("profiles") },
                onAppRules = { open("app-rules") },
                onLogAccess = { open("log-access") },
                onThemes = { open("themes") },
                onAbout = { open("about") },
            )
            route == "profiles" -> ProfilesScreen(
                onDone = close,
                onOpen = { open(profileRoute(it)) },
                onSchedule = { open("profile-schedule") },
            )
            route == "profile-schedule" -> ScheduleScreen(onDone = close)
            profile != null -> ProfileScreen(
                id = profile,
                onPick = { open(pickRoute(it, ActionPlace.InProfile(profile))) },
                onDone = close,
            )
            route == "app-rules" -> AppRulesScreen(
                onDone = close,
                onAdd = { open("add-app-rule") },
                onOpen = { open(appRuleRoute(it)) },
            )
            route == "add-app-rule" -> AddAppRuleScreen(onDone = close, onOpen = { open(appRuleRoute(it)) })
            ruleApp != null -> AppRuleScreen(
                packageName = ruleApp,
                onPick = { open(pickRoute(it, ActionPlace.App(ruleApp))) },
                onDone = close,
            )
            route == "about" -> AboutScreen(onDone = close, onLicenses = { open("licenses") })
            route == "licenses" -> LicensesScreen(onDone = close)
            route == "themes" -> ThemesScreen(onDone = close)
            route == "learn" -> LearnScreen(onDone = close)
            route == "log-access" -> LogAccessScreen(onDone = close)
            picked != null -> ActionPickerScreen(
                gesture = picked.first,
                place = picked.second,
                onPickLockScreen = { open(pickRoute(picked.first, ActionPlace.LockScreen)) },
                onDone = close,
            )
            !config.setupComplete -> SetupScreen(
                pageName = setupPage,
                onPageChange = { setupPage = it },
                onLearn = { open("learn") },
                onPick = { open(pickRoute(it, ActionPlace.InProfile(config.activeProfileId))) },
            )
            else -> key(homeOpened) {
                HomeScreen(
                    onPick = { open(pickRoute(it, ActionPlace.InProfile(config.activeProfileId))) },
                    onProfiles = { open("profiles") },
                    onProfile = { open(profileRoute(it)) },
                    onSchedule = { open("profile-schedule") },
                    onLearn = { open("learn") },
                    onLogAccess = { open("log-access") },
                    onSettings = { open("settings") },
                    onHelp = { open("help") },
                    onAbout = { open("about") },
                )
            }
        }
    }
}
