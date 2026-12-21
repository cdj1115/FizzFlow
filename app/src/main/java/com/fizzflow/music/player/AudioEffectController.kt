package com.fizzflow.music.player

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import com.fizzflow.music.model.AudioEffectPreset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 全局实时听感总线：ViewModel 切换音效预设时零延迟通知后台播放服务生效。
 */
object AudioEffectBus {
    private val _preset = MutableStateFlow(AudioEffectPreset.PURE)
    val preset: StateFlow<AudioEffectPreset> = _preset.asStateFlow()

    fun update(newPreset: AudioEffectPreset) {
        _preset.value = newPreset
    }
}

/**
 * 原生 Android 通勤音效引擎（绑定 ExoPlayer 的独立 audioSessionId）：
 * 支持纯净原声、地铁重低音、清澈人声、深夜暖音 4 档实时 EQ / BassBoost 调音。
 */
class AudioEffectEngine {

    private var currentSessionId: Int = 0
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null

    fun attachAndApply(audioSessionId: Int, preset: AudioEffectPreset) {
        if (audioSessionId <= 0) return
        if (audioSessionId != currentSessionId) {
            release()
            currentSessionId = audioSessionId
            runCatching {
                equalizer = Equalizer(0, audioSessionId)
                bassBoost = BassBoost(0, audioSessionId)
            }
        }
        applyPreset(preset)
    }

    fun applyPreset(preset: AudioEffectPreset) {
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

                // 归一化 5 段曲线（单位：比例 -1.0 .. +1.0），自动适配任意频段数的机型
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
        equalizer = null
        bassBoost = null
        currentSessionId = 0
    }
}
