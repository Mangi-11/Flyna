package io.github.mangi.flyna.data

import io.github.mangi.flyna.config.ModulePreferences
import io.github.mangi.flyna.config.ModuleSettingsSnapshot
import io.github.mangi.flyna.config.OutsideTapCloseMode
import io.github.mangi.flyna.config.PinnedTargetCodec
import io.github.mangi.flyna.ui.theme.SupportedPaletteStyles
import io.github.mangi.flyna.ui.theme.ThemeAccentColor
import io.github.mangi.flyna.ui.theme.ThemeColorMode
import io.github.mangi.flyna.ui.theme.ThemeConfig
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle

@Serializable
internal data class FlynaBackupPayload(
    val version: Int = CURRENT_VERSION,
    val appearance: AppearanceBackup = AppearanceBackup(),
    val module: ModuleBackup? = null,
) {
    @Serializable
    data class AppearanceBackup(
        val colorMode: String = ThemeColorMode.System.storageValue,
        val useMonet: Boolean = false,
        val paletteStyle: String = ThemePaletteStyle.TonalSpot.name,
        val accentColor: String = ThemeAccentColor.Default.storageValue,
        val pureBlack: Boolean = false,
        val blurEnabled: Boolean = true,
    )

    @Serializable
    data class ModuleBackup(
        val enabled: Boolean = ModulePreferences.DEFAULT_ENABLED,
        val leftCornerEnabled: Boolean = ModulePreferences.DEFAULT_CORNER_ENABLED,
        val rightCornerEnabled: Boolean = ModulePreferences.DEFAULT_CORNER_ENABLED,
        val cornerArcLengthDp: Int = ModulePreferences.DEFAULT_CORNER_ARC_LENGTH_DP,
        val cornerArcWidthDp: Int = ModulePreferences.DEFAULT_CORNER_ARC_WIDTH_DP,
        val pinsSaved: Boolean = false,
        val pinnedTargets: String = "",
        val outsideTapCloseMode: Int = ModulePreferences.DEFAULT_OUTSIDE_TAP_CLOSE_MODE.storedValue,
        val handleSwipeUpToMiniEnabled: Boolean = ModulePreferences.DEFAULT_HANDLE_SWIPE_UP_TO_MINI_ENABLED,
        val keepDockedResumed: Boolean = ModulePreferences.DEFAULT_KEEP_DOCKED_RESUMED,
        val keepDockedWhenLocked: Boolean = ModulePreferences.DEFAULT_KEEP_DOCKED_WHEN_LOCKED,
        val pauseInLandscape: Boolean = ModulePreferences.DEFAULT_PAUSE_IN_LANDSCAPE,
        val pauseInGameMode: Boolean = ModulePreferences.DEFAULT_PAUSE_IN_GAME_MODE,
    )

    companion object {
        const val CURRENT_VERSION = 1
    }
}

internal data class DecodedBackup(
    val themeConfig: ThemeConfig,
    val moduleSettings: ModuleSettingsSnapshot?,
)

internal object SettingsBackupCodec {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(
        themeConfig: ThemeConfig,
        moduleSettings: ModuleSettingsSnapshot?,
    ): String {
        val payload = FlynaBackupPayload(
            version = FlynaBackupPayload.CURRENT_VERSION,
            appearance = FlynaBackupPayload.AppearanceBackup(
                colorMode = themeConfig.colorMode.storageValue,
                useMonet = themeConfig.useMonet,
                paletteStyle = themeConfig.paletteStyle.name,
                accentColor = themeConfig.accentColor.storageValue,
                pureBlack = themeConfig.pureBlack,
                blurEnabled = themeConfig.blurEnabled,
            ),
            module = moduleSettings?.let { settings ->
                FlynaBackupPayload.ModuleBackup(
                    enabled = settings.enabled,
                    leftCornerEnabled = settings.leftCornerEnabled,
                    rightCornerEnabled = settings.rightCornerEnabled,
                    cornerArcLengthDp = settings.cornerArcLengthDp,
                    cornerArcWidthDp = settings.cornerArcWidthDp,
                    pinsSaved = settings.pinsSaved,
                    pinnedTargets = if (settings.pinsSaved) {
                        PinnedTargetCodec.encodeList(settings.pinnedTargets)
                    } else {
                        ""
                    },
                    outsideTapCloseMode = settings.outsideTapCloseMode.storedValue,
                    handleSwipeUpToMiniEnabled = settings.handleSwipeUpToMiniEnabled,
                    keepDockedResumed = settings.keepDockedResumed,
                    keepDockedWhenLocked = settings.keepDockedWhenLocked,
                    pauseInLandscape = settings.pauseInLandscape,
                    pauseInGameMode = settings.pauseInGameMode,
                )
            },
        )
        return json.encodeToString(payload)
    }

    fun decode(raw: String): DecodedBackup? {
        if (raw.isBlank() || raw.length > MAX_BACKUP_CHARS) return null
        val payload = try {
            json.decodeFromString<FlynaBackupPayload>(raw)
        } catch (_: SerializationException) {
            return null
        } catch (_: IllegalArgumentException) {
            return null
        }
        if (payload.version !in 1..FlynaBackupPayload.CURRENT_VERSION) return null
        val appearance = payload.appearance
        val themeConfig = ThemeConfig(
            colorMode = ThemeColorMode.fromStorage(appearance.colorMode),
            useMonet = appearance.useMonet,
            paletteStyle = SupportedPaletteStyles.firstOrNull { it.name == appearance.paletteStyle }
                ?: ThemePaletteStyle.TonalSpot,
            accentColor = ThemeAccentColor.fromStorage(appearance.accentColor),
            pureBlack = appearance.pureBlack,
            blurEnabled = appearance.blurEnabled,
        )
        val moduleSettings = payload.module?.let { m ->
            val bothDisabled = !m.leftCornerEnabled && !m.rightCornerEnabled
            val targets = if (m.pinsSaved) PinnedTargetCodec.decodeList(m.pinnedTargets) else emptyList()
            ModuleSettingsSnapshot(
                enabled = m.enabled,
                leftCornerEnabled = if (bothDisabled) true else m.leftCornerEnabled,
                rightCornerEnabled = if (bothDisabled) true else m.rightCornerEnabled,
                cornerArcLengthDp = ModulePreferences.coerceCornerArcLengthDp(m.cornerArcLengthDp),
                cornerArcWidthDp = ModulePreferences.coerceCornerArcWidthDp(m.cornerArcWidthDp),
                pinsSaved = m.pinsSaved,
                pinnedTargets = targets,
                outsideTapCloseMode = OutsideTapCloseMode.fromStoredValue(m.outsideTapCloseMode),
                handleSwipeUpToMiniEnabled = m.handleSwipeUpToMiniEnabled,
                keepDockedResumed = m.keepDockedResumed,
                keepDockedWhenLocked = m.keepDockedWhenLocked,
                pauseInLandscape = m.pauseInLandscape,
                pauseInGameMode = m.pauseInGameMode,
            )
        }
        return DecodedBackup(themeConfig = themeConfig, moduleSettings = moduleSettings)
    }

    private const val MAX_BACKUP_CHARS = 512 * 1024
}
