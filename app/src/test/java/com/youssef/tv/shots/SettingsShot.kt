package com.youssef.tv.shots

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.youssef.tv.data.Playlist
import com.youssef.tv.data.PlaylistStore
import com.youssef.tv.data.Settings
import com.youssef.tv.ui.LocalStrings
import com.youssef.tv.ui.TvViewModel
import com.youssef.tv.ui.components.FloatingTabBar
import com.youssef.tv.ui.components.InlineTitle
import com.youssef.tv.ui.components.TvTab
import com.youssef.tv.ui.screens.SettingsScreen
import com.youssef.tv.ui.stringsFor
import com.youssef.tv.ui.theme.LocalTv
import com.youssef.tv.ui.theme.LocalTextStep
import com.youssef.tv.ui.theme.TvTheme
import com.youssef.tv.ui.theme.TypeSteps
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * The settings screen as it is composed, in both languages, at the app's default text size.
 * The tab bar is drawn with it, because the question these images answer is whether the last
 * row clears the bar.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class SettingsShot {

    @get:Rule
    val compose = createComposeRule()

    private fun app(): Application = ApplicationProvider.getApplicationContext()

    private fun seedPlaylist() {
        val store = PlaylistStore(app())
        store.save(
            Playlist(
                channels = emptyList(),
                source = "https://iptv-org.github.io/iptv/categories/animation.m3u",
                updatedAt = System.currentTimeMillis() - 26L * 60 * 60 * 1000
            )
        )
    }

    private fun shot(name: String, english: Boolean, dark: Boolean) {
        val vm = TvViewModel(app())
        vm.settings.setEnglish(english)
        vm.settings.setTheme(if (dark) Settings.THEME_DARK else Settings.THEME_LIGHT)
        compose.setContent {
            CompositionLocalProvider(
                LocalLayoutDirection provides if (english) LayoutDirection.Ltr else LayoutDirection.Rtl
            ) {
                TvTheme(darkTheme = dark, textStep = TypeSteps.DEFAULT) {
                    val p = LocalTv.current
                    val s = stringsFor(english)
                    CompositionLocalProvider(LocalStrings provides s, LocalTextStep provides TypeSteps.DEFAULT) {
                        Box(modifier = Modifier.fillMaxSize().background(p.bg)) {
                            Column(modifier = Modifier.fillMaxSize().statusBarsPadding().padding(top = 8.dp)) {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    InlineTitle(text = s.tabSettings)
                                }
                                SettingsScreen(
                                    vm = vm,
                                    dark = dark,
                                    onRecreate = {},
                                    onPickLanguage = {},
                                    onPickTextSize = {},
                                    onImportFile = {}
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .navigationBarsPadding()
                                    .padding(bottom = 14.dp, start = 16.dp, end = 16.dp)
                            ) {
                                FloatingTabBar(
                                    current = TvTab.SETTINGS,
                                    onSelect = {},
                                    labels = listOf(s.tabChannels, s.tabFavorites, s.tabSettings)
                                )
                            }
                        }
                    }
                }
            }
        }
        val dir = File("build/outputs/roborazzi").apply { mkdirs() }
        compose.onRoot().captureRoboImage(File(dir, name).absolutePath)
    }

    @Test
    fun settingsInArabic() {
        seedPlaylist()
        shot("settings-ar.png", english = false, dark = false)
    }

    @Test
    fun settingsInEnglish() {
        seedPlaylist()
        shot("settings-en.png", english = true, dark = false)
    }

    @Test
    fun settingsInArabicDark() {
        seedPlaylist()
        shot("settings-ar-dark.png", english = false, dark = true)
    }
}
