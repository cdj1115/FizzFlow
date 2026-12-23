package com.fizzflow.music.ui.theme

import android.content.Context
import android.graphics.drawable.BitmapDrawable
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.palette.graphics.Palette
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.fizzflow.music.model.ThemePreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class AmbientPalette(val primaryGlow: Color, val morandiTop: Color, val drawerTint: Color) {
    companion object {
        fun fromPreset(preset: ThemePreset): AmbientPalette {
            val primary = Color(preset.primaryArgb)
            val background = Color(preset.backgroundArgb)
            val muted = when (preset) {
                ThemePreset.SUNSET -> Color(0xFF625245)
                ThemePreset.SODA_AURORA -> Color(0xFF3E565B)
                ThemePreset.MIDNIGHT_VIOLET -> Color(0xFF564761)
                ThemePreset.VINYL_AMBER -> Color(0xFF70584D)
                ThemePreset.OLED_PURE -> Color(0xFF2B2F36)
            }
            return AmbientPalette(
                primaryGlow = lerp(primary, background, 0.35f),
                morandiTop = lerp(muted, Color(0xFF8C756B), 0.25f),
                drawerTint = lerp(muted, Color(0xFF161314), 0.52f)
            )
        }
    }
}

private val paletteCache = LruCache<String, AmbientPalette>(64)

@Composable
fun rememberDynamicAmbientPalette(
    artworkUri: String?,
    dynamicEnabled: Boolean,
    fallbackPreset: ThemePreset
): AmbientPalette {
    val context = LocalContext.current
    val fallback = remember(fallbackPreset) { AmbientPalette.fromPreset(fallbackPreset) }
    val uri = artworkUri?.takeIf { dynamicEnabled && it.isNotBlank() }
    var extracted by remember(uri) { mutableStateOf(uri?.let { paletteCache.get(it) }) }

    LaunchedEffect(uri) {
        if (uri != null && extracted == null) {
            extractPaletteFromUri(context, uri)?.let { palette ->
                paletteCache.put(uri, palette)
                extracted = palette
            }
        }
    }
    return extracted ?: fallback
}

private suspend fun extractPaletteFromUri(context: Context, artworkUri: String): AmbientPalette? =
    withContext(Dispatchers.IO) {
        val request = ImageRequest.Builder(context)
            .data(artworkUri)
            .size(160)
            .allowHardware(false)
            .build()
        val result = context.imageLoader.execute(request) as? SuccessResult ?: return@withContext null
        val bitmap = (result.drawable as? BitmapDrawable)?.bitmap ?: return@withContext null
        val swatches = Palette.from(bitmap).clearFilters().generate()
        val dominant = swatches.dominantSwatch ?: return@withContext null
        val vibrant = swatches.vibrantSwatch ?: swatches.lightVibrantSwatch ?: dominant
        val muted = swatches.mutedSwatch ?: swatches.darkMutedSwatch ?: dominant
        val dark = swatches.darkVibrantSwatch ?: swatches.darkMutedSwatch ?: muted
        val softBottom = lerp(lerp(Color(dark.rgb), Color(0xFF4D3F3B), 0.45f), Color(0xFF141112), 0.36f)
        AmbientPalette(
            primaryGlow = lerp(Color(vibrant.rgb), Color(0xFF0B1018), 0.26f),
            morandiTop = lerp(lerp(Color(muted.rgb), Color(0xFF7B6760), 0.38f), Color(0xFF1E1A1B), 0.22f),
            drawerTint = lerp(softBottom, Color(0xFF110F12), 0.48f)
        )
    }
