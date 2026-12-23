package com.fizzflow.music.data.local

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.datastore.core.DataMigration
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.first
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal object CloudKeys {
    val davEnabled = booleanPreferencesKey("webdav_enabled")
    val davUrl = stringPreferencesKey("webdav_url")
    val davUser = stringPreferencesKey("webdav_user")
    val davPath = stringPreferencesKey("webdav_subpath")
    val davPassword = stringPreferencesKey("webdav_password_sealed")
    val subEnabled = booleanPreferencesKey("subsonic_enabled")
    val subUrl = stringPreferencesKey("subsonic_url")
    val subUser = stringPreferencesKey("subsonic_user")
    val subPassword = stringPreferencesKey("subsonic_password_sealed")

    val legacyDavPassword = stringPreferencesKey("webdav_pass")
    val legacySubPassword = stringPreferencesKey("subsonic_pass")
    val privateKeys = setOf(
        davEnabled, davUrl, davUser, davPath, davPassword, legacyDavPassword,
        subEnabled, subUrl, subUser, subPassword, legacySubPassword
    )
}

/** DataStore commits both replacements and the removal of both plaintext fields atomically. */
internal class CloudPasswordMigration(
    private val seal: (String, String) -> String = CloudPasswords.device::seal
) : DataMigration<Preferences> {
    override suspend fun shouldMigrate(currentData: Preferences) =
        CloudKeys.legacyDavPassword in currentData || CloudKeys.legacySubPassword in currentData

    override suspend fun migrate(currentData: Preferences): Preferences =
        currentData.toMutablePreferences().apply {
            val fields = listOf(
                CloudKeys.legacyDavPassword to CloudKeys.davPassword,
                CloudKeys.legacySubPassword to CloudKeys.subPassword
            )
            for ((old, new) in fields) {
                val password = remove(old)
                if (!password.isNullOrEmpty() && new !in this) this[new] = seal(new.name, password)
            }
        }

    override suspend fun cleanUp() = Unit
}

/** The v1.5.0 file is permanently excluded from backup, even before the first upgrade launch. */
internal class PublicSettingsMigration(private val oldStore: DataStore<Preferences>) : DataMigration<Preferences> {
    override suspend fun shouldMigrate(currentData: Preferences) =
        oldStore.data.first().asMap().keys.any { it !in CloudKeys.privateKeys }

    override suspend fun migrate(currentData: Preferences): Preferences =
        oldStore.data.first().toMutablePreferences().apply {
            CloudKeys.privateKeys.forEach { this -= it }
            this += currentData
        }

    override suspend fun cleanUp() {
        oldStore.edit { old ->
            val movedKeys = old.asMap().keys.filterNot { it in CloudKeys.privateKeys }
            movedKeys.forEach { old -= it }
        }
    }
}

internal class CloudPasswords(private val getKey: (Boolean) -> SecretKey?) {
    companion object {
        val device = CloudPasswords(::deviceKey)
        private const val ALIAS = "yunxi.cloud.sources.v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"

        @Synchronized
        private fun deviceKey(create: Boolean): SecretKey? {
            val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
            if (!create) return null
            val spec = KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
                init(spec)
                generateKey()
            }
        }
    }

    fun seal(field: String, password: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, requireNotNull(getKey(true)))
        cipher.updateAAD(field.toByteArray(Charsets.UTF_8))
        val encoder = Base64.getEncoder()
        return encoder.encodeToString(cipher.iv) + "." +
            encoder.encodeToString(cipher.doFinal(password.toByteArray(Charsets.UTF_8)))
    }

    /** null asks for credentials again if the device key or stored value is no longer available. */
    fun read(field: String, sealed: String?): String? {
        if (sealed == null) return ""
        return try {
            val key = getKey(false) ?: return null
            val parts = sealed.split('.', limit = 2)
            if (parts.size != 2) return null
            val decoder = Base64.getDecoder()
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, decoder.decode(parts[0])))
            cipher.updateAAD(field.toByteArray(Charsets.UTF_8))
            String(cipher.doFinal(decoder.decode(parts[1])), Charsets.UTF_8)
        } catch (_: GeneralSecurityException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        } catch (_: IOException) {
            null
        }
    }
}
