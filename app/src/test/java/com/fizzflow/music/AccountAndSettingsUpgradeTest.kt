package com.fizzflow.music

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.preferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import com.fizzflow.music.data.auth.RealAuthRepository
import com.fizzflow.music.data.local.CloudKeys
import com.fizzflow.music.data.local.CloudPasswordMigration
import com.fizzflow.music.data.local.CloudPasswords
import com.fizzflow.music.data.local.FizzFlowDao
import com.fizzflow.music.data.local.PublicSettingsMigration
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.lang.reflect.Proxy
import javax.crypto.KeyGenerator

class AccountAndSettingsUpgradeTest {
    @Test
    fun cloudCredentialsSurviveStorageRoundTripAndRequireTheDeviceKey() {
        val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        val field = CloudKeys.davPassword.name
        val encrypted = CloudPasswords { key }.seal(field, "网盘 test password")
        assertNotEquals("网盘 test password", encrypted)
        assertEquals("网盘 test password", CloudPasswords { key }.read(field, encrypted))
        assertNull(CloudPasswords { null }.read(field, encrypted))
        assertEquals("", CloudPasswords { null }.read(field, null))
    }

    @Test
    fun unknownLocalAccountStaysOfflineAndDemoOnlyUsesItsOwnCredentials() = runTest {
        val requests = mutableListOf<JSONObject>()
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            val buffer = Buffer()
            requireNotNull(request.body).writeTo(buffer)
            requests += JSONObject(buffer.readUtf8())
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(401)
                .message("Test response").body("{}".toResponseBody("application/json".toMediaType())).build()
        }.build()
        val dao = Proxy.newProxyInstance(FizzFlowDao::class.java.classLoader,
            arrayOf(FizzFlowDao::class.java)) { _, method, _ ->
            check(method.name == "getRegisteredAccount")
            null
        } as FizzFlowDao
        val auth = RealAuthRepository(dao, client)
        assertTrue(auth.loginWithJwtAccount("mistyped.local", "local-fixture").isFailure)
        assertTrue(requests.isEmpty())
        assertTrue(auth.loginWithDemoAccount().isFailure)
        val demo = requests.single()
        assertEquals("emilys", demo.getString("username"))
        assertEquals("emilyspass", demo.getString("password"))
    }

    @Test
    fun upgradeKeepsCloudLoginsPrivateAndPreservesPlaybackAndProfile() = runTest {
        val nickname = stringPreferencesKey("nickname")
        val lastSong = stringPreferencesKey("last_song_id")
        val oldData = preferencesOf(CloudKeys.legacyDavPassword to "test-dav", CloudKeys.legacySubPassword to "test-sub",
            CloudKeys.davUrl to "https://music.example", CloudKeys.davEnabled to true,
            nickname to "original", lastSong to "song42")
        val migration = CloudPasswordMigration { field, _ -> "protected/$field" }
        assertTrue(migration.shouldMigrate(oldData))
        val upgraded = migration.migrate(oldData)
        assertFalse(migration.shouldMigrate(upgraded))
        assertEquals("protected/webdav_password_sealed", upgraded[CloudKeys.davPassword])
        assertEquals("protected/subsonic_password_sealed", upgraded[CloudKeys.subPassword])
        val oldStore = object : DataStore<Preferences> {
            override val data = MutableStateFlow(upgraded)
            override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences =
                transform(data.value).also { data.value = it }
        }
        val split = PublicSettingsMigration(oldStore)
        assertTrue(split.shouldMigrate(emptyPreferences()))
        val public = split.migrate(preferencesOf(nickname to "restored profile"))
        assertEquals("restored profile", public[nickname])
        assertEquals("song42", public[lastSong])
        assertTrue(public.asMap().keys.none { it in CloudKeys.privateKeys })
        split.cleanUp()
        assertFalse(split.shouldMigrate(public))
        assertEquals(true, oldStore.data.value[CloudKeys.davEnabled])
        assertEquals("https://music.example", oldStore.data.value[CloudKeys.davUrl])
        assertEquals(null, oldStore.data.value[nickname])
    }

    @Test
    fun interruptedPasswordMigrationCanRetryWithBothOriginalPasswords() = runTest {
        val old = preferencesOf(CloudKeys.legacyDavPassword to "test-dav", CloudKeys.legacySubPassword to "test-sub")
        val interrupted = CloudPasswordMigration { field, _ ->
            if (field == CloudKeys.subPassword.name) error("unavailable")
            "sealed"
        }
        assertTrue(runCatching { interrupted.migrate(old) }.isFailure)
        assertEquals("test-dav", old[CloudKeys.legacyDavPassword])
        assertEquals("test-sub", old[CloudKeys.legacySubPassword])
    }
}
