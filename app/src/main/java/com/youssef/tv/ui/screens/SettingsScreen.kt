package com.youssef.tv.ui.screens

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.youssef.tv.data.Settings
import com.youssef.tv.ui.LocalStrings
import com.youssef.tv.ui.TvViewModel
import com.youssef.tv.ui.components.GroupCard
import com.youssef.tv.ui.components.GroupLabel
import com.youssef.tv.ui.components.InfoRow
import com.youssef.tv.ui.components.RowDivider
import com.youssef.tv.ui.components.TvSwitch
import com.youssef.tv.ui.formatUpdated
import com.youssef.tv.ui.isStale
import com.youssef.tv.ui.theme.LocalTextStep
import com.youssef.tv.ui.theme.TypeSteps
import com.youssef.tv.update.UpdateState

@Composable
fun SettingsScreen(
    vm: TvViewModel,
    dark: Boolean,
    onRecreate: () -> Unit,
    onPickLanguage: () -> Unit,
    onPickTextSize: () -> Unit,
    onImportFile: () -> Unit
) {
    val s = LocalStrings.current
    val english by vm.settings.english.collectAsState()
    val sound by vm.settings.sound.collectAsState()
    val textStep by vm.settings.textStep.collectAsState()
    val playlist by vm.playlist.collectAsState()
    val update by vm.update.collectAsState()
    val probe by vm.probe.collectAsState()
    val health by vm.health.collectAsState()
    val hideDead by vm.settings.hideDead.collectAsState()

    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val barHeight = 56.dp * TypeSteps.ratio(LocalTextStep.current).coerceIn(1f, 1.7f)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = navBottom + barHeight + 14.dp + 16.dp)
    ) {
        item {
            GroupLabel(text = s.settingsGroupPlaylist)
            GroupCard {
                InfoRow(
                    title = s.settingsRefreshNow,
                    sub = if (playlist.updatedAt > 0L) {
                        val whenText = s.updated.format(formatUpdated(playlist.updatedAt, s.english))
                        if (isStale(playlist.updatedAt)) "$whenText · ${s.stale}" else whenText
                    } else {
                        s.neverUpdated
                    },
                    onClick = vm::refresh
                )
                RowDivider(startIndent = 14.dp)
                InfoRow(
                    title = s.settingsImportFile,
                    chevron = true,
                    onClick = onImportFile
                )
                RowDivider(startIndent = 14.dp)
                InfoRow(
                    title = if (probe is TvViewModel.ProbeState.Running) s.settingsProbeCancel else s.settingsProbe,
                    sub = when (val current = probe) {
                        is TvViewModel.ProbeState.Running ->
                            s.settingsProbeRunning.format(current.done, current.total)
                        is TvViewModel.ProbeState.Done ->
                            s.settingsProbeDone.format(
                                formatUpdated(current.checkedAt, s.english),
                                current.dead
                            )
                        is TvViewModel.ProbeState.Idle -> if (health.checkedAt > 0L) {
                            s.settingsProbeDone.format(
                                formatUpdated(health.checkedAt, s.english),
                                health.dead.size
                            )
                        } else {
                            s.settingsProbeIdle
                        }
                    },
                    chevron = probe !is TvViewModel.ProbeState.Running,
                    onClick = {
                        if (probe is TvViewModel.ProbeState.Running) vm.cancelProbe() else vm.startProbe()
                    }
                )
                RowDivider(startIndent = 14.dp)
                InfoRow(
                    title = s.settingsHideDead,
                    trailing = {
                        TvSwitch(
                            label = s.settingsHideDead,
                            checked = hideDead,
                            onChange = vm.settings::setHideDead
                        )
                    }
                )
            }
        }

        item {
            GroupLabel(text = s.settingsGroupInterface)
            GroupCard {
                InfoRow(
                    title = s.settingsDark,
                    trailing = {
                        TvSwitch(
                            label = s.settingsDark,
                            checked = dark,
                            onChange = { on ->
                                vm.settings.setTheme(
                                    if (on) Settings.THEME_DARK else Settings.THEME_LIGHT
                                )
                                onRecreate()
                            }
                        )
                    }
                )
                RowDivider(startIndent = 14.dp)
                InfoRow(
                    title = s.settingsLanguageRow,
                    value = if (english) "English" else "العربية",
                    chevron = true,
                    onClick = onPickLanguage
                )
                RowDivider(startIndent = 14.dp)
                InfoRow(
                    title = s.settingsTextSize,
                    value = if (english) {
                        TypeSteps.namesEn[textStep.coerceIn(0, TypeSteps.COUNT - 1)]
                    } else {
                        TypeSteps.namesAr[textStep.coerceIn(0, TypeSteps.COUNT - 1)]
                    },
                    chevron = true,
                    onClick = onPickTextSize
                )
                RowDivider(startIndent = 14.dp)
                InfoRow(
                    title = s.settingsFeedbackRow,
                    trailing = {
                        TvSwitch(
                            label = s.settingsFeedbackRow,
                            checked = sound,
                            onChange = vm.settings::setFeedback
                        )
                    }
                )
            }
        }

        item {
            GroupLabel(text = s.settingsGroupUpdates)
            GroupCard {
                InfoRow(
                    title = s.settingsCheck,
                    sub = updateSub(update),
                    chevron = true,
                    onClick = {
                        when (val current = update) {
                            is UpdateState.Available -> vm.downloadUpdate(current.info)
                            is UpdateState.Ready -> vm.installUpdate(current.file)
                            else -> vm.checkUpdate()
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun updateSub(state: UpdateState): String {
    val s = LocalStrings.current
    return when (state) {
        is UpdateState.Idle -> s.settingsCheckIdle
        is UpdateState.Checking -> s.settingsChecking
        is UpdateState.UpToDate -> s.settingsUpToDate
        is UpdateState.Available -> s.settingsAvailable.format(state.info.versionName)
        is UpdateState.Downloading -> "${state.progress}%"
        is UpdateState.Ready -> s.settingsUpdateReady.format(state.info.versionName)
        is UpdateState.Failed -> s.settingsFailed
    }
}
