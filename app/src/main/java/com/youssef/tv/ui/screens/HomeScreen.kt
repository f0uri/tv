package com.youssef.tv.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.youssef.tv.R
import com.youssef.tv.data.Channel
import com.youssef.tv.data.M3uParser
import com.youssef.tv.ui.LocalStrings
import com.youssef.tv.ui.TvViewModel
import com.youssef.tv.ui.components.CircleIconButton
import com.youssef.tv.ui.components.EmptyState
import com.youssef.tv.ui.components.GroupCard
import com.youssef.tv.ui.components.GroupLabel
import com.youssef.tv.ui.components.PressableBox
import com.youssef.tv.ui.components.PrimaryButton
import com.youssef.tv.ui.components.RowDivider
import com.youssef.tv.ui.components.ScreenTitle
import com.youssef.tv.ui.components.SecondaryButton
import com.youssef.tv.ui.components.Thumb
import com.youssef.tv.ui.components.UrlField
import com.youssef.tv.ui.formatUpdated
import com.youssef.tv.ui.isStale
import com.youssef.tv.ui.theme.LocalTv
import com.youssef.tv.ui.theme.LocalTextStep
import com.youssef.tv.ui.theme.TvFonts
import com.youssef.tv.ui.theme.TvType
import com.youssef.tv.ui.theme.TypeSteps

@Composable
fun HomeScreen(vm: TvViewModel, onImportFile: () -> Unit) {
    val s = LocalStrings.current
    val link by vm.link.collectAsState()
    val stage by vm.stage.collectAsState()
    val playlist by vm.playlist.collectAsState()
    val query by vm.query.collectAsState()
    val searchOpen by vm.searchOpen.collectAsState()

    // The bar floats over the list, so the list ends above it.
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val barHeight = 56.dp * TypeSteps.ratio(LocalTextStep.current).coerceIn(1f, 1.7f)

    val channels = remember(playlist.channels, query) {
        if (query.isBlank()) playlist.channels
        else playlist.channels.filter {
            it.name.contains(query, ignoreCase = true) || it.group.contains(query, ignoreCase = true)
        }
    }
    val groups = remember(channels) { M3uParser.group(channels) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = navBottom + barHeight + 14.dp + 16.dp)
    ) {
        item {
            ScreenTitle(
                title = s.appName,
                sub = if (playlist.isEmpty) {
                    s.homeSub
                } else {
                    val count = s.channelCount.format(playlist.channels.size)
                    val whenText = if (playlist.updatedAt > 0L) {
                        s.updated.format(formatUpdated(playlist.updatedAt, s.english))
                    } else {
                        s.neverUpdated
                    }
                    val stale = if (isStale(playlist.updatedAt)) " · " + s.stale else ""
                    "$count · $whenText$stale"
                },
                action = {
                    CircleIconButton(
                        icon = Icons.Rounded.Search,
                        label = s.searchPlaceholder,
                        onClick = { vm.toggleSearch() }
                    )
                }
            )
            Spacer(Modifier.height(16.dp))
        }
        item {
            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                UrlField(
                    value = link,
                    onValueChange = vm::setLink,
                    placeholder = s.homePlaceholder,
                    clearLabel = s.homeClear,
                    pasteLabel = s.homePaste,
                    onPaste = vm::pasteFromClipboard
                )
                Spacer(Modifier.height(12.dp))
                PrimaryButton(
                    text = if (playlist.isEmpty) s.homeImport else s.homeRefresh,
                    icon = Icons.Rounded.Refresh,
                    enabled = stage !is TvViewModel.Stage.Importing,
                    busy = stage is TvViewModel.Stage.Importing,
                    onClick = vm::import
                )
            }
        }
        if (searchOpen) {
            item {
                Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                    SearchField(
                        value = query,
                        onValueChange = vm::setQuery,
                        placeholder = s.searchPlaceholder,
                        clearLabel = s.searchClear
                    )
                }
            }
        }
        when (val current = stage) {
            is TvViewModel.Stage.Idle -> Unit
            // The import reports on the button itself; no card of its own.
            is TvViewModel.Stage.Importing -> Unit
            is TvViewModel.Stage.Failed -> item {
                FailedCard(
                    message = when (current.key) {
                        "EMPTY" -> s.errEmpty
                        "INVALID" -> s.errInvalid
                        "NETWORK" -> s.errNetwork
                        "NO_CHANNELS" -> s.errNoChannels
                        "FILE" -> s.errFile
                        else -> s.errFailed
                    },
                    onRetry = { if (current.key == "FILE") onImportFile() else vm.import() }
                )
            }
        }
        if (playlist.isEmpty && stage !is TvViewModel.Stage.Importing) {
            item {
                Spacer(Modifier.height(18.dp))
                EmptyState(title = s.emptyTitle, body = s.emptySub)
            }
        }
        groups.forEach { (group, list) ->
            item(key = "group-$group") {
                GroupLabel(text = group.ifEmpty { s.groupUngrouped })
            }
            item(key = "card-$group") {
                GroupCard {
                    list.forEachIndexed { index, channel ->
                        if (index > 0) RowDivider(startIndent = 16.dp)
                        ChannelRow(
                            channel = channel,
                            onClick = { vm.play(channel) },
                            onLongClick = { vm.openSheet(channel) }
                        )
                    }
                }
            }
        }
    }
}

/** One channel: the row anatomy the design already has, with the logo where the thumbnail goes. */
@Composable
fun ChannelRow(
    channel: Channel,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val p = LocalTv.current
    val s = LocalStrings.current
    PressableBox(
        onClick = onClick,
        onLongClick = onLongClick,
        scale = 1f,
        pressedColor = p.fill,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = channel.name,
                    color = p.label,
                    style = TvType.headline,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = channel.group.ifEmpty { s.groupUngrouped },
                    color = p.label2,
                    style = TvType.rowSub,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(10.dp))
            Thumb(url = channel.logo, size = 44.dp, radius = 10.dp, title = channel.name)
        }
    }
}

@Composable
private fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    clearLabel: String
) {
    val p = LocalTv.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .shadow(10.dp, CircleShape)
            .clip(CircleShape)
            .background(p.card.copy(alpha = 0.45f))
            .padding(start = 14.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.Search, contentDescription = null, tint = p.label3, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(text = placeholder, color = p.label3, style = TvType.body)
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(
                    color = p.label,
                    fontSize = TvType.body.fontSize,
                    lineHeight = TvType.body.lineHeight,
                    fontFamily = TvFonts
                ),
                cursorBrush = SolidColor(p.accent),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (value.isNotEmpty()) {
            PressableBox(
                onClick = { onValueChange("") },
                scale = 0.9f,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Close, contentDescription = clearLabel, tint = p.label3, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

/** One short line for every failure; the retry control carries the action. */
@Composable
private fun FailedCard(message: String, onRetry: () -> Unit) {
    val s = LocalStrings.current
    val p = LocalTv.current
    GroupCard(modifier = Modifier.padding(top = 16.dp)) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Warning, contentDescription = null, tint = p.destructive, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(text = s.errTitle, color = p.label, style = TvType.headline)
            }
            Spacer(Modifier.height(6.dp))
            Text(text = message, color = p.label2, style = TvType.subheadline)
            Spacer(Modifier.height(12.dp))
            SecondaryButton(text = s.playerRetry, onClick = onRetry)
        }
    }
}
