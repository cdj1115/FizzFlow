# 云汐音乐 (YunXi Music · FizzFlow)

一款专为上下班通勤场景设计的轻量、零广告 Android 音乐播放器（v1.3.0）：采用「沉浸式上下滑 + 360° 环绕光碟流光进度条」极简交互、60fps 旋转黑胶写真唱盘与封面动态取色流光背景，支持本地智能口味学习、24h 连续流行广播一键切换与「剪贴板 / 本地文件一键导源」开放架构。

## 核心特性（v1.3.0）

- **360° 环绕光碟流光进度条 & 极简旋转黑胶唱盘**：
  - 全屏单手上下滑动无缝切歌，双击红心收藏，进度条直接 **360° 顺时针环绕中央圆形光碟**（支持手指沿外圈圆环顺滑拖拽调节进度，无冗余文字遮挡）；
  - 60fps 丝滑旋转黑胶唱盘（暂停不回弹）与高清封面/写真照轮换，支持「极光暗夜」与「汽水莫兰迪」双背景风格及专辑封面动态流光染色；
  - 打开 App 按早/午/晚实时时段自动弹出贴心通勤问候。
- **15 种听歌模式抽屉 & 动态热歌轮换**：
  - 左侧滑出「听歌模式」抽屉：内置「流行模式 / 熟悉模式 / 新鲜模式」3 大主模式与「华语流行 / 抖音热曲 / 通勤必听 / 深夜 EMO / 国风雅韵 / DJ 电音」等 12 个场景频道；
  - 基于公开榜单 RSS 与热词抽样并发引擎，国内移动网络秒开，支持随时点击「换一批」刷新不重样歌单。
- **告别 30 秒 · 三位一体完整畅听（多源自由接入）**：
  - **首页一键「连续听」24h 华语流行广播**：内置 11 条实测秒连的正版华语/亚洲流行直播流（音乐之声、AsiaFM 亚洲音乐台、891 高清音乐台等），全程完整歌曲不中断，实时显示 ICY 播出曲目名；
  - **剪贴板 / 文件一键导源（MusicFree 风格契约）**：复制 JSON 配置口令、带查询参数的搜索接口、`.m3u` / `.json` 链接或多行音频直链列表即可一键导入，支持自动将 30 秒试听副歌替换为完整全曲；
  - **全曲自动置顶 &「只播完整全曲」开关**：自动优先排布手机本地 `MediaStore` 无损/MP3、WebDAV 网盘与 Navidrome 私有云完整歌曲，支持一键隐藏所有 30 秒试听片段。
- **逐行同步动态歌词 & 实时繁简转换（LRCLIB 开放词库）**：
  - 单击唱盘一键切换「唱盘 / 逐行滚动歌词」视图，支持歌词与歌名**自动繁转简**及歌词页一键实时切换「简体 / 原繁」；
  - 四级歌词加载管线（Room 本地缓存 → 同名 `.lrc` 歌词 → LRCLIB 跨繁简自动评分匹配 → 手动搜词绑定），30 秒副歌模式自动定位至中段副歌区。
- **本地无感口味学习 &「不感兴趣」屏蔽（零隐私上传）**：
  - 纯本地统计完播、红心收藏与 3 秒秒切行为，结合早高峰/日间/晚下班/深夜通勤时段自动优化热歌排序并混入偏爱歌手；
  - 发现页支持一键点击「不感兴趣（心碎图标）」跨音源拉黑歌曲并无缝切歌，随时可在「我的 → 不感兴趣黑名单」恢复。
- **原生通勤护航 & 实时耳机音效**：
  - 基于 AndroidX Media3（`ExoPlayer` + `OkHttp` + `HLS` + `MediaSessionService`），支持后台播放、系统锁屏媒体卡片、蓝牙/有线耳机按键切歌、拔耳机自动暂停、睡眠定时关闭；
  - 绑定系统原生 `Equalizer` 与 `BassBoost`，内置「原声直通 / 地铁低音增强 / 清澈华语人声 / 深夜柔和暖声」4 档实时 EQ 音效；
  - 支持本地模拟账号登录（手机号 / 微信 / QQ）与自定义相册头像裁剪。

## 技术栈

- **UI**：Kotlin 2.0 + Jetpack Compose (Material 3) + Coil + Palette 动态取色
- **播放内核**：AndroidX Media3 1.5 (`ExoPlayer`, `MediaSessionService`, `OkHttpDataSource`) + Android `audiofx` (`Equalizer`, `BassBoost`)
- **本地存储**：Room Database（收藏、歌单、最近播放、歌词缓存）+ Preferences DataStore
- **最低系统要求**：Android 8.0+ (`minSdk = 26`, `targetSdk = 35`)

## 本地构建

1. 安装 **JDK 17** 与 **Android SDK Platform 35 / Build-Tools 35.0.0**。
2. 在项目根目录执行：

```bash
# 编译 Debug 测试包
./gradlew testDebugUnitTest assembleDebug

# 编译 Release 正式压缩包（若配置了本地 keystore.properties 则自动使用正式签名）
./gradlew testReleaseUnitTest assembleRelease
```

> 如需使用自己的正式签名，可在项目根目录创建 `keystore.properties`（已被 `.gitignore` 忽略，不会提交到仓库）：
> ```properties
> storeFile=keystore/your-release.jks
> storePassword=your_store_password
> keyAlias=your_key_alias
> keyPassword=your_key_password
> ```
