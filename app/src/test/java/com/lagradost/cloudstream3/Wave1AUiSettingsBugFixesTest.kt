package com.lagradost.cloudstream3

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class Wave1AUiSettingsBugFixesTest {

    private fun resolveProjectFile(relativePath: String): File {
        val candidates = listOf(File(relativePath), File("..", relativePath))
        return candidates.firstOrNull { it.exists() } ?: File(relativePath)
    }

    @Test
    fun preferenceKeys_areNotTranslatable_andMatchDevicePreferenceStore() {
        val translatableStrings = resolveProjectFile("app/src/main/res/values/strings.xml").readText()
        val keyRegex = Regex("""<string\s+name="[^"]*_key"""")
        assertFalse(
            "values/strings.xml must not contain any *_key strings (move to donottranslate-strings.xml)",
            keyRegex.containsMatchIn(translatableStrings),
        )

        val dntStrings = resolveProjectFile("app/src/main/res/values/donottranslate-strings.xml").readText()
        assertTrue(dntStrings.contains("<string name=\"extra_brightness_key\">extra_brightness_key</string>"))
        assertTrue(dntStrings.contains("<string name=\"battery_optimisation_key\">battery_optimisation</string>"))

        val prefStore = resolveProjectFile("shared/src/commonMain/kotlin/com/lagradost/cloudstream4/DevicePreferenceStore.kt").readText()
        assertTrue(prefStore.contains("""preferences.getBoolean("battery_optimisation", true)"""))
        assertTrue(prefStore.contains("""preferences.getInt("dns_key", 2)"""))
        assertTrue(prefStore.contains("""preferences.getBoolean("player_match_frame_rate", true)"""))

        val genPlayer = resolveProjectFile("app/src/main/java/com/lagradost/cloudstream3/ui/player/GeneratorPlayer.kt").readText()
        assertFalse("GeneratorPlayer must use prefer_limit_title_key, not prefer_title_limit_key", genPlayer.contains("prefer_title_limit_key"))
        assertTrue(genPlayer.contains("prefer_limit_title_key"))

        val afr = resolveProjectFile("app/src/main/java/com/lagradost/cloudstream3/ui/player/AutoFrameRateHelper.kt").readText()
        assertTrue(afr.contains(".getBoolean(MATCH_FRAME_RATE_KEY, true)"))
    }

    @Test
    fun localizedStringsFiles_doNotContainExtraBrightnessKey() {
        val resDir = resolveProjectFile("app/src/main/res")
        val offenders = resDir.listFiles { dir -> dir.isDirectory && dir.name.startsWith("values-") }
            .orEmpty()
            .mapNotNull { dir ->
                val f = File(dir, "strings.xml")
                if (f.exists() && f.readText().contains("name=\"extra_brightness_key\"")) f.parentFile?.name else null
            }
        assertTrue("Localized values-*/strings.xml must not override extra_brightness_key: $offenders", offenders.isEmpty())
    }

    @Test
    fun tvResultEpisodeToggle_doesNotTrapFocus_andBiometricClearGuardsOwner() {
        val resultTv = resolveProjectFile("app/src/main/java/com/lagradost/cloudstream3/ui/result/ResultFragmentTv.kt").readText()
        assertTrue(resultTv.contains("private fun toggleEpisodes(show: Boolean, restoreFocus: Boolean = false)"))
        assertTrue(resultTv.contains("if (restoreFocus && episodeHolderTv.isVisible)"))
        assertFalse(resultTv.contains("if (view.id == R.id.result_episodes_show_button) toggleEpisodes(false)"))

        val biometric = resolveProjectFile("app/src/main/java/com/lagradost/cloudstream3/utils/BiometricAuthenticator.kt").readText()
        assertTrue(biometric.contains("fun clear(owner: BiometricCallback? = null)"))
        assertTrue(biometric.contains("if (owner != null && authCallback !== owner) return"))
        assertTrue(biometric.contains("BIOMETRIC_ERROR_IDENTITY_CHECK_NOT_ACTIVE"))
    }
}
