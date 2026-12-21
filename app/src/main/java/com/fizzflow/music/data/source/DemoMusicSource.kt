package com.fizzflow.music.data.source

import android.content.Context
import com.fizzflow.music.R
import com.fizzflow.music.model.Song
import com.fizzflow.music.model.SourceType

/**
 * 开箱即用的 3 首内置轻氛围演示曲目，配高饱和流光封面与同步 LRC 歌词。
 * 装机后即便手机暂未导入本地音频，也能立刻体验上下滑切歌、动态取色与滚动歌词。
 */
class DemoMusicSource(private val context: Context) : MusicSource {

    override val sourceType: SourceType = SourceType.DEMO
    override val displayName: String = "内置示例曲库"

    fun loadSongsBlockingSafe(): List<Song> = buildDemoList()

    override suspend fun loadSongs(): List<Song> = buildDemoList()

    private fun buildDemoList(): List<Song> {
        val pkg = context.packageName
        return listOf(
            Song(
                id = "demo_morning_commute",
                title = "早高峰的微光",
                artist = "微泡声场 · 极光 Lo-Fi",
                album = "早安通勤集",
                durationMs = 24_000L,
                mediaUri = "android.resource://$pkg/${R.raw.demo_morning_commute}",
                artworkUri = "android.resource://$pkg/${R.drawable.cover_morning_commute}",
                folderName = "内置演示",
                formatBadge = "DEMO WAV",
                sourceType = SourceType.DEMO,
                dateAddedSec = 3L,
                inlineLyrics = """
                    [00:00.00]微泡音乐 · 早安通勤频道
                    [00:02.60]清晨的第一束光 落在耳机微亮边缘
                    [00:06.20]关掉人群的喧嚣 只留下清澈的鼓点
                    [00:10.00]上下轻滑换一首心情
                    [00:13.80]双击屏幕 把此刻偏爱收进口袋
                    [00:17.50]零广告 无打扰 属于你的专属声场
                    [00:21.20]戴好耳机 今天也要轻松出发
                """.trimIndent()
            ),
            Song(
                id = "demo_midnight_metro",
                title = "穿城地铁 22:15",
                artist = "微泡声场 · 暮夜 Synth",
                album = "下班放空录",
                durationMs = 24_000L,
                mediaUri = "android.resource://$pkg/${R.raw.demo_midnight_metro}",
                artworkUri = "android.resource://$pkg/${R.drawable.cover_midnight_metro}",
                folderName = "内置演示",
                formatBadge = "DEMO WAV",
                sourceType = SourceType.DEMO,
                dateAddedSec = 2L,
                inlineLyrics = """
                    [00:00.00]穿城地铁 22:15 · 暮夜霓虹流光
                    [00:02.80]车窗外流动的灯火 像融化在夜色里的星轨
                    [00:06.80]把白天的疲惫 交回给缓慢呼吸的合成器
                    [00:10.80]没有会员弹窗 也没有突然灰掉的歌单
                    [00:14.80]哪怕驶入没有信号的地下隧道
                    [00:18.50]本地与私人曲库 依然在你耳边流畅响起
                    [00:21.50]晚风正好 慢慢回家
                """.trimIndent()
            ),
            Song(
                id = "demo_rainy_vinyl",
                title = "雨窗与黑胶",
                artist = "微泡声场 · 暖金爵士",
                album = "琥珀慢时光",
                durationMs = 24_000L,
                mediaUri = "android.resource://$pkg/${R.raw.demo_rainy_vinyl}",
                artworkUri = "android.resource://$pkg/${R.drawable.cover_rainy_vinyl}",
                folderName = "内置演示",
                formatBadge = "DEMO WAV",
                sourceType = SourceType.DEMO,
                dateAddedSec = 1L,
                inlineLyrics = """
                    [00:00.00]雨窗与黑胶 · 琥珀暖光模式
                    [00:03.00]细雨敲在玻璃上 节奏慢慢放缓下来
                    [00:07.00]单击封面 可以在纯净大图与滚动歌词间切换
                    [00:11.20]到「曲库」授权并扫描你的手机音频
                    [00:15.20]或者前往「我的」定制你的专属昵称与主题色
                    [00:19.20]这是一款只为你留白的私人播放器
                    [00:22.00]愿每段路程都有好歌相伴
                """.trimIndent()
            )
        )
    }
}
