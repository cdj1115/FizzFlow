# FizzFlow v1.0.0 Release R8 / ProGuard 保护规则

# 保护领域模型与 Room 实体
-keep class com.fizzflow.music.model.** { *; }
-keep class com.fizzflow.music.data.local.** { *; }

# 确保 Media3 HLS 与 OkHttp 动态反射工厂不被裁剪
-keep class androidx.media3.exoplayer.hls.HlsMediaSource$Factory {
    public <init>(androidx.media3.datasource.DataSource$Factory);
}
-keep class androidx.media3.datasource.okhttp.OkHttpDataSource$Factory { *; }

# 忽略 OkHttp 可选平台 TLS 提供方告警
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
