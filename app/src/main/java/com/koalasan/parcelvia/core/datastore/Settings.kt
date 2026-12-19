package com.koalasan.parcelvia.core.datastore

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.spec.GCMParameterSpec

private val Context.dataStore by preferencesDataStore("settings")

enum class ThemeMode { SYSTEM, LIGHT, DARK, AMOLED }
enum class LanguageMode { SYSTEM, ES, EN }

data class Settings(
    val onboarded: Boolean = false,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val seedColor: Int = 0xFF0E6B5C.toInt(),
    val language: LanguageMode = LanguageMode.SYSTEM,
    val notifications: Boolean = true,
    val refreshHours: Int = 6, // 0 = manual only
    val autoArchiveDays: Int = 30, // 0 = never
)

/** AES-GCM with a non-exportable Android Keystore key, for BYOK API keys. */
object CryptoBox {
    private const val ALIAS = "parcelvia_byok"
    private fun key(): javax.crypto.SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        return gen.generateKey()
    }
    fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }
        val data = cipher.iv + cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(data, Base64.NO_WRAP)
    }
    fun decrypt(encoded: String): String? = runCatching {
        val data = Base64.decode(encoded, Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, data.copyOfRange(0, 12)))
        String(cipher.doFinal(data.copyOfRange(12, data.size)), Charsets.UTF_8)
    }.getOrNull()
}

class SettingsStore(private val context: Context) {
    private object K {
        val onboarded = booleanPreferencesKey("onboarded")
        val theme = stringPreferencesKey("theme")
        val dynamic = booleanPreferencesKey("dynamic")
        val seed = intPreferencesKey("seed")
        val language = stringPreferencesKey("language")
        val notifications = booleanPreferencesKey("notifications")
        val refreshHours = intPreferencesKey("refreshHours")
        val autoArchiveDays = intPreferencesKey("autoArchiveDays")
        fun apiKey(carrier: String) = stringPreferencesKey("apikey_$carrier")
    }
    val settings: Flow<Settings> = context.dataStore.data.map { p ->
        Settings(
            onboarded = p[K.onboarded] ?: false,
            theme = ThemeMode.entries.firstOrNull { it.name == p[K.theme] } ?: ThemeMode.SYSTEM,
            dynamicColor = p[K.dynamic] ?: true,
            seedColor = p[K.seed] ?: Settings().seedColor,
            language = LanguageMode.entries.firstOrNull { it.name == p[K.language] } ?: LanguageMode.SYSTEM,
            notifications = p[K.notifications] ?: true,
            refreshHours = p[K.refreshHours] ?: 6,
            autoArchiveDays = p[K.autoArchiveDays] ?: 30,
        )
    }
    suspend fun update(transform: (Settings) -> Settings, current: Settings) {
        val s = transform(current)
        context.dataStore.edit { p ->
            p[K.onboarded] = s.onboarded; p[K.theme] = s.theme.name; p[K.dynamic] = s.dynamicColor
            p[K.seed] = s.seedColor; p[K.language] = s.language.name; p[K.notifications] = s.notifications
            p[K.refreshHours] = s.refreshHours; p[K.autoArchiveDays] = s.autoArchiveDays
        }
    }
    suspend fun setApiKey(carrier: String, key: String) {
        context.dataStore.edit { p ->
            if (key.isBlank()) p.remove(K.apiKey(carrier)) else p[K.apiKey(carrier)] = CryptoBox.encrypt(key.trim())
        }
    }
    val apiKeys: Flow<Map<String, String>> = context.dataStore.data.map { p ->
        listOf("dhl", "ups", "fedex").mapNotNull { c ->
            p[K.apiKey(c)]?.let { CryptoBox.decrypt(it) }?.let { c to it }
        }.toMap()
    }
}
