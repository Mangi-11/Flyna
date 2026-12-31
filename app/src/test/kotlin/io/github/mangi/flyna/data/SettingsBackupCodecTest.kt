package io.github.mangi.flyna.data

import io.github.mangi.flyna.config.ModulePreferences
import io.github.mangi.flyna.config.ModuleSettingsSnapshot
import io.github.mangi.flyna.config.OutsideTapCloseMode
import io.github.mangi.flyna.config.PinnedTarget
import io.github.mangi.flyna.ui.theme.ThemeAccentColor
import io.github.mangi.flyna.ui.theme.ThemeColorMode
import io.github.mangi.flyna.ui.theme.ThemeConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle

class SettingsBackupCodecTest {
    @Test
    fun roundTripPreservesAppearanceAndModuleSettings() {
        val theme = ThemeConfig(
            colorMode = ThemeColorMode.Dark,
            useMonet = true,
            paletteStyle = ThemePaletteStyle.Vibrant,
            accentColor = ThemeAccentColor.Purple,
            pureBlack = true,
            blurEnabled = false,
        )
        val settings = ModuleSettingsSnapshot(
            enabled = true,
            leftCornerEnabled = false,
            rightCornerEnabled = true,
            cornerArcLengthDp = 120,
            cornerArcWidthDp = 16,
            pinsSaved = true,
            pinnedTargets = listOf(
                PinnedTarget.App("com.example.one", "com.example.one.MainActivity"),
                PinnedTarget.Sidebar(PinnedTarget.Kind.Tool, "screenshot", 0),
            ),
            outsideTapCloseMode = OutsideTapCloseMode.DoubleTap,
            handleSwipeUpToMiniEnabled = false,
            keepDockedResumed = true,
            keepDockedWhenLocked = true,
            pauseInLandscape = true,
            pauseInGameMode = false,
        )

        val encoded = SettingsBackupCodec.encode(theme, settings)
        val decoded = requireNotNull(SettingsBackupCodec.decode(encoded))

        assertEquals(theme, decoded.themeConfig)
        assertEquals(settings, decoded.moduleSettings)
    }

    @Test
    fun decodeCoercesOutOfRangeValuesAndRepairsDisabledCorners() {
        val raw = """
            {
              "version": 1,
              "appearance": {
                "colorMode": "unknown_mode",
                "useMonet": true,
                "paletteStyle": "Unsupported",
                "accentColor": "missing"
              },
              "module": {
                "enabled": true,
                "leftCornerEnabled": false,
                "rightCornerEnabled": false,
                "cornerArcLengthDp": 999,
                "cornerArcWidthDp": 1,
                "pinsSaved": false,
                "pinnedTargets": "",
                "outsideTapCloseMode": 42
              }
            }
        """.trimIndent()

        val decoded = requireNotNull(SettingsBackupCodec.decode(raw))
        assertEquals(ThemeColorMode.System, decoded.themeConfig.colorMode)
        assertEquals(ThemePaletteStyle.TonalSpot, decoded.themeConfig.paletteStyle)
        assertEquals(ThemeAccentColor.Default, decoded.themeConfig.accentColor)

        val module = assertNotNullAndReturn(decoded.moduleSettings)
        assertEquals(false, module.keepDockedResumed)
        assertEquals(false, module.keepDockedWhenLocked)
        assertTrue(module.leftCornerEnabled)
        assertTrue(module.rightCornerEnabled)
        assertEquals(ModulePreferences.MAX_CORNER_ARC_LENGTH_DP, module.cornerArcLengthDp)
        assertEquals(ModulePreferences.MIN_CORNER_ARC_WIDTH_DP, module.cornerArcWidthDp)
        assertEquals(OutsideTapCloseMode.Disabled, module.outsideTapCloseMode)
    }

    @Test
    fun decodeRejectsMalformedOrFutureVersion() {
        assertNull(SettingsBackupCodec.decode(""))
        assertNull(SettingsBackupCodec.decode("{not-json"))
        assertNull(SettingsBackupCodec.decode("""{"version": 99}"""))
    }

    private fun <T> assertNotNullAndReturn(value: T?): T {
        assertNotNull(value)
        return value!!
    }
}
