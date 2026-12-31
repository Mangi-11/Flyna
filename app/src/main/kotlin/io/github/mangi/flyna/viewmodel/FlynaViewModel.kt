package io.github.mangi.flyna.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import io.github.mangi.flyna.apps.SelectableEntry
import io.github.mangi.flyna.apps.SidebarCatalogState
import io.github.mangi.flyna.config.OutsideTapCloseMode
import io.github.mangi.flyna.config.PinnedTarget
import io.github.mangi.flyna.data.SettingsBackupCodec
import io.github.mangi.flyna.di.AppContainer
import io.github.mangi.flyna.framework.FrameworkConnectionState
import io.github.mangi.flyna.framework.FrameworkConnectionStatus
import io.github.mangi.flyna.ui.theme.ThemeConfig
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

internal enum class BackupOutcome {
    ExportedAll,
    ExportedAppearanceOnly,
    ExportFailed,
    ImportedAll,
    ImportedAppearanceOnly,
    ImportInvalid,
    ImportFailed,
}

internal class FlynaViewModel(private val container: AppContainer) : ViewModel() {
    private val appContext: Context = container.applicationContext
    private val frameworkRepository = container.frameworkConnectionRepository
    private val appRepository = container.launcherAppRepository
    private val sidebarRepository = container.sidebarEntryRepository
    private val appearancePreferences = container.appearancePreferences

    val frameworkState: StateFlow<FrameworkConnectionState> = frameworkRepository.state
    val themeConfig: StateFlow<ThemeConfig> = appearancePreferences.themeConfig
    val navRailExpanded: StateFlow<Boolean> = appearancePreferences.navRailExpanded
    val apps: StateFlow<List<SelectableEntry>> = appRepository.apps
    val sidebarCatalog: StateFlow<SidebarCatalogState> = sidebarRepository.state

    private val mutableBackupEvents = MutableSharedFlow<BackupOutcome>(extraBufferCapacity = 1)
    val backupEvents: SharedFlow<BackupOutcome> = mutableBackupEvents.asSharedFlow()

    fun setModuleEnabled(enabled: Boolean) = frameworkRepository.setModuleEnabled(enabled)

    fun setCornerSides(leftEnabled: Boolean, rightEnabled: Boolean) =
        frameworkRepository.setCornerSides(leftEnabled, rightEnabled)

    fun setCornerArcLengthDp(lengthDp: Int) = frameworkRepository.setCornerArcLengthDp(lengthDp)

    fun setCornerArcWidthDp(widthDp: Int) = frameworkRepository.setCornerArcWidthDp(widthDp)

    fun setOutsideTapCloseMode(mode: OutsideTapCloseMode) =
        frameworkRepository.setOutsideTapCloseMode(mode)

    fun setHandleSwipeUpToMiniEnabled(enabled: Boolean) =
        frameworkRepository.setHandleSwipeUpToMiniEnabled(enabled)

    fun setKeepDockedResumed(enabled: Boolean) =
        frameworkRepository.setKeepDockedResumed(enabled)

    fun setKeepDockedWhenLocked(enabled: Boolean) =
        frameworkRepository.setKeepDockedWhenLocked(enabled)

    fun setPauseInLandscape(enabled: Boolean) = frameworkRepository.setPauseInLandscape(enabled)

    fun setPauseInGameMode(enabled: Boolean) = frameworkRepository.setPauseInGameMode(enabled)

    fun setPinnedTargets(targets: List<PinnedTarget>) = frameworkRepository.setPinnedTargets(targets)

    fun requestMissingScopes() = frameworkRepository.requestMissingScopes()

    fun refreshSidebarCatalog(force: Boolean = true) = sidebarRepository.refresh(force = force)

    fun cancelSidebarCatalog() = sidebarRepository.cancel()

    fun updateThemeConfig(config: ThemeConfig) = appearancePreferences.updateThemeConfig(config)

    fun setNavRailExpanded(expanded: Boolean) = appearancePreferences.setNavRailExpanded(expanded)

    fun exportBackup(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val currentFramework = frameworkState.value
            val moduleSettings =
                if (currentFramework.status == FrameworkConnectionStatus.Connected) {
                    currentFramework.settings
                } else {
                    null
                }
            val payload = SettingsBackupCodec.encode(
                themeConfig = themeConfig.value,
                moduleSettings = moduleSettings,
            )
            val outcome = try {
                val stream = appContext.contentResolver.openOutputStream(uri, "wt")
                    ?: throw IOException("Unable to open output stream")
                stream.use { output ->
                    output.write(payload.toByteArray(Charsets.UTF_8))
                }
                if (moduleSettings != null) BackupOutcome.ExportedAll else BackupOutcome.ExportedAppearanceOnly
            } catch (_: IOException) {
                BackupOutcome.ExportFailed
            } catch (_: SecurityException) {
                BackupOutcome.ExportFailed
            } catch (_: RuntimeException) {
                BackupOutcome.ExportFailed
            }
            mutableBackupEvents.tryEmit(outcome)
        }
    }

    fun importBackup(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val raw = try {
                val stream = appContext.contentResolver.openInputStream(uri)
                    ?: throw IOException("Unable to open input stream")
                stream.use { input ->
                    val buffer = ByteArray(MAX_READ_BYTES + 1)
                    var total = 0
                    while (total < buffer.size) {
                        val read = input.read(buffer, total, buffer.size - total)
                        if (read <= 0) break
                        total += read
                    }
                    if (total > MAX_READ_BYTES) {
                        mutableBackupEvents.tryEmit(BackupOutcome.ImportInvalid)
                        return@launch
                    }
                    String(buffer, 0, total, Charsets.UTF_8)
                }
            } catch (_: IOException) {
                mutableBackupEvents.tryEmit(BackupOutcome.ImportFailed)
                return@launch
            } catch (_: SecurityException) {
                mutableBackupEvents.tryEmit(BackupOutcome.ImportFailed)
                return@launch
            } catch (_: RuntimeException) {
                mutableBackupEvents.tryEmit(BackupOutcome.ImportFailed)
                return@launch
            }
            val decoded = SettingsBackupCodec.decode(raw)
            if (decoded == null) {
                mutableBackupEvents.tryEmit(BackupOutcome.ImportInvalid)
                return@launch
            }
            appearancePreferences.updateThemeConfig(decoded.themeConfig)
            val moduleSettings = decoded.moduleSettings
            val canWriteModule = frameworkState.value.canChangeSettings
            val outcome = if (moduleSettings != null && canWriteModule) {
                frameworkRepository.restoreSettings(moduleSettings)
                BackupOutcome.ImportedAll
            } else {
                BackupOutcome.ImportedAppearanceOnly
            }
            mutableBackupEvents.tryEmit(outcome)
        }
    }

    companion object {
        private const val MAX_READ_BYTES = 512 * 1024

        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    FlynaViewModel(container) as T
            }
    }
}
