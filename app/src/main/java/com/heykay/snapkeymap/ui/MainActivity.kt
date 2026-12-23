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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import com.heykay.snapkeymap.AccessPrompts
import com.heykay.snapkeymap.Gesture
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
    var route by rememberSaveable { mutableStateOf(initialAppRoute(config.introSeen)) }
    var setupPage by rememberSaveable { mutableStateOf<String?>(null) }
    // Keeps each screen's saved state, such as Home's scroll and Help's open sections, while another screen shows.
    val screens = rememberSaveableStateHolder()
    val goHome = {
        // A picker and Log access open fresh each time, without the last search or message.
        if (route.startsWith("pick:") || route == "log-access") screens.removeState(route)
        route = "home"
    }
    if (route != "home" && route != "intro") BackHandler(onBack = goHome)

    val screen = if (route == "home" && !config.setupComplete) "setup" else route
    screens.SaveableStateProvider(screen) {
        when {
            route == "intro" -> {
                LaunchedEffect(Unit) {
                    SnapEngine.store.update { it.copy(introSeen = true) }
                }
                IntroScreen(onContinue = goHome)
            }
            route == "help" -> HelpScreen(onDone = goHome, onRunSetup = {
                setupPage = null
                screens.removeState("setup")
                SnapEngine.store.update {
                    it.copy(setupComplete = false, grantMethod = null, setupSkipped = emptySet())
                }
                goHome()
            })
            route == "about" -> AboutScreen(onDone = goHome, onLicenses = { route = "licenses" })
            route == "licenses" -> LicensesScreen(onDone = { route = "about" })
            route == "themes" -> ThemesScreen(onDone = goHome)
            route == "learn" -> LearnScreen(onDone = goHome)
            route == "log-access" -> LogAccessScreen(onDone = goHome)
            route.startsWith("pick:") -> ActionPickerScreen(
                gesture = Gesture.valueOf(route.removePrefix("pick:")),
                onDone = goHome,
            )
            !config.setupComplete -> SetupScreen(
                pageName = setupPage,
                onPageChange = { setupPage = it },
                onLearn = { route = "learn" },
                onPick = { route = "pick:${it.name}" },
                onFinish = goHome,
            )
            else -> HomeScreen(
                onPick = { route = "pick:${it.name}" },
                onLearn = { route = "learn" },
                onLogAccess = { route = "log-access" },
                onAbout = { route = "about" },
                onHelp = { route = "help" },
                onThemes = { route = "themes" },
            )
        }
    }
}
