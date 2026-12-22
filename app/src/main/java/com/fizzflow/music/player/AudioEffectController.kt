package com.fizzflow.music.player

import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.os.Build
import com.fizzflow.music.model.AudioEffectPreset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AudioDspConfig(
    val preset: AudioEffectPreset = AudioEffectPreset.PURE,
    val volumeNormalization: Boolean = true
)

/**
 * 全局实时听感与响度均衡总线：ViewModel 切换音效或响度均衡开关时零延迟通知后台播放服务生效。
 */
object AudioEffectBus {
    private val _config = MutableStateFlow(AudioDspConfig())
    val config: StateFlow<AudioDspConfig> = _config.asStateFlow()

    fun update(
        newPreset: AudioEffectPreset = _config.value.preset,
        volumeNormalization: Boolean = _config.value.volumeNormalization
    ) {
        _config.value = AudioDspConfig(newPreset, volumeNormalization)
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
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var dynamicsProcessing: DynamicsProcessing? = null

    fun attachAndApply(audioSessionId: Int, dspConfig: AudioDspConfig) {
        if (audioSessionId <= 0) return
        if (audioSessionId != currentSessionId) {
            release()
            currentSessionId = audioSessionId
            runCatching { equalizer = Equalizer(0, audioSessionId) }
            runCatching { bassBoost = BassBoost(0, audioSessionId) }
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
        applyPreset(dspConfig.preset)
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

    private fun applyPreset(preset: AudioEffectPreset) {
        val eq = equalizer
        val bass = bassBoost
        if (eq == null && bass == null) return

        runCatching {
            if (preset == AudioEffectPreset.PURE) {
                eq?.enabled = false
                bass?.enabled = false
                return
            }

            eq?.let { e ->
                val bandCount = e.numberOfBands.toInt().coerceAtLeast(1)
                val range = e.bandLevelRange
                val minLvl = range[0].toInt()
                val maxLvl = range[1].toInt()

                val curve = when (preset) {
                    AudioEffectPreset.METRO_BASS -> floatArrayOf(0.55f, 0.35f, -0.05f, 0.15f, 0.25f)
                    AudioEffectPreset.CLEAR_VOCAL -> floatArrayOf(-0.15f, 0.05f, 0.42f, 0.45f, 0.20f)
                    AudioEffectPreset.NIGHT_WARM -> floatArrayOf(0.22f, 0.18f, 0.08f, -0.18f, -0.32f)
                    AudioEffectPreset.PURE -> floatArrayOf(0f, 0f, 0f, 0f, 0f)
                }

                for (band in 0 until bandCount) {
                    val pos = if (bandCount == 1) 0f else band.toFloat() / (bandCount - 1).toFloat()
                    val curveIdx = (pos * (curve.size - 1)).toInt().coerceIn(0, curve.lastIndex)
                    val ratio = curve[curveIdx]
                    val target = if (ratio >= 0f) {
                        (maxLvl * ratio).toInt()
                    } else {
                        (minLvl * -ratio).toInt()
                    }.coerceIn(minLvl, maxLvl)
                    e.setBandLevel(band.toShort(), target.toShort())
                }
                e.enabled = true
            }

            bass?.let { b ->
                val strength: Short = when (preset) {
                    AudioEffectPreset.METRO_BASS -> 580
                    AudioEffectPreset.NIGHT_WARM -> 220
                    AudioEffectPreset.CLEAR_VOCAL -> 0
                    AudioEffectPreset.PURE -> 0
                }
                if (strength > 0 && b.strengthSupported) {
                    b.setStrength(strength)
                    b.enabled = true
                } else {
                    b.enabled = false
                }
            }
        }
    }

    fun release() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { loudnessEnhancer?.release() }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching { dynamicsProcessing?.release() }
        }
        equalizer = null
        bassBoost = null
        loudnessEnhancer = null
        dynamicsProcessing = null
        currentSessionId = 0
    }
}
