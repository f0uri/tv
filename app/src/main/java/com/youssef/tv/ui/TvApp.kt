package com.youssef.tv.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.youssef.tv.data.Settings
import com.youssef.tv.ui.components.TvTab
import com.youssef.tv.ui.theme.TvTheme

@Composable
fun TvApp(vm: TvViewModel, onRecreate: () -> Unit, initialTab: TvTab = TvTab.CHANNELS) {
    val theme by vm.settings.theme.collectAsState()
    val dark = when (theme) {
        Settings.THEME_LIGHT -> false
        Settings.THEME_DARK -> true
        else -> isSystemInDarkTheme()
    }
    val textStep by vm.settings.textStep.collectAsState()
    TvTheme(darkTheme = dark, textStep = textStep) {
        TvRoot(vm = vm, dark = dark, onRecreate = onRecreate, initialTab = initialTab)
    }
}
