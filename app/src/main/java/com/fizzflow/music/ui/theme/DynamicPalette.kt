package com.fizzflow.music.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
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
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.fizzflow.music.model.ThemePreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class AmbientPalette(
    val primaryGlow: Color,
    val secondaryGlow: Color,
    val deepBase: Color,
    val morandiTop: Color,
    val morandiBottom: Color,
    val drawerTint: Color,
    val accent: Color
) {
    companion object {
        fun fromPreset(preset: ThemePreset): AmbientPalette {
            val primary = Color(preset.primaryArgb)
            val secondary = Color(preset.secondaryArgb)
            val bg = Color(preset.backgroundArgb)
            val morandiBase = when (preset) {
                ThemePreset.YUNXI_TIDE -> Color(0xFF4C435F)
                ThemePreset.SODA_AURORA -> Color(0xFF3E565B)
                ThemePreset.MIDNIGHT_VIOLET -> Color(0xFF564761)
                ThemePreset.VINYL_AMBER -> Color(0xFF70584D)
                ThemePreset.OLED_PURE -> Color(0xFF2B2F36)
            }
            return AmbientPalette(
                primaryGlow = if (preset == ThemePreset.OLED_PURE) Color(0xFF141820) else lerp(primary, bg, 0.35f),
                secondaryGlow = if (preset == ThemePreset.OLED_PURE) Color(0xFF0A0D12) else lerp(secondary, bg, 0.42f),
                deepBase = bg,
                morandiTop = lerp(morandiBase, Color(0xFF8C756B), 0.25f),
                morandiBottom = lerp(morandiBase, Color(0xFF28201E), 0.35f),
                drawerTint = lerp(morandiBase, Color(0xFF161314), 0.52f),
                accent = primary
            )
        }
    }
}

private val paletteCache = mutableMapOf<String, AmbientPalette>()

/**
 * 从当前歌曲封面异步提取主色与柔和莫兰迪色板（带内存缓存），
 * 同时服务于「深邃暗黑流光」与「汽水柔和莫兰迪」两套视觉氛围。
 */
@Composable
fun rememberDynamicAmbientPalette(
    artworkUri: String?,
    dynamicEnabled: Boolean,
    fallbackPreset: ThemePreset
): AmbientPalette {
    val context = LocalContext.current
    val fallback = remember(fallbackPreset) { AmbientPalette.fromPreset(fallbackPreset) }
    var extracted by remember(artworkUri, dynamicEnabled, fallbackPreset) {
        mutableStateOf(
            if (dynamicEnabled && artworkUri != null) {
                paletteCache[artworkUri] ?: fallback
            } else {
                fallback
            }
        )
    }

    LaunchedEffect(artworkUri, dynamicEnabled, fallbackPreset) {
        if (!dynamicEnabled || artworkUri.isNullOrBlank()) {
            extracted = fallback
            return@LaunchedEffect
        }
        paletteCache[artworkUri]?.let { cached ->
            extracted = cached
            return@LaunchedEffect
        }
        val computed = extractPaletteFromUri(context, artworkUri, fallback)
        paletteCache[artworkUri] = computed
        extracted = computed
    }

    return extracted
}

private suspend fun extractPaletteFromUri(
    context: Context,
    artworkUri: String,
    fallback: AmbientPalette
): AmbientPalette = withContext(Dispatchers.IO) {
    runCatching {
        val loader = ImageLoader(context)
        val request = ImageRequest.Builder(context)
            .data(artworkUri)
            .size(160)
            .allowHardware(false)
            .build()
        val result = loader.execute(request) as? SuccessResult ?: return@withContext fallback
        val bitmap = (result.drawable as? BitmapDrawable)?.bitmap ?: return@withContext fallback
        val safeBitmap = if (bitmap.config == Bitmap.Config.HARDWARE) {
            bitmap.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            bitmap
        }

        val palette = Palette.from(safeBitmap).clearFilters().generate()
        val vibrant = palette.vibrantSwatch?.rgb
            ?: palette.lightVibrantSwatch?.rgb
            ?: palette.dominantSwatch?.rgb
        val muted = palette.mutedSwatch?.rgb
            ?: palette.darkMutedSwatch?.rgb
            ?: palette.dominantSwatch?.rgb
        val darkMuted = palette.darkVibrantSwatch?.rgb
            ?: palette.darkMutedSwatch?.rgb
            ?: muted
        val lightAccent = palette.lightVibrantSwatch?.rgb
            ?: palette.vibrantSwatch?.rgb

        if (vibrant == null && darkMuted == null) return@withContext fallback

        val primaryRaw = Color(vibrant ?: darkMuted!!)
        val secondaryRaw = Color(darkMuted ?: vibrant!!)
        val mutedRaw = Color(muted ?: primaryRaw.hashCode())
        val accentRaw = Color(lightAccent ?: vibrant ?: darkMuted!!)

        // 深邃暗黑流光色板
        val deepBase = lerp(secondaryRaw, Color(0xFF06090F), 0.78f)
        val primaryGlow = lerp(primaryRaw, Color(0xFF0B1018), 0.26f)
        val secondaryGlow = lerp(secondaryRaw, Color(0xFF080C14), 0.34f)
        val brightAccent = lerp(accentRaw, Color.White, 0.22f)

        // 汽水柔和莫兰迪色板（温暖低饱和，确保纯白文字高清晰可读）
        val morandiTop = lerp(lerp(mutedRaw, Color(0xFF7B6760), 0.38f), Color(0xFF1E1A1B), 0.22f)
        val morandiBottom = lerp(lerp(secondaryRaw, Color(0xFF4D3F3B), 0.45f), Color(0xFF141112), 0.36f)
        val drawerTint = lerp(morandiBottom, Color(0xFF110F12), 0.48f)

        AmbientPalette(
            primaryGlow = primaryGlow,
            secondaryGlow = secondaryGlow,
            deepBase = deepBase,
            morandiTop = morandiTop,
            morandiBottom = morandiBottom,
            drawerTint = drawerTint,
            accent = brightAccent
        )
    }.getOrDefault(fallback)
}
