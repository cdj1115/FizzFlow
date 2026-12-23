package com.fizzflow.music

import androidx.datastore.core.DataMigration
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.fizzflow.music.data.local.CloudKeys
import com.fizzflow.music.data.local.CloudPasswordMigration
import com.fizzflow.music.data.local.PublicSettingsMigration
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class FileSettingsUpgradeTest {
    @get:Rule val folder = TemporaryFolder()

    private val lastSong = stringPreferencesKey("last_song_id")
    private val position = longPreferencesKey("last_position_ms")
    private val autoPlay = booleanPreferencesKey("auto_play_on_launch")
    private val nickname = stringPreferencesKey("nickname")
    private val legacyFile = "fizzflow_user_prefs.preferences_pb"
    private val publicFile = "yunxi_settings.preferences_pb"

    private fun store(scope: CoroutineScope, name: String, vararg migrations: DataMigration<Preferences>) =
        PreferenceDataStoreFactory.create(migrations = migrations.toList(), scope = scope) {
            File(folder.root, name)
        }

    private suspend fun withStores(test: suspend (CoroutineScope) -> Unit) {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            test(scope)
        } finally {
            scope.coroutineContext[Job]!!.cancelAndJoin()
        }
    }

    private suspend fun writeLegacyFile() = withStores { scope ->
        store(scope, legacyFile).edit {
            it[lastSong] = "local_123"
            it[position] = 63_000L
            it[autoPlay] = false
            it[nickname] = "legacy profile"
            it[CloudKeys.davEnabled] = true
            it[CloudKeys.legacyDavPassword] = "test-dav"
            it[CloudKeys.legacySubPassword] = "test-sub"
        }
    }

    @Test fun twoStoresMigrateUnderConcurrentReadsAndKeepTheNextBookmarkAfterRestart() = runBlocking {
        withTimeout(15_000L) {
            writeLegacyFile()
            val seal = CloudPasswordMigration { field, _ -> "fixture-sealed/$field" }
            withStores { scope ->
                val cloud = store(scope, legacyFile, seal)
                val public = store(scope, publicFile, PublicSettingsMigration(cloud))
                coroutineScope {
                    val firstPublic = async(Dispatchers.IO) { public.data.first() }
                    val firstCloud = async(Dispatchers.IO) { cloud.data.first() }
                    val settings = firstPublic.await()
                    assertEquals("local_123", settings[lastSong])
                    assertEquals(63_000L, settings[position])
                    assertEquals(false, settings[autoPlay])
                    assertEquals("legacy profile", settings[nickname])
                    assertTrue(settings.asMap().keys.none { it in CloudKeys.privateKeys })
                    assertEquals(true, firstCloud.await()[CloudKeys.davEnabled])
                }
                assertFalse(lastSong in cloud.data.first())
                public.edit { it[position] = 88_000L }
            }
            withStores { scope ->
                val cloud = store(scope, legacyFile, CloudPasswordMigration { _, _ -> error("Unexpected second sealing") })
                val public = store(scope, publicFile, PublicSettingsMigration(cloud))
                val settings = public.data.first()
                val privateSettings = cloud.data.first()
                assertEquals("local_123", settings[lastSong])
                assertEquals(88_000L, settings[position])
                assertEquals(false, settings[autoPlay])
                assertTrue(privateSettings.asMap().keys.all { it in CloudKeys.privateKeys })
                assertFalse(CloudKeys.legacyDavPassword in privateSettings)
                assertFalse(CloudKeys.legacySubPassword in privateSettings)
                assertEquals("fixture-sealed/webdav_password_sealed", privateSettings[CloudKeys.davPassword])
                assertEquals("fixture-sealed/subsonic_password_sealed", privateSettings[CloudKeys.subPassword])
            }
        }
    }

    @Test fun interruptedMigrationLeavesTheRealFileReadyForRetry() = runBlocking {
        withTimeout(15_000L) {
            writeLegacyFile()
            withStores { scope ->
                val unavailable = CloudPasswordMigration { field, _ ->
                    if (field == CloudKeys.subPassword.name) throw IOException("test interruption")
                    "first result"
                }
                val cloud = store(scope, legacyFile, unavailable)
                val public = store(scope, publicFile, PublicSettingsMigration(cloud))
                val failure = runCatching { public.data.first() }.exceptionOrNull()
                assertTrue(failure is IOException)
            }
            withStores { scope ->
                val unchanged = store(scope, legacyFile).data.first()
                assertEquals("test-dav", unchanged[CloudKeys.legacyDavPassword])
                assertEquals("test-sub", unchanged[CloudKeys.legacySubPassword])
                assertFalse(CloudKeys.davPassword in unchanged)
                assertEquals(63_000L, unchanged[position])
            }
            withStores { scope ->
                val cloud = store(scope, legacyFile, CloudPasswordMigration { _, _ -> "retried" })
                val public = store(scope, publicFile, PublicSettingsMigration(cloud))
                assertEquals(63_000L, public.data.first()[position])
                assertEquals("retried", cloud.data.first()[CloudKeys.subPassword])
                assertFalse(lastSong in cloud.data.first())
            }
        }
    }
}
