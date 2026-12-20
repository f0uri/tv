package com.youssef.tv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.youssef.tv.ui.theme.TvFonts
import com.youssef.tv.ui.theme.hueGradient

/**
 * A channel's logo: the playlist's own `tvg-logo`, drawn inside the rounded thumbnail.
 *
 * Coil keeps it on disk, so the same address is fetched once and reused on the next launch and
 * on every re-import. The tile behind it — the design's hue gradient with the channel's initials —
 * is what shows while the image is on its way and what stays if the playlist has no logo for this
 * channel, if the address does not load, or if what comes back is a placeholder (an image too
 * small to be a logo). There is never an empty box and never a broken-image glyph.
 */
@Composable
fun ChannelLogo(
    url: String?,
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    radius: Dp = 10.dp
) {
    val context = LocalContext.current
    val initials = remember(name) { initialsOf(name) }
    // Reset per address: a new playlist can point the same channel at another logo.
    var shown by remember(url) { mutableStateOf(false) }

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(radius))
            .background(hueGradient(name)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initials,
            color = Color.White.copy(alpha = 0.95f),
            fontFamily = TvFonts,
            fontWeight = FontWeight.Bold,
            fontSize = (size.value * 0.27f).sp,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Clip
        )
        if (!url.isNullOrEmpty()) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(url)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                // Hidden until a real logo arrives: a 1x1 or a "no image" file is not a logo.
                alpha = if (shown) 1f else 0f,
                onSuccess = { state ->
                    val image = state.result.image
                    shown = image.width >= MIN_LOGO_PX && image.height >= MIN_LOGO_PX
                },
                onError = { shown = false },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(2.dp)
            )
        }
    }
}

/** The two letters the tile carries when there is no logo: "beIN SPORTS 1" → "BS", "2M" → "2M". */
internal fun initialsOf(name: String): String {
    val words = name.trim().split(' ', '\u00A0').filter { it.isNotBlank() }
    if (words.isEmpty()) return "TV"
    if (words.size == 1) {
        val word = words[0]
        return word.take(2).uppercase()
    }
    return (words[0].take(1) + words[1].take(1)).uppercase()
}

/** Below this, an image is a spacer or a placeholder, not a channel logo. */
private const val MIN_LOGO_PX = 16
