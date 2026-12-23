package com.fizzflow.music.player

import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import android.os.Build
import com.fizzflow.music.model.AudioEffectPreset
import com.fizzflow.music.model.AudioQualityTier
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.net.URLDecoder

data class AudioDspConfig(
    val preset: AudioEffectPreset = AudioEffectPreset.PURE,
    val volumeNormalization: Boolean = true,
    val qualityTier: AudioQualityTier = AudioQualityTier.HIGH_HQ
)

/**
 * 音质码率路由解析器（纯 Kotlin，可直接用于 JVM 单元测试）：
 * - 喜马拉雅直播流 live.xmcdn.com：省流档切 24k，标准/HQ/母带切 64k
 * - 喜马拉雅翻唱重定向流 jt.ximalaya.com：HQ/母带直接提取 ?jt= 高码率 podcast.xmcdn.com 直链
 * - 荔枝播客 cdn.lizhi.fm：省流切 _sd，高音质切 _hd
 * - Subsonic / Navidrome 私人云：动态设置 maxBitRate 或母带 format=raw
 */
object AudioQualityStreamResolver {
    private val xmLiveRegex = Regex("""(https?://live\.xmcdn\.com/live/\d+/)(?:24|64)\.m3u8""")
    private val jtParamRegex = Regex("""[?&]jt=([^&]+)""")
    private val subsonicBitrateRegex = Regex("""([?&]maxBitRate=)\d+""")

    fun resolveStreamUri(rawUri: String, tier: AudioQualityTier): String {
        val uri = rawUri.trim()
        if (uri.isEmpty()) return uri

        // 1. 喜马拉雅直播电台分档码率
        if (xmLiveRegex.containsMatchIn(uri)) {
            val targetSuffix = if (tier == AudioQualityTier.DATA_SAVER) "24.m3u8" else "64.m3u8"
            return xmLiveRegex.replace(uri) { "${it.groupValues[1]}$targetSuffix" }
        }

        // 2. 喜马拉雅翻唱 RSS 中转链接提取直连 MP3/M4A 高码率地址
        if (uri.contains("jt.ximalaya.com") && (tier == AudioQualityTier.HIGH_HQ || tier == AudioQualityTier.MASTER_SPATIAL)) {
            val jtRaw = jtParamRegex.find(uri)?.groupValues?.getOrNull(1)
            if (!jtRaw.isNullOrBlank()) {
                val decoded = runCatching { URLDecoder.decode(jtRaw, "UTF-8") }.getOrDefault(jtRaw)
                if (decoded.startsWith("http")) return decoded
            }
        }

        // 3. 荔枝 CDN 高低码率切换
        if (uri.contains("cdn.lizhi.fm")) {
            return when (tier) {
                AudioQualityTier.DATA_SAVER -> uri.replace("_hd.", "_sd.").replace("_ud.", "_sd.")
                AudioQualityTier.STANDARD -> uri
                AudioQualityTier.HIGH_HQ, AudioQualityTier.MASTER_SPATIAL -> uri.replace("_sd.", "_hd.")
            }
        }

        // 4. Subsonic / Navidrome 私人云流转码策略
        if (uri.contains("/rest/stream")) {
            return when (tier) {
                AudioQualityTier.DATA_SAVER -> setSubsonicMaxBitrate(uri, 64)
                AudioQualityTier.STANDARD -> setSubsonicMaxBitrate(uri, 128)
                AudioQualityTier.HIGH_HQ -> setSubsonicMaxBitrate(uri, 320)
                AudioQualityTier.MASTER_SPATIAL -> {
                    val stripped = uri.replace(Regex("""&maxBitRate=\d+"""), "").replace(Regex("""&format=[^&]+"""), "")
                    if (stripped.contains("?")) "$stripped&format=raw" else "$stripped?format=raw"
                }
            }
        }

        return uri
    }

    private fun setSubsonicMaxBitrate(uri: String, kbps: Int): String {
        return if (subsonicBitrateRegex.containsMatchIn(uri)) {
            subsonicBitrateRegex.replace(uri) { "${it.groupValues[1]}$kbps" }
        } else {
            val cleaned = uri.replace(Regex("""&format=raw"""), "")
            if (cleaned.contains("?")) "$cleaned&maxBitRate=$kbps" else "$cleaned?maxBitRate=$kbps"
        }
    }
}

/**
 * 全局实时听感、响度均衡与音质总线：ViewModel 切换时零延迟通知后台播放服务生效。
 */
object AudioEffectBus {
    private val _config = MutableStateFlow(AudioDspConfig())
    val config: StateFlow<AudioDspConfig> = _config.asStateFlow()

    fun update(
        newPreset: AudioEffectPreset = _config.value.preset,
        volumeNormalization: Boolean = _config.value.volumeNormalization,
        qualityTier: AudioQualityTier = _config.value.qualityTier
    ) {
        _config.value = AudioDspConfig(newPreset, volumeNormalization, qualityTier)
    }
}

/**
 * 原生 Android 通勤音效与跨音源护耳响度均衡引擎（绑定 ExoPlayer 的独立 audioSessionId）：
 * - 支持纯净原声、地铁重低音、清澈人声、深夜暖音 4 档实时 EQ / BassBoost 调音；
 * - 支持跨音源响度均衡（DynamicsProcessing 压限防爆音 + LoudnessEnhancer 轻柔补偿弱音），避免切歌忽大忽小伤耳。
 */
class AudioEffectEngine {

    private var currentSessionId: Int = 0
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var dynamicsProcessing: DynamicsProcessing? = null

    fun attachAndApply(audioSessionId: Int, dspConfig: AudioDspConfig) {
        if (audioSessionId <= 0) return
        if (audioSessionId != currentSessionId) {
            release()
            currentSessionId = audioSessionId
            runCatching { equalizer = Equalizer(0, audioSessionId) }
            runCatching { bassBoost = BassBoost(0, audioSessionId) }
            runCatching { virtualizer = Virtualizer(0, audioSessionId) }
            runCatching { loudnessEnhancer = LoudnessEnhancer(audioSessionId) }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                runCatching {
                    val cfg = DynamicsProcessing.Config.Builder(
                        DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                        2,
                        false, 0,
                        false, 0,
                        false, 0,
                        true // 启用硬件级防爆音压限器 (Limiter)
                    ).build()
                    dynamicsProcessing = DynamicsProcessing(0, audioSessionId, cfg).apply {
                        // -1.5 dBFS 硬限幅保护入耳式耳机，防止突然刺耳爆音
                        val limiter = DynamicsProcessing.Limiter(
                            true,
                            true,
                            0,
                            2.0f,
                            45.0f,
                            4.0f,
                            -1.5f,
                            0.0f
                        )
                        setLimiterAllChannelsTo(limiter)
                    }
                }
            }
        }
        applyDspConfig(dspConfig)
    }

    fun applyDspConfig(dspConfig: AudioDspConfig) {
        applyPresetAndQuality(dspConfig.preset, dspConfig.qualityTier)
        applyNormalization(dspConfig.volumeNormalization)
    }

    private fun applyNormalization(enabled: Boolean) {
        runCatching {
            loudnessEnhancer?.let { le ->
                if (enabled) {
                    // 温和补偿偏小声源 +140 mB (+1.4 dB)，配合下方 Limiter 抹平跨源音量落差
                    le.setTargetGain(140)
                    le.enabled = true
                } else {
                    le.setTargetGain(0)
                    le.enabled = false
                }
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching {
                dynamicsProcessing?.enabled = enabled
            }
        }
    }

    private fun applyPresetAndQuality(preset: AudioEffectPreset, qualityTier: AudioQualityTier) {
        val eq = equalizer
        val bass = bassBoost
        val virt = virtualizer
        if (eq == null && bass == null && virt == null) return

        runCatching {
            val presetCurve = when (preset) {
                AudioEffectPreset.METRO_BASS -> floatArrayOf(0.55f, 0.35f, -0.05f, 0.15f, 0.25f)
                AudioEffectPreset.CLEAR_VOCAL -> floatArrayOf(-0.15f, 0.05f, 0.42f, 0.45f, 0.20f)
                AudioEffectPreset.NIGHT_WARM -> floatArrayOf(0.22f, 0.18f, 0.08f, -0.18f, -0.32f)
                AudioEffectPreset.PURE -> floatArrayOf(0f, 0f, 0f, 0f, 0f)
            }
            val qualityBias = when (qualityTier) {
                AudioQualityTier.DATA_SAVER -> floatArrayOf(0f, 0f, 0f, -0.12f, -0.22f)
                AudioQualityTier.STANDARD -> floatArrayOf(0f, 0f, 0f, 0f, 0f)
                AudioQualityTier.HIGH_HQ -> floatArrayOf(0.14f, 0.06f, 0.02f, 0.12f, 0.20f)
                AudioQualityTier.MASTER_SPATIAL -> floatArrayOf(0.22f, 0.10f, 0.08f, 0.24f, 0.34f)
            }
            val combinedCurve = FloatArray(5) { i ->
                (presetCurve[i] + qualityBias[i]).coerceIn(-0.85f, 0.85f)
            }
            val needEq = preset != AudioEffectPreset.PURE || qualityTier != AudioQualityTier.STANDARD

            eq?.let { e ->
                if (!needEq) {
                    e.enabled = false
                } else {
                    val bandCount = e.numberOfBands.toInt().coerceAtLeast(1)
                    val range = e.bandLevelRange
                    val minLvl = range[0].toInt()
                    val maxLvl = range[1].toInt()

                    for (band in 0 until bandCount) {
                        val pos = if (bandCount == 1) 0f else band.toFloat() / (bandCount - 1).toFloat()
                        val curveIdx = (pos * (combinedCurve.size - 1)).toInt().coerceIn(0, combinedCurve.lastIndex)
                        val ratio = combinedCurve[curveIdx]
                        val target = if (ratio >= 0f) {
                            (maxLvl * ratio).toInt()
                        } else {
                            (minLvl * -ratio).toInt()
                        }.coerceIn(minLvl, maxLvl)
                        e.setBandLevel(band.toShort(), target.toShort())
                    }
                    e.enabled = true
                }
            }

            bass?.let { b ->
                val baseStrength: Int = when (preset) {
                    AudioEffectPreset.METRO_BASS -> 580
                    AudioEffectPreset.NIGHT_WARM -> 220
                    AudioEffectPreset.CLEAR_VOCAL -> 0
                    AudioEffectPreset.PURE -> 0
                }
                val qualityBassBonus = when (qualityTier) {
                    AudioQualityTier.DATA_SAVER, AudioQualityTier.STANDARD -> 0
                    AudioQualityTier.HIGH_HQ -> 90
                    AudioQualityTier.MASTER_SPATIAL -> 180
                }
                val strength = (baseStrength + qualityBassBonus).coerceIn(0, 1000).toShort()
                if (strength > 0 && b.strengthSupported) {
                    b.setStrength(strength)
                    b.enabled = true
                } else {
                    b.enabled = false
                }
            }

            virt?.let { v ->
                val virtStrength: Short = when (qualityTier) {
                    AudioQualityTier.DATA_SAVER, AudioQualityTier.STANDARD -> 0
                    AudioQualityTier.HIGH_HQ -> 220
                    AudioQualityTier.MASTER_SPATIAL -> 720
                }
                if (virtStrength > 0 && v.strengthSupported) {
                    v.setStrength(virtStrength)
                    v.enabled = true
                } else {
                    v.enabled = false
                }
            }
        }
    }

    fun release() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        runCatching { loudnessEnhancer?.release() }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching { dynamicsProcessing?.release() }
        }
        equalizer = null
        bassBoost = null
        virtualizer = null
        loudnessEnhancer = null
        dynamicsProcessing = null
        currentSessionId = 0
    }
}
