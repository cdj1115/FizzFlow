package com.fizzflow.music.model

import java.util.Calendar

enum class ThemePreset(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val primaryArgb: Long,
    val secondaryArgb: Long,
    val backgroundArgb: Long
) {
    SUNSET(
        id = "sunset",
        displayName = "落日橙",
        subtitle = "炭黑与暖白",
        primaryArgb = 0xFFFF8352,
        secondaryArgb = 0xFFE2B89F,
        backgroundArgb = 0xFF151513
    ),
    SODA_AURORA(
        id = "soda_aurora",
        displayName = "汽水极光青",
        subtitle = "清透流光 · 通勤推荐",
        primaryArgb = 0xFF00F5B8,
        secondaryArgb = 0xFF0EA5E9,
        backgroundArgb = 0xFF071218
    ),
    MIDNIGHT_VIOLET(
        id = "midnight_violet",
        displayName = "暮夜霓虹紫",
        subtitle = "晚通勤微醺氛围",
        primaryArgb = 0xFFC084FC,
        secondaryArgb = 0xFFF472B6,
        backgroundArgb = 0xFF10091B
    ),
    VINYL_AMBER(
        id = "vinyl_amber",
        displayName = "黑胶琥珀金",
        subtitle = "低饱和复古暖光",
        primaryArgb = 0xFFFBBF24,
        secondaryArgb = 0xFFFB7185,
        backgroundArgb = 0xFF150E08
    ),
    OLED_PURE(
        id = "oled_pure",
        displayName = "OLED 极简纯黑",
        subtitle = "极致省电 · 纯粹留白",
        primaryArgb = 0xFFF8FAFC,
        secondaryArgb = 0xFF64748B,
        backgroundArgb = 0xFF000000
    );

    companion object {
        // Old default theme IDs and first launches both use the current brand palette.
        fun fromId(id: String?): ThemePreset = entries.firstOrNull { it.id == id } ?: SUNSET
    }
}

enum class PlaybackRepeatMode(val id: String, val label: String) {
    SEQUENTIAL("sequential", "列表循环"),
    REPEAT_ONE("repeat_one", "单曲循环"),
    SHUFFLE("shuffle", "随机播放");

    fun next(): PlaybackRepeatMode = when (this) {
        SEQUENTIAL -> REPEAT_ONE
        REPEAT_ONE -> SHUFFLE
        SHUFFLE -> SEQUENTIAL
    }

    companion object {
        fun fromId(id: String?): PlaybackRepeatMode = entries.firstOrNull { it.id == id } ?: SEQUENTIAL
    }
}

enum class LoginProvider(val id: String, val label: String, val brandColorArgb: Long) {
    GITHUB("github", "GitHub", 0xFF8B5CF6),
    JWT_ACCOUNT("jwt_account", "沿听账号", 0xFFFF8352),
    WECHAT("wechat", "微信", 0xFF07C160),
    QQ("qq", "QQ", 0xFF12B7F5),
    PHONE("phone", "手机号", 0xFF00F5B8);

    companion object {
        fun fromId(id: String?): LoginProvider? = entries.firstOrNull { it.id == id }
    }
}

/**
 * 四档真实听感音质（联动：音源码率优选 + ExoPlayer maxAudioBitrate + 原生 DSP 声场引擎）。
 */
enum class AudioQualityTier(
    val id: String,
    val displayName: String,
    val shortBadge: String,
    val subtitle: String,
    val maxBitrateBps: Int,
    val requiresLogin: Boolean = false
) {
    DATA_SAVER(
        id = "data_saver",
        displayName = "省流标准",
        shortBadge = "64K",
        subtitle = "通勤弱网秒开，节省流量并柔化高频毛刺",
        maxBitrateBps = 64_000,
        requiresLogin = false
    ),
    STANDARD(
        id = "standard",
        displayName = "均衡流畅",
        shortBadge = "128K",
        subtitle = "还原自然平衡听感，日常耳机与外放皆宜",
        maxBitrateBps = 128_000,
        requiresLogin = false
    ),
    HIGH_HQ(
        id = "high_hq",
        displayName = "HQ 臻品",
        shortBadge = "320K",
        subtitle = "优先直连高码率源，轻度开启声场与空气感",
        maxBitrateBps = 320_000,
        requiresLogin = false
    ),
    MASTER_SPATIAL(
        id = "master_spatial",
        displayName = "母带全景",
        shortBadge = "母带",
        subtitle = "直连最高码率 + 环绕声场 Virtualizer（登录免费解锁）",
        maxBitrateBps = Int.MAX_VALUE,
        requiresLogin = true
    );

    companion object {
        fun fromId(id: String?): AudioQualityTier = entries.firstOrNull { it.id == id } ?: HIGH_HQ
    }
}

/**
 * 内置精选氛围头像（用户也可从手机相册任意挑选真实照片作为自定义头像）。
 */
enum class AvatarPreset(val id: String, val label: String) {
    METRO_DUSK("metro_dusk", "雨窗地铁"),
    COASTAL_SUNSET("coastal_sunset", "海边落日"),
    GOLDEN_ROOFTOP("golden_rooftop", "天台夕阳"),
    MIDNIGHT_NEON("midnight_neon", "霓虹雨夜"),
    WARM_CAFE("warm_cafe", "暖阳咖啡"),
    FIZZ_LOGO("fizz_logo", "沿听标志");

    companion object {
        fun fromId(id: String?): AvatarPreset = entries.firstOrNull { it.id == id } ?: METRO_DUSK
    }
}

/**
 * 通勤耳机实时听感预设（由 Android 原生 Equalizer + BassBoost 真实驱动生效）。
 */
enum class AudioEffectPreset(
    val id: String,
    val displayName: String,
    val shortBadge: String,
    val subtitle: String
) {
    PURE("pure", "纯净原声", "原声", "无额外染色，还原音乐原始细节"),
    METRO_BASS("metro_bass", "地铁重低音", "重低音", "增强低频下潜与弹力，对抗地铁环境底噪"),
    CLEAR_VOCAL("clear_vocal", "清澈人声", "人声", "突出华语人声质感与吐字清晰度"),
    NIGHT_WARM("night_warm", "深夜暖音", "深夜", "柔化高频毛刺，晚间聆听久听不累耳");

    fun next(): AudioEffectPreset = when (this) {
        PURE -> METRO_BASS
        METRO_BASS -> CLEAR_VOCAL
        CLEAR_VOCAL -> NIGHT_WARM
        NIGHT_WARM -> PURE
    }

    companion object {
        fun fromId(id: String?): AudioEffectPreset = entries.firstOrNull { it.id == id } ?: PURE
    }
}

/**
 * 抖音风倍速与升降调氛围预设（基于 ExoPlayer 原生 DSP PlaybackParameters 实时无损驱动）。
 */
enum class PlaybackVibePreset(
    val id: String,
    val displayName: String,
    val shortBadge: String,
    val subtitle: String,
    val speed: Float,
    val pitch: Float
) {
    ORIGINAL(
        id = "original",
        displayName = "1.0x 原速原调",
        shortBadge = "1.0x",
        subtitle = "忠实还原母带原始节奏与人声音高",
        speed = 1.0f,
        pitch = 1.0f
    ),
    SLOWED_MOOD(
        id = "slowed_mood",
        displayName = "0.85x 微醺降调",
        shortBadge = "0.85x降调",
        subtitle = "抖音热门 Slowed 氛围，人声更深情醇厚",
        speed = 0.86f,
        pitch = 0.88f
    ),
    GENTLE_SLOW(
        id = "gentle_slow",
        displayName = "0.92x 舒缓慢放",
        shortBadge = "0.92x",
        subtitle = "放缓节奏但保持歌手原调，晚间放松不累耳",
        speed = 0.92f,
        pitch = 1.0f
    ),
    BRISK_COMMUTE(
        id = "brisk_commute",
        displayName = "1.12x 元气通勤",
        shortBadge = "1.12x",
        subtitle = "早高峰轻快步频，提速不变调",
        speed = 1.12f,
        pitch = 1.0f
    ),
    NIGHTCORE_UP(
        id = "nightcore_up",
        displayName = "1.20x 律动升调",
        shortBadge = "1.2x升调",
        subtitle = "Nightcore 电音活力感，适合运动健身",
        speed = 1.18f,
        pitch = 1.12f
    );

    companion object {
        fun fromId(id: String?): PlaybackVibePreset = entries.firstOrNull { it.id == id } ?: ORIGINAL
    }
}

data class UserAccount(
    val isLoggedIn: Boolean = false,
    val provider: LoginProvider? = null,
    val accountName: String = "",
    val maskedIdentifier: String = "",
    val loginTimestampMs: Long = 0L,
    val avatarUrl: String = "",
    val authTokenSummary: String = ""
) {
    companion object {
        private val chinaMobileRegex = Regex("""^1[3-9]\d{9}$""")

        fun isValidChinaPhone(phone: String): Boolean = chinaMobileRegex.matches(phone.trim())

        fun maskPhone(phone: String): String {
            val clean = phone.trim()
            return if (clean.length == 11) {
                "${clean.take(3)}****${clean.takeLast(4)}"
            } else {
                clean
            }
        }
    }
}

data class WebDavConfig(
    val enabled: Boolean = false,
    val serverUrl: String = "",
    val username: String = "",
    val password: String = "",
    val musicSubPath: String = ""
) {
    val isConfigured: Boolean get() = enabled && serverUrl.isNotBlank()
}

data class SubsonicConfig(
    val enabled: Boolean = false,
    val serverUrl: String = "",
    val username: String = "",
    val password: String = ""
) {
    val isConfigured: Boolean
        get() = enabled && serverUrl.isNotBlank() && username.isNotBlank() && password.isNotBlank()
}

/**
 * 借鉴 GitHub MusicFree 的「播放器与音源契约解耦」配置：
 * - playlistUrl: 在线 M3U / M3U8 / 标准 JSON 歌单订阅直链
 * - searchApiTemplate: 自定义 JSON 搜索契约接口（如 https://your-api.example.com/search?q={query}），支持自动同名换全曲
 */
data class CustomSourceConfig(
    val enabled: Boolean = false,
    val sourceName: String = "自定义音源",
    val playlistUrl: String = "",
    val searchApiTemplate: String = "",
    val autoUpgradePreviewToFull: Boolean = true
) {
    val hasPlaylist: Boolean get() = enabled && playlistUrl.isNotBlank()
    val hasSearchApi: Boolean get() = enabled && searchApiTemplate.contains("{query}")
    val isConfigured: Boolean get() = hasPlaylist || hasSearchApi
}

data class UserPreferences(
    val nickname: String = "",
    val customTagline: String = "无广告 · 只属于你的通勤声场",
    val avatarPreset: AvatarPreset = AvatarPreset.METRO_DUSK,
    val customAvatarPath: String? = null,
    val themePreset: ThemePreset = ThemePreset.SUNSET,
    val backgroundStyle: BackgroundStyle = BackgroundStyle.AURORA_DARK,
    val audioEffectPreset: AudioEffectPreset = AudioEffectPreset.PURE,
    val playbackVibePreset: PlaybackVibePreset = PlaybackVibePreset.ORIGINAL,
    val audioQualityTier: AudioQualityTier = AudioQualityTier.HIGH_HQ,
    val autoPlayOnLaunch: Boolean = true,
    val smoothAudioFade: Boolean = true,
    val volumeNormalization: Boolean = true,
    val bluetoothLyricsEnabled: Boolean = true,
    val dynamicCoverGlow: Boolean = true,
    val autoSimplifyChinese: Boolean = true,
    val smartTasteRecommend: Boolean = true,
    val onlyFullTracks: Boolean = false,
    val autoResumeOnLaunch: Boolean = true,
    val showDemoTracks: Boolean = true,
    val minDurationSec: Int = 30,
    val excludedFolders: Set<String> = emptySet(),
    val repeatMode: PlaybackRepeatMode = PlaybackRepeatMode.SEQUENTIAL,
    val lastPlayedSongId: String? = null,
    val lastPlayedPositionMs: Long = 0L,
    val totalListenSeconds: Long = 0L,
    val totalSongsPlayed: Int = 0,
    val account: UserAccount = UserAccount(),
    val webDavConfig: WebDavConfig = WebDavConfig(),
    val subsonicConfig: SubsonicConfig = SubsonicConfig(),
    val customSourceConfig: CustomSourceConfig = CustomSourceConfig()
) {
    fun effectiveDisplayName(): String {
        return nickname.trim()
            .ifEmpty { account.accountName.trim() }
    }

    fun formattedListenMinutes(): String {
        val mins = (totalListenSeconds / 60L).coerceAtLeast(0L)
        return when {
            mins >= 60L -> "${mins / 60}h${mins % 60}m"
            else -> "${mins}m"
        }
    }

    fun buildGreeting(hourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)): String {
        val period = timePeriodSalutation(hourOfDay)
        val cleanName = effectiveDisplayName()
        return if (cleanName.isNotEmpty()) {
            "$period，$cleanName"
        } else {
            when (hourOfDay) {
                in 5..8 -> "早上好，戴上耳机出发吧"
                in 9..11 -> "上午好，听首好歌提提神"
                in 12..13 -> "中午好，午间放松片刻"
                in 14..17 -> "下午好，进入专注节奏"
                in 18..21 -> "晚上好，把喧嚣留给车窗外"
                else -> "夜深了，伴你安静听歌"
            }
        }
    }

    fun buildLaunchGreetingToast(hourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)): String {
        val period = timePeriodSalutation(hourOfDay)
        val namePart = effectiveDisplayName().takeIf { it.isNotEmpty() }?.let { "，$it" }.orEmpty()
        val tail = when (hourOfDay) {
            in 5..8 -> "！戴上耳机开启今天的好心情"
            in 9..11 -> "！为你换上新鲜流行歌"
            in 12..13 -> "！午休片刻听首歌放松一下"
            in 14..17 -> "！愿旋律陪你度过轻松午后"
            in 18..21 -> "！下班路上让好歌陪你回家"
            else -> "！安静听歌，记得早点休息"
        }
        return "$period$namePart$tail"
    }

    companion object {
        fun timePeriodSalutation(hourOfDay: Int): String = when (hourOfDay) {
            in 5..8 -> "早上好"
            in 9..11 -> "上午好"
            in 12..13 -> "中午好"
            in 14..17 -> "下午好"
            in 18..21 -> "晚上好"
            else -> "夜深了"
        }
    }
}
