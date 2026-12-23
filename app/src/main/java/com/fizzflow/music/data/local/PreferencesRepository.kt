package com.fizzflow.music.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.fizzflow.music.model.AudioEffectPreset
import com.fizzflow.music.model.AudioQualityTier
import com.fizzflow.music.model.AvatarPreset
import com.fizzflow.music.model.BackgroundStyle
import com.fizzflow.music.model.CustomSourceConfig
import com.fizzflow.music.model.LoginProvider
import com.fizzflow.music.model.PlaybackRepeatMode
import com.fizzflow.music.model.PlaybackVibePreset
import com.fizzflow.music.model.SubsonicConfig
import com.fizzflow.music.model.ThemePreset
import com.fizzflow.music.model.UserAccount
import com.fizzflow.music.model.UserPreferences
import com.fizzflow.music.model.WebDavConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

private val Context.cloudConfigDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "fizzflow_user_prefs",
    produceMigrations = { listOf(CloudPasswordMigration()) }
)
private val Context.userPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "yunxi_settings",
    produceMigrations = { listOf(PublicSettingsMigration(it.cloudConfigDataStore)) }
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val NICKNAME = stringPreferencesKey("nickname")
        val TAGLINE = stringPreferencesKey("tagline")
        val AVATAR_PRESET = stringPreferencesKey("avatar_preset")
        val CUSTOM_AVATAR_PATH = stringPreferencesKey("custom_avatar_path")
        val THEME_PRESET = stringPreferencesKey("theme_preset")
        val BACKGROUND_STYLE = stringPreferencesKey("background_style")
        val AUDIO_EFFECT = stringPreferencesKey("audio_effect")
        val PLAYBACK_VIBE = stringPreferencesKey("playback_vibe")
        val AUDIO_QUALITY_TIER = stringPreferencesKey("audio_quality_tier")
        val AUTO_PLAY_ON_LAUNCH = booleanPreferencesKey("auto_play_on_launch")
        val SMOOTH_AUDIO_FADE = booleanPreferencesKey("smooth_audio_fade")
        val VOLUME_NORMALIZATION = booleanPreferencesKey("volume_normalization")
        val BLUETOOTH_LYRICS = booleanPreferencesKey("bluetooth_lyrics")
        val DYNAMIC_COVER_GLOW = booleanPreferencesKey("dynamic_cover_glow")
        val AUTO_SIMPLIFY_CHINESE = booleanPreferencesKey("auto_simplify_chinese")
        val SMART_TASTE_RECOMMEND = booleanPreferencesKey("smart_taste_recommend")
        val ONLY_FULL_TRACKS = booleanPreferencesKey("only_full_tracks")
        val AUTO_RESUME = booleanPreferencesKey("auto_resume")
        val SHOW_DEMO_TRACKS = booleanPreferencesKey("show_demo_tracks")
        val MIN_DURATION_SEC = intPreferencesKey("min_duration_sec")
        val EXCLUDED_FOLDERS = stringSetPreferencesKey("excluded_folders")
        val REPEAT_MODE = stringPreferencesKey("repeat_mode")
        val LAST_SONG_ID = stringPreferencesKey("last_song_id")
        val LAST_POSITION_MS = longPreferencesKey("last_position_ms")
        val TOTAL_LISTEN_SEC = longPreferencesKey("total_listen_sec")
        val TOTAL_SONGS_PLAYED = intPreferencesKey("total_songs_played")

        val AUTH_LOGGED_IN = booleanPreferencesKey("auth_logged_in")
        val AUTH_PROVIDER = stringPreferencesKey("auth_provider")
        val AUTH_NAME = stringPreferencesKey("auth_name")
        val AUTH_IDENTIFIER = stringPreferencesKey("auth_identifier")
        val AUTH_LOGIN_TIME = longPreferencesKey("auth_login_time")
        val AUTH_AVATAR_URL = stringPreferencesKey("auth_avatar_url")
        val AUTH_TOKEN_SUMMARY = stringPreferencesKey("auth_token_summary")

        val CUSTOM_SRC_ENABLED = booleanPreferencesKey("custom_src_enabled")
        val CUSTOM_SRC_NAME = stringPreferencesKey("custom_src_name")
        val CUSTOM_SRC_PLAYLIST_URL = stringPreferencesKey("custom_src_playlist_url")
        val CUSTOM_SRC_SEARCH_TPL = stringPreferencesKey("custom_src_search_tpl")
        val CUSTOM_SRC_AUTO_UPGRADE = booleanPreferencesKey("custom_src_auto_upgrade")
    }

    private val publicPrefs = context.userPrefsDataStore.data.map { prefs ->
        UserPreferences(
            nickname = prefs[Keys.NICKNAME] ?: "",
            customTagline = prefs[Keys.TAGLINE] ?: "无广告 · 只属于你的通勤声场",
            avatarPreset = AvatarPreset.fromId(prefs[Keys.AVATAR_PRESET]),
            customAvatarPath = prefs[Keys.CUSTOM_AVATAR_PATH]?.takeIf { it.isNotBlank() },
            themePreset = ThemePreset.fromId(prefs[Keys.THEME_PRESET]),
            backgroundStyle = BackgroundStyle.fromId(prefs[Keys.BACKGROUND_STYLE]),
            audioEffectPreset = AudioEffectPreset.fromId(prefs[Keys.AUDIO_EFFECT]),
            playbackVibePreset = PlaybackVibePreset.fromId(prefs[Keys.PLAYBACK_VIBE]),
            audioQualityTier = AudioQualityTier.fromId(prefs[Keys.AUDIO_QUALITY_TIER]),
            autoPlayOnLaunch = prefs[Keys.AUTO_PLAY_ON_LAUNCH] ?: true,
            smoothAudioFade = prefs[Keys.SMOOTH_AUDIO_FADE] ?: true,
            volumeNormalization = prefs[Keys.VOLUME_NORMALIZATION] ?: true,
            bluetoothLyricsEnabled = prefs[Keys.BLUETOOTH_LYRICS] ?: true,
            dynamicCoverGlow = prefs[Keys.DYNAMIC_COVER_GLOW] ?: true,
            autoSimplifyChinese = prefs[Keys.AUTO_SIMPLIFY_CHINESE] ?: true,
            smartTasteRecommend = prefs[Keys.SMART_TASTE_RECOMMEND] ?: true,
            onlyFullTracks = prefs[Keys.ONLY_FULL_TRACKS] ?: false,
            autoResumeOnLaunch = prefs[Keys.AUTO_RESUME] ?: true,
            showDemoTracks = prefs[Keys.SHOW_DEMO_TRACKS] ?: true,
            minDurationSec = prefs[Keys.MIN_DURATION_SEC] ?: 30,
            excludedFolders = prefs[Keys.EXCLUDED_FOLDERS] ?: emptySet(),
            repeatMode = PlaybackRepeatMode.fromId(prefs[Keys.REPEAT_MODE]),
            lastPlayedSongId = prefs[Keys.LAST_SONG_ID],
            lastPlayedPositionMs = prefs[Keys.LAST_POSITION_MS] ?: 0L,
            totalListenSeconds = prefs[Keys.TOTAL_LISTEN_SEC] ?: 0L,
            totalSongsPlayed = prefs[Keys.TOTAL_SONGS_PLAYED] ?: 0,
            account = UserAccount(
                isLoggedIn = prefs[Keys.AUTH_LOGGED_IN] ?: false,
                provider = LoginProvider.fromId(prefs[Keys.AUTH_PROVIDER]),
                accountName = prefs[Keys.AUTH_NAME] ?: "",
                maskedIdentifier = prefs[Keys.AUTH_IDENTIFIER] ?: "",
                loginTimestampMs = prefs[Keys.AUTH_LOGIN_TIME] ?: 0L,
                avatarUrl = prefs[Keys.AUTH_AVATAR_URL] ?: "",
                authTokenSummary = prefs[Keys.AUTH_TOKEN_SUMMARY] ?: ""
            ),
            customSourceConfig = CustomSourceConfig(
                enabled = prefs[Keys.CUSTOM_SRC_ENABLED] ?: false,
                sourceName = prefs[Keys.CUSTOM_SRC_NAME] ?: "自定义音源",
                playlistUrl = prefs[Keys.CUSTOM_SRC_PLAYLIST_URL] ?: "",
                searchApiTemplate = prefs[Keys.CUSTOM_SRC_SEARCH_TPL] ?: "",
                autoUpgradePreviewToFull = prefs[Keys.CUSTOM_SRC_AUTO_UPGRADE] ?: true
            )
        )
    }

    private val cloudConfigs = context.cloudConfigDataStore.data.map { prefs ->
        val davPassword = CloudPasswords.device.read(CloudKeys.davPassword.name, prefs[CloudKeys.davPassword])
        val subPassword = CloudPasswords.device.read(CloudKeys.subPassword.name, prefs[CloudKeys.subPassword])
        WebDavConfig(
            enabled = prefs[CloudKeys.davEnabled] == true && davPassword != null,
            serverUrl = prefs[CloudKeys.davUrl].orEmpty(),
            username = prefs[CloudKeys.davUser].orEmpty(),
            password = davPassword.orEmpty(),
            musicSubPath = prefs[CloudKeys.davPath].orEmpty()
        ) to SubsonicConfig(
            enabled = prefs[CloudKeys.subEnabled] == true && subPassword != null,
            serverUrl = prefs[CloudKeys.subUrl].orEmpty(),
            username = prefs[CloudKeys.subUser].orEmpty(),
            password = subPassword.orEmpty()
        )
    }.distinctUntilChanged().flowOn(Dispatchers.IO)

    val preferencesFlow: Flow<UserPreferences> = combine(publicPrefs, cloudConfigs) { prefs, configs ->
        prefs.copy(webDavConfig = configs.first, subsonicConfig = configs.second)
    }

    suspend fun saveAccount(account: UserAccount) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.AUTH_LOGGED_IN] = account.isLoggedIn
            if (account.provider != null) {
                prefs[Keys.AUTH_PROVIDER] = account.provider.id
            } else {
                prefs.remove(Keys.AUTH_PROVIDER)
            }
            prefs[Keys.AUTH_NAME] = account.accountName.trim()
            prefs[Keys.AUTH_IDENTIFIER] = account.maskedIdentifier.trim()
            prefs[Keys.AUTH_LOGIN_TIME] = account.loginTimestampMs
            prefs[Keys.AUTH_AVATAR_URL] = account.avatarUrl.trim()
            prefs[Keys.AUTH_TOKEN_SUMMARY] = account.authTokenSummary.trim()
        }
    }

    suspend fun clearAccount() {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.AUTH_LOGGED_IN] = false
            prefs.remove(Keys.AUTH_PROVIDER)
            prefs[Keys.AUTH_NAME] = ""
            prefs[Keys.AUTH_IDENTIFIER] = ""
            prefs[Keys.AUTH_LOGIN_TIME] = 0L
            prefs[Keys.AUTH_AVATAR_URL] = ""
            prefs[Keys.AUTH_TOKEN_SUMMARY] = ""
        }
    }

    suspend fun updateProfile(nickname: String, tagline: String) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.NICKNAME] = nickname.trim()
            prefs[Keys.TAGLINE] = tagline.trim().ifEmpty { "无广告 · 只属于你的通勤声场" }
        }
    }

    suspend fun setAvatarPreset(preset: AvatarPreset) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.AVATAR_PRESET] = preset.id
            prefs.remove(Keys.CUSTOM_AVATAR_PATH)
        }
    }

    suspend fun setCustomAvatarPath(path: String) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.CUSTOM_AVATAR_PATH] = path
        }
    }

    suspend fun setThemePreset(preset: ThemePreset) {
        context.userPrefsDataStore.edit { it[Keys.THEME_PRESET] = preset.id }
    }

    suspend fun setBackgroundStyle(style: BackgroundStyle) {
        context.userPrefsDataStore.edit { it[Keys.BACKGROUND_STYLE] = style.id }
    }

    suspend fun setAudioEffectPreset(preset: AudioEffectPreset) {
        context.userPrefsDataStore.edit { it[Keys.AUDIO_EFFECT] = preset.id }
    }

    suspend fun setPlaybackVibePreset(preset: PlaybackVibePreset) {
        context.userPrefsDataStore.edit { it[Keys.PLAYBACK_VIBE] = preset.id }
    }

    suspend fun setAudioQualityTier(tier: AudioQualityTier) {
        context.userPrefsDataStore.edit { it[Keys.AUDIO_QUALITY_TIER] = tier.id }
    }

    suspend fun setAutoPlayOnLaunch(enabled: Boolean) {
        context.userPrefsDataStore.edit { it[Keys.AUTO_PLAY_ON_LAUNCH] = enabled }
    }

    suspend fun setSmoothAudioFade(enabled: Boolean) {
        context.userPrefsDataStore.edit { it[Keys.SMOOTH_AUDIO_FADE] = enabled }
    }

    suspend fun setVolumeNormalization(enabled: Boolean) {
        context.userPrefsDataStore.edit { it[Keys.VOLUME_NORMALIZATION] = enabled }
    }

    suspend fun setBluetoothLyricsEnabled(enabled: Boolean) {
        context.userPrefsDataStore.edit { it[Keys.BLUETOOTH_LYRICS] = enabled }
    }

    suspend fun setDynamicCoverGlow(enabled: Boolean) {
        context.userPrefsDataStore.edit { it[Keys.DYNAMIC_COVER_GLOW] = enabled }
    }

    suspend fun setAutoSimplifyChinese(enabled: Boolean) {
        context.userPrefsDataStore.edit { it[Keys.AUTO_SIMPLIFY_CHINESE] = enabled }
    }

    suspend fun setSmartTasteRecommend(enabled: Boolean) {
        context.userPrefsDataStore.edit { it[Keys.SMART_TASTE_RECOMMEND] = enabled }
    }

    suspend fun setOnlyFullTracks(enabled: Boolean) {
        context.userPrefsDataStore.edit { it[Keys.ONLY_FULL_TRACKS] = enabled }
    }

    suspend fun setAutoResume(enabled: Boolean) {
        context.userPrefsDataStore.edit { it[Keys.AUTO_RESUME] = enabled }
    }

    suspend fun setShowDemoTracks(enabled: Boolean) {
        context.userPrefsDataStore.edit { it[Keys.SHOW_DEMO_TRACKS] = enabled }
    }

    suspend fun setMinDurationSec(seconds: Int) {
        context.userPrefsDataStore.edit { it[Keys.MIN_DURATION_SEC] = seconds.coerceAtLeast(0) }
    }

    suspend fun toggleFolderExcluded(folderName: String) {
        context.userPrefsDataStore.edit { prefs ->
            val current = prefs[Keys.EXCLUDED_FOLDERS]?.toMutableSet() ?: mutableSetOf()
            if (current.contains(folderName)) current.remove(folderName) else current.add(folderName)
            prefs[Keys.EXCLUDED_FOLDERS] = current
        }
    }

    suspend fun setRepeatMode(mode: PlaybackRepeatMode) {
        context.userPrefsDataStore.edit { it[Keys.REPEAT_MODE] = mode.id }
    }

    suspend fun saveLastPlayback(songId: String, positionMs: Long) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.LAST_SONG_ID] = songId
            prefs[Keys.LAST_POSITION_MS] = positionMs.coerceAtLeast(0L)
        }
    }

    suspend fun addListenSeconds(deltaSec: Long) {
        if (deltaSec <= 0L) return
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.TOTAL_LISTEN_SEC] = (prefs[Keys.TOTAL_LISTEN_SEC] ?: 0L) + deltaSec
        }
    }

    suspend fun incrementSongsPlayed() {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.TOTAL_SONGS_PLAYED] = (prefs[Keys.TOTAL_SONGS_PLAYED] ?: 0) + 1
        }
    }

    suspend fun saveWebDavConfig(config: WebDavConfig) {
        context.cloudConfigDataStore.edit { prefs ->
            prefs[CloudKeys.davEnabled] = config.enabled
            prefs[CloudKeys.davUrl] = config.serverUrl.trim()
            prefs[CloudKeys.davUser] = config.username.trim()
            prefs.storePassword(CloudKeys.davPassword, config.password)
            prefs[CloudKeys.davPath] = config.musicSubPath.trim()
        }
    }

    suspend fun saveSubsonicConfig(config: SubsonicConfig) {
        context.cloudConfigDataStore.edit { prefs ->
            prefs[CloudKeys.subEnabled] = config.enabled
            prefs[CloudKeys.subUrl] = config.serverUrl.trim()
            prefs[CloudKeys.subUser] = config.username.trim()
            prefs.storePassword(CloudKeys.subPassword, config.password)
        }
    }

    private fun MutablePreferences.storePassword(key: Preferences.Key<String>, password: String) {
        if (password.isEmpty()) remove(key) else this[key] = CloudPasswords.device.seal(key.name, password)
    }

    suspend fun saveCustomSourceConfig(config: CustomSourceConfig) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.CUSTOM_SRC_ENABLED] = config.enabled
            prefs[Keys.CUSTOM_SRC_NAME] = config.sourceName.trim().ifEmpty { "自定义音源" }
            prefs[Keys.CUSTOM_SRC_PLAYLIST_URL] = config.playlistUrl.trim()
            prefs[Keys.CUSTOM_SRC_SEARCH_TPL] = config.searchApiTemplate.trim()
            prefs[Keys.CUSTOM_SRC_AUTO_UPGRADE] = config.autoUpgradePreviewToFull
        }
    }
}
