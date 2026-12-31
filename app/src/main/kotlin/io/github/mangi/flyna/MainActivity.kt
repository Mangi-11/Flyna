package io.github.mangi.flyna

import android.app.UiModeManager
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import io.github.mangi.flyna.ui.navigation.FlynaNavigation
import io.github.mangi.flyna.ui.theme.FlynaTheme
import io.github.mangi.flyna.ui.theme.ThemeColorMode
import io.github.mangi.flyna.ui.theme.ThemeConfig
import io.github.mangi.flyna.viewmodel.BackupOutcome
import io.github.mangi.flyna.viewmodel.FlynaViewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val viewModel: FlynaViewModel by viewModels {
        FlynaViewModel.factory((application as FlynaApplication).container)
    }

    private lateinit var exportBackupLauncher: ActivityResultLauncher<String>
    private lateinit var importBackupLauncher: ActivityResultLauncher<Array<String>>
    private var latestThemeConfig: ThemeConfig? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        exportBackupLauncher = registerForActivityResult(
            ActivityResultContracts.CreateDocument("application/json"),
        ) { uri ->
            if (uri != null) viewModel.exportBackup(uri)
        }
        importBackupLauncher = registerForActivityResult(
            ActivityResultContracts.OpenDocument(),
        ) { uri ->
            if (uri != null) viewModel.importBackup(uri)
        }

        val initialTheme = viewModel.themeConfig.value
        syncNightMode(initialTheme)
        updateEdgeToEdge(initialTheme)

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.frameworkState.collect { framework ->
                        if (framework.canChangeSettings &&
                            viewModel.sidebarCatalog.value.status == io.github.mangi.flyna.apps.SidebarCatalogStatus.Idle
                        ) {
                            viewModel.refreshSidebarCatalog(force = false)
                        }
                    }
                }
                launch {
                    viewModel.themeConfig.collect { config ->
                        syncNightMode(config)
                        updateEdgeToEdge(config)
                    }
                }
                launch {
                    viewModel.backupEvents.collect { outcome ->
                        val messageRes = when (outcome) {
                            BackupOutcome.ExportedAll -> R.string.backup_exported_all
                            BackupOutcome.ExportedAppearanceOnly -> R.string.backup_exported_appearance
                            BackupOutcome.ExportFailed -> R.string.backup_export_failed
                            BackupOutcome.ImportedAll -> R.string.backup_imported_all
                            BackupOutcome.ImportedAppearanceOnly -> R.string.backup_imported_appearance_only
                            BackupOutcome.ImportInvalid -> R.string.backup_import_invalid
                            BackupOutcome.ImportFailed -> R.string.backup_import_failed
                        }
                        Toast.makeText(this@MainActivity, messageRes, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }

        setContent {
            val state = viewModel.frameworkState.collectAsStateWithLifecycle().value
            val themeConfig = viewModel.themeConfig.collectAsStateWithLifecycle().value
            val navRailExpanded = viewModel.navRailExpanded.collectAsStateWithLifecycle().value
            val apps = viewModel.apps.collectAsStateWithLifecycle().value
            val sidebarCatalog = viewModel.sidebarCatalog.collectAsStateWithLifecycle().value

            FlynaTheme(themeConfig = themeConfig) {
                FlynaNavigation(
                    state = state,
                    themeConfig = themeConfig,
                    navRailExpanded = navRailExpanded,
                    apps = apps,
                    sidebarCatalog = sidebarCatalog,
                    onNavRailExpandedChange = viewModel::setNavRailExpanded,
                    onThemeConfigChange = viewModel::updateThemeConfig,
                    onRefreshCatalog = { force -> viewModel.refreshSidebarCatalog(force) },
                    onCancelCatalog = viewModel::cancelSidebarCatalog,
                    onModuleEnabledChange = viewModel::setModuleEnabled,
                    onCornerSidesChange = viewModel::setCornerSides,
                    onCornerArcLengthChange = viewModel::setCornerArcLengthDp,
                    onCornerArcWidthChange = viewModel::setCornerArcWidthDp,
                    onOutsideTapCloseModeChange = viewModel::setOutsideTapCloseMode,
                    onHandleSwipeUpToMiniEnabledChange = viewModel::setHandleSwipeUpToMiniEnabled,
                    onKeepDockedResumedChange = viewModel::setKeepDockedResumed,
                    onKeepDockedWhenLockedChange = viewModel::setKeepDockedWhenLocked,
                    onPauseInLandscapeChange = viewModel::setPauseInLandscape,
                    onPauseInGameModeChange = viewModel::setPauseInGameMode,
                    onRequestScopes = viewModel::requestMissingScopes,
                    onPinnedTargetsChange = viewModel::setPinnedTargets,
                    onExportBackup = {
                        val date = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)
                        exportBackupLauncher.launch("flyna-backup-$date.json")
                    },
                    onImportBackup = {
                        importBackupLauncher.launch(arrayOf("*/*"))
                    },
                )
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) latestThemeConfig?.let(::updateEdgeToEdge)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        latestThemeConfig?.let(::updateEdgeToEdge)
    }

    private fun syncNightMode(config: ThemeConfig) {
        val manager = getSystemService(UiModeManager::class.java) ?: return
        val mode = when (config.colorMode) {
            ThemeColorMode.System -> UiModeManager.MODE_NIGHT_AUTO
            ThemeColorMode.Light -> UiModeManager.MODE_NIGHT_NO
            ThemeColorMode.Dark -> UiModeManager.MODE_NIGHT_YES
        }
        if (manager.nightMode != mode) {
            manager.setApplicationNightMode(mode)
        }
    }

    private fun updateEdgeToEdge(config: ThemeConfig) {
        latestThemeConfig = config
        val systemDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val isDark = config.resolveIsDark(systemDark)
        val systemBarStyle = when (config.colorMode) {
            ThemeColorMode.Light -> SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
            ThemeColorMode.Dark -> SystemBarStyle.dark(Color.TRANSPARENT)
            ThemeColorMode.System -> SystemBarStyle.auto(
                lightScrim = Color.TRANSPARENT,
                darkScrim = Color.TRANSPARENT,
            )
        }
        enableEdgeToEdge(
            statusBarStyle = systemBarStyle,
            navigationBarStyle = systemBarStyle,
        )
        window.isNavigationBarContrastEnforced = false
        enforceSystemBarsAppearance(isDark)
        window.decorView.post {
            enforceSystemBarsAppearance(isDark)
        }
    }

    private fun enforceSystemBarsAppearance(isDark: Boolean) {
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = !isDark
            isAppearanceLightNavigationBars = !isDark
        }
    }
}
