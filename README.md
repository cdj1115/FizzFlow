# 沿听

沿听是一款 Android 音乐播放器，支持本地音乐、WebDAV、Navidrome/Subsonic、在线曲目和直播电台。原名「云汐音乐」，从 1.6.0 起使用新名称和图标。支持 Android 8.0 及以上版本。

[下载沿听 v1.7.0 安装包](https://github.com/cdj1115/FizzFlow/releases/download/v1.7.0/Yanting-v1.7.0-release.apk) · [查看版本记录](https://github.com/cdj1115/FizzFlow/releases)

<p>
  <img src="docs/screenshots/discover.png" width="30%" alt="发现页，显示早高峰的微光的唱片封面和播放控件">
  <img src="docs/screenshots/library.png" width="30%" alt="曲库页，显示按来源搜索、歌曲列表与迷你播放器">
  <img src="docs/screenshots/profile.png" width="30%" alt="我的页面，显示播放偏好、音源与外观设置">
</p>

以上为应用界面使用示例数据渲染的预览。

## 播放与曲库

- **发现**以当前曲目的封面铺成一张音乐海报，歌名和播放控件叠在渐暗的画面上。上下滑动切歌，轻点封面查看逐行歌词，双击收藏。底部可以拖动进度、切歌或打开队列。直播电台显示直播状态。
- **曲库**可以横滑推荐封面挑歌，也可以按来源查找歌曲，管理收藏、歌单和最近播放，筛选手机音乐文件夹。在曲库里换一批推荐时，当前歌曲会继续播放。切换到曲库或「我的」后，底部保留正在播放的歌曲、播放按钮和队列入口。
- **我的**展示听歌时长、曲目数和收藏数，可按组管理账号、外观、播放偏好和私有音源。默认主题采用炭黑、暖白和落日橙，也可以选择其他配色或纯黑背景。
- **歌词**支持同名 LRC 文件、在线匹配和手动搜索，可调整单曲时间偏移，切换繁简显示。
- **通勤播放**支持睡眠定时、音效和音质选择、锁屏控制、网络播放缓存，以及按设置恢复上次播放。在线曲目的可用性和音质取决于音源。

## 从旧版升级

已安装项目正式版的用户可直接覆盖安装。收藏和歌单沿用原来的数据库。1.5.0 及更早版本可能只记录了曲目 ID，旧条目重新出现在相应音源后会补齐歌曲信息。

本机账号在设备上验证。「体验演示」使用 DummyJSON 的公开演示账号，私有音源凭据由 Android Keystore 保护。

## 本地构建

安装 JDK 17、Android SDK Platform 35 和 Build-Tools 35.0.0。在项目根目录运行以下命令（Windows 使用 `gradlew.bat`）。

```sh
./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest :app:lintRelease :app:assembleRelease
```

APK 位于 `app/build/outputs/apk/release/`。发布自己的签名版本时，在本机的 `keystore.properties` 配置 `storeFile`、`storePassword`、`keyAlias` 和 `keyPassword`。缺少正式签名文件时，项目会使用调试签名。

应用使用 Kotlin、Jetpack Compose、Media3、Room 和 Preferences DataStore。
