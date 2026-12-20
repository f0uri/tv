package com.youssef.tv.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.youssef.tv.ui.components.FloatingTabBar
import com.youssef.tv.ui.components.FloatingUpdateNotice
import com.youssef.tv.ui.components.InlineTitle
import com.youssef.tv.ui.components.SheetAction
import com.youssef.tv.ui.components.TvSheet
import com.youssef.tv.ui.components.TvTab
import com.youssef.tv.ui.screens.FavoritesScreen
import com.youssef.tv.ui.screens.HomeScreen
import com.youssef.tv.ui.screens.PlayerScreen
import com.youssef.tv.ui.screens.SettingsScreen
import com.youssef.tv.ui.theme.LocalTextStep
import com.youssef.tv.ui.theme.LocalTv
import com.youssef.tv.ui.theme.TvType
import com.youssef.tv.ui.theme.TypeSteps
import com.youssef.tv.update.UpdateState
import kotlinx.coroutines.delay

@Composable
fun TvRoot(vm: TvViewModel, dark: Boolean, onRecreate: () -> Unit, initialTab: TvTab = TvTab.CHANNELS) {
    val english by vm.settings.english.collectAsState()
    val soundOn by vm.settings.sound.collectAsState()
    val hapticsOn by vm.settings.haptics.collectAsState()
    val textStep by vm.settings.textStep.collectAsState()
    val s = stringsFor(english)
    val p = LocalTv.current

    SideEffect {
        Feedback.sound = soundOn
        Feedback.haptics = hapticsOn
    }

    val sheetChannel by vm.sheet.collectAsState()
    val favorites by vm.favorites.collectAsState()
    val toast by vm.toast.collectAsState()
    val update by vm.update.collectAsState()
    val playerOpen by vm.playerOpen.collectAsState()

    var tab by remember { mutableStateOf(initialTab) }
    var languageSheet by remember { mutableStateOf(false) }
    var textSheet by remember { mutableStateOf(false) }

    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importFile(uri)
    }
    val importFile: () -> Unit = { pickFile.launch(arrayOf("*/*")) }

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    LaunchedEffect(toast) {
        if (toast != null) {
            delay(1800)
            vm.clearToast()
        }
    }

    CompositionLocalProvider(LocalStrings provides s, LocalTextStep provides textStep) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(p.bg)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = statusTop + 8.dp)
            ) {
                if (tab != TvTab.CHANNELS) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp * TypeSteps.ratio(LocalTextStep.current).coerceIn(1f, 2.2f))
                            .padding(vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        InlineTitle(text = if (tab == TvTab.FAVORITES) s.tabFavorites else s.tabSettings)
                    }
                }
                Box(modifier = Modifier.fillMaxSize()) {
                    when (tab) {
                        TvTab.CHANNELS -> HomeScreen(vm = vm, onImportFile = importFile)
                        TvTab.FAVORITES -> FavoritesScreen(vm = vm)
                        TvTab.SETTINGS -> SettingsScreen(
                            vm = vm,
                            dark = dark,
                            onRecreate = onRecreate,
                            onPickLanguage = { languageSheet = true },
                            onPickTextSize = { textSheet = true },
                            onImportFile = importFile,
                            onOpenChannels = { tab = TvTab.CHANNELS }
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 14.dp, start = 16.dp, end = 16.dp)
            ) {
                val notice = when (val u = update) {
                    is UpdateState.Available -> s.settingsAvailable.format(u.info.versionName) to
                        (s.noticeDownload to { vm.downloadUpdate(u.info) })
                    is UpdateState.Ready -> s.settingsUpdateReady.format(u.info.versionName) to
                        (s.noticeInstall to { vm.installUpdate(u.file) })
                    else -> null
                }
                AnimatedVisibility(visible = notice != null, enter = fadeIn(), exit = fadeOut()) {
                    if (notice != null) {
                        Box(modifier = Modifier.padding(bottom = 10.dp)) {
                            FloatingUpdateNotice(
                                text = notice.first,
                                action = notice.second.first,
                                onAction = notice.second.second
                            )
                        }
                    }
                }
                FloatingTabBar(
                    current = tab,
                    onSelect = { tab = it },
                    labels = listOf(s.tabChannels, s.tabFavorites, s.tabSettings)
                )
            }

            // The toast sits above the bar, never over it.
            AnimatedVisibility(
                visible = toast != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                Box(
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(bottom = 92.dp)
                        .clip(CircleShape)
                        .background(p.label.copy(alpha = 0.9f))
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = toast ?: "",
                        color = p.bg,
                        style = TvType.subheadline,
                        textAlign = TextAlign.Center
                    )
                }
            }

            if (playerOpen) {
                Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
                    PlayerScreen(vm = vm)
                }
            }
        // Channel actions: the same sheet the design already uses for a row.
        TvSheet(
            visible = sheetChannel != null,
            onDismiss = vm::closeSheet,
            title = sheetChannel?.name,
            message = sheetChannel?.group?.takeIf { it.isNotEmpty() },
            cancelLabel = s.cancel
        ) {
            val channel = sheetChannel
            if (channel != null) {
                val starred = favorites.contains(channel.key)
                SheetAction(
                    icon = if (starred) Icons.Rounded.DeleteOutline else Icons.Rounded.FavoriteBorder,
                    label = if (starred) s.sheetFavoriteRemove else s.sheetFavoriteAdd,
                    primary = !starred,
                    danger = starred,
                    divider = false
                ) {
                    vm.toggleFavorite(channel)
                    vm.closeSheet()
                }
                SheetAction(icon = Icons.Rounded.ContentCopy, label = s.sheetCopy) {
                    vm.copyLink(channel)
                    vm.closeSheet()
                }
                SheetAction(icon = Icons.Rounded.Refresh, label = s.sheetRefresh) {
                    vm.closeSheet()
                    vm.refresh()
                }
                SheetAction(icon = Icons.Rounded.FileDownload, label = s.sheetImportFile) {
                    vm.closeSheet()
                    importFile()
                }
            }
        }

        TvSheet(
            visible = languageSheet,
            onDismiss = { languageSheet = false },
            title = s.settingsLanguageRow,
            message = null,
            cancelLabel = s.cancel
        ) {
            SheetAction(
                icon = Icons.Rounded.Check,
                label = "العربية",
                primary = !english,
                divider = false
            ) {
                vm.settings.setEnglish(false)
                languageSheet = false
                onRecreate()
            }
            SheetAction(icon = Icons.Rounded.Language, label = "English", primary = english) {
                vm.settings.setEnglish(true)
                languageSheet = false
                onRecreate()
            }
        }

        TvSheet(
            visible = textSheet,
            onDismiss = { textSheet = false },
            title = s.settingsTextSize,
            message = null,
            cancelLabel = s.cancel
        ) {
            val names = if (english) TypeSteps.namesEn else TypeSteps.namesAr
            names.forEachIndexed { index, name ->
                SheetAction(
                    icon = Icons.Rounded.FormatSize,
                    label = name,
                    primary = index == textStep,
                    divider = index > 0
                ) {
                    vm.settings.setTextStep(index)
                    textSheet = false
                }
            }
            }
        }
    }
}
