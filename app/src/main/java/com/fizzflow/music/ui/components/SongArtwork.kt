package com.fizzflow.music.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.fizzflow.music.R

private val packagedCovers = setOf(
    R.drawable.sleeve_midnight_metro, R.drawable.sleeve_rainy_vinyl,
    R.drawable.yanting_sleeve, R.drawable.portrait_metro_dusk, R.drawable.portrait_coastal_sunset,
    R.drawable.portrait_golden_rooftop, R.drawable.portrait_midnight_neon, R.drawable.portrait_warm_cafe,
    R.drawable.cover_radio_mandopop, R.drawable.cover_radio_cantopop,
    R.drawable.cover_radio_global_pop, R.drawable.cover_radio_kpop_edm
)

private fun packagedCover(uri: String?, packageName: String): Int? {
    val prefix = "android.resource://$packageName/"
    if (uri == null || !uri.startsWith(prefix)) return null
    return uri.substring(prefix.length).toIntOrNull()?.takeIf { it in packagedCovers }
}

@Composable
fun PlayerCover(artworkUri: String?, description: String?, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val local = remember(artworkUri, context) {
        if (artworkUri.isNullOrBlank()) R.drawable.yanting_sleeve else packagedCover(artworkUri, context.packageName)
    }
    if (local != null) {
        Image(painterResource(local), description, modifier, contentScale = ContentScale.Crop)
    } else {
        val request = remember(artworkUri, context) {
            ImageRequest.Builder(context).data(artworkUri).error(R.drawable.yanting_sleeve).crossfade(true).build()
        }
        AsyncImage(model = request, contentDescription = description, modifier = modifier, contentScale = ContentScale.Crop)
    }
}

/**
 * 列表与迷你栏使用的圆角方形封面组件。
 */
@Composable
fun SongArtwork(
    artworkUri: String?,
    accentColor: Color,
    size: Dp? = null,
    cornerRadius: Dp = 24.dp,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(cornerRadius)
    val baseModifier = if (size != null) modifier.size(size) else modifier

    Box(
        modifier = baseModifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.28f),
                        Color(0xFF101826),
                        Color(0xFF070B12)
                    )
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.14f), shape),
        contentAlignment = Alignment.Center
    ) {
        val context = LocalContext.current
        val local = remember(artworkUri, context) { packagedCover(artworkUri, context.packageName) }
        if (local != null) {
            Image(painterResource(local), "专辑封面", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else if (artworkUri.isNullOrBlank()) {
            FallbackArtworkIcon(accentColor = accentColor, iconFraction = if (size != null && size < 60.dp) 0.45f else 0.34f)
        } else {
            SubcomposeAsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(artworkUri)
                    .crossfade(280)
                    .build(),
                contentDescription = "专辑封面",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                error = {
                    FallbackArtworkIcon(accentColor = accentColor, iconFraction = 0.36f)
                },
                loading = {
                    FallbackArtworkIcon(accentColor = accentColor, iconFraction = 0.36f)
                }
            )
        }
    }
}

@Composable
private fun FallbackArtworkIcon(
    accentColor: Color,
    iconFraction: Float
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = accentColor.copy(alpha = 0.8f),
            modifier = Modifier.fillMaxSize(iconFraction)
        )
    }
}
