package com.fizzflow.music.model

/**
 * 左侧滑出抽屉「听歌模式」对应的全部主模式与场景九宫格。
 * 每一个模式都映射到真实的在线/私人/本地曲库，无广告占位项。
 */
enum class ListeningScene(
    val id: String,
    val label: String,
    val isPrimaryMode: Boolean,
    val audiusQueryPath: String? = null
) {
    // 3 大主模式（对应抽屉顶部大胶囊卡）
    POP_DEFAULT("pop_default", "流行模式", true, "v1/tracks/trending?genre=Pop&time=month&limit=25"),
    FAMILIAR("familiar", "熟悉模式", true, null),
    FRESH("fresh", "新鲜模式", true, "v1/tracks/trending?time=week&limit=25"),

    // 12 个通勤与情绪场景九宫格
    MANDOPOP("mandopop", "华语流行", false, "v1/tracks/search?query=mandopop&limit=25"),
    DOUYIN_HOT("douyin_hot", "抖音热曲", false, "v1/tracks/search?query=%E6%8A%96%E9%9F%B3&limit=25"),
    COMMUTE("commute", "通勤必听", false, "v1/tracks/trending?genre=Pop&time=week&limit=25"),
    DJ_EDM("dj_edm", "DJ 电音", false, "v1/tracks/trending?genre=Electronic&time=month&limit=25"),
    LATE_EMO("late_emo", "深夜 EMO", false, "v1/tracks/trending?genre=R%26B%2FSoul&time=month&limit=25"),
    SLEEP_CHILL("sleep_chill", "助眠轻音", false, "v1/tracks/trending?genre=Ambient&time=month&limit=25"),
    WORKOUT("workout", "动感健身", false, "v1/tracks/trending?genre=Hip-Hop%2FRap&time=month&limit=25"),
    CHILL_RELAX("chill_relax", "Chill 放松", false, "v1/tracks/search?query=lofi%20chill&limit=25"),
    HAPPY_TIME("happy_time", "快乐时光", false, "v1/tracks/search?query=happy%20pop&limit=25"),
    WESTERN_HITS("western_hits", "欧美热单", false, "v1/tracks/trending?genre=Pop&time=allTime&limit=25"),
    GUOFENG("guofeng", "国风雅韵", false, "v1/tracks/search?query=%E5%9B%BD%E9%A3%8E&limit=25"),
    PERSONAL_VAULT("personal_vault", "私人曲库", false, null);

    companion object {
        val primaryModes: List<ListeningScene> = entries.filter { it.isPrimaryMode }
        val gridScenes: List<ListeningScene> = entries.filterNot { it.isPrimaryMode }
    }
}

/**
 * 整体视觉底色氛围：支持「深邃暗黑流光」与「汽水柔和莫兰迪」一键切换。
 */
enum class BackgroundStyle(
    val id: String,
    val displayName: String,
    val subtitle: String
) {
    AURORA_DARK(
        id = "aurora_dark",
        displayName = "深邃暗黑流光",
        subtitle = "护眼深色基底 · 专辑封面动态微光"
    ),
    SODA_MORANDI(
        id = "soda_morandi",
        displayName = "汽水柔和莫兰迪",
        subtitle = "低饱和温暖柔色 · 通透轻盈观感"
    );

    companion object {
        fun fromId(id: String?): BackgroundStyle =
            entries.firstOrNull { it.id == id } ?: AURORA_DARK
    }
}
