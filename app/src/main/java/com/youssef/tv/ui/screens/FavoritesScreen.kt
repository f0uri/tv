package com.youssef.tv.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.youssef.tv.data.Channel
import com.youssef.tv.ui.LocalStrings
import com.youssef.tv.ui.TvViewModel
import com.youssef.tv.ui.components.EmptyState
import com.youssef.tv.ui.components.GroupCard
import com.youssef.tv.ui.components.GroupLabel
import com.youssef.tv.ui.components.PressableBox
import com.youssef.tv.ui.components.RowDivider
import com.youssef.tv.ui.components.ChannelLogo
import com.youssef.tv.ui.theme.LocalTextStep
import com.youssef.tv.ui.theme.LocalTv
import com.youssef.tv.ui.theme.TvType
import com.youssef.tv.ui.theme.TypeSteps

@Composable
fun FavoritesScreen(vm: TvViewModel) {
    val s = LocalStrings.current
    val playlist by vm.playlist.collectAsState()
    val favorites by vm.favorites.collectAsState()

    val channels = playlist.channels.filter { favorites.contains(it.key) }

    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val barHeight = 56.dp * TypeSteps.ratio(LocalTextStep.current).coerceIn(1f, 1.7f)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = navBottom + barHeight + 14.dp + 16.dp)
    ) {
        if (channels.isEmpty()) {
            item {
                Spacer(Modifier.height(28.dp))
                EmptyState(title = s.favoritesEmptyTitle, body = s.favoritesEmptySub)
            }
        } else {
            item { GroupLabel(text = s.favoritesCount.format(channels.size)) }
            item {
                GroupCard {
                    channels.forEachIndexed { index, channel ->
                        if (index > 0) RowDivider(startIndent = 16.dp)
                        FavoriteRow(
                            channel = channel,
                            onClick = { vm.play(channel) },
                            onRemove = { vm.removeFavorite(channel) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FavoriteRow(channel: Channel, onClick: () -> Unit, onRemove: () -> Unit) {
    val p = LocalTv.current
    val s = LocalStrings.current
    PressableBox(
        onClick = onClick,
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
            ChannelLogo(url = channel.logo, name = channel.name)
            Spacer(Modifier.width(6.dp))
            PressableBox(
                onClick = onRemove,
                scale = 0.92f,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(p.label.copy(alpha = 0.12f))
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = s.remove,
                        tint = p.label,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}
