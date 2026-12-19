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
enum class ContrastMode { NORMAL, HIGH }
enum class DensityMode { COMFORTABLE, COMPACT }
enum class CardShapeMode { ROUNDED, SQUARE, PILL }
enum class NotifMode { ALL, OUT_ONLY, DAILY }
enum class HomeSection { OUT, UPCOMING, ISSUES, TRANSIT, RECENT, STATS }
enum class SortMode { RECENT, ETA, NAME, CARRIER }

data class Settings(
    val onboarded: Boolean = false,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val seedColor: Int = 0xFF0E6B5C.toInt(),
    val language: LanguageMode = LanguageMode.SYSTEM,
    val notifications: Boolean = true,
    val refreshHours: Int = 6, // 0 = manual only
    val autoArchiveDays: Int = 30, // 0 = never
    // 0.2.0: Parcelvia 100% tuya
    val profileName: String = "",
    val city: String = "",
    val postalCode: String = "",
    val avatarColor: Int = 0xFF0E6B5C.toInt(),
    val styleName: String = "koala",
    val contrast: ContrastMode = ContrastMode.NORMAL,
    val textScale: Float = 1f,
    val density: DensityMode = DensityMode.COMFORTABLE,
    val cardShape: CardShapeMode = CardShapeMode.ROUNDED,
    val homeOrder: String = HomeSection.entries.joinToString(",") { it.name },
    val homeHidden: String = "",
    val cardShowCarrier: Boolean = true,
    val cardShowEta: Boolean = true,
    val cardShowLabels: Boolean = true,
    val cardShowProgress: Boolean = true,
    val cardShowPhoto: Boolean = true,
    val carrierColors: String = "", // "carrierId=argb;..."
    val notifMode: NotifMode = NotifMode.ALL,
    val dailyHour: Int = 9,
    val appIcon: String = "default",
    val sortMode: SortMode = SortMode.RECENT,
    val gridView: Boolean = false,
    val groupByStatus: Boolean = false,
    val autoBackup: Boolean = false,
    val reminders: String = "", // "parcelId=epochDay;..."
    val mapEnabled: Boolean = true,
    val autoUpdateCheck: Boolean = true,
    val notifStatus: Boolean = true,
    val notifOut: Boolean = true,
    val notifDelivered: Boolean = true,
    val notifIssues: Boolean = true,
    val notifReminders: Boolean = true,
    val notifSummary: Boolean = true,
    val notifUpdates: Boolean = true,
    val notifEtaMorning: Boolean = true,
    val staleDays: Int = 7, // 0 = nunca
    val quietStart: Int = 23,
    val quietEnd: Int = 8,
    val quietEnabled: Boolean = true,
    val staleNotified: String = "", // ids ya avisados por sin cambios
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
        val profileName = stringPreferencesKey("profileName")
        val city = stringPreferencesKey("city")
        val postalCode = stringPreferencesKey("postalCode")
        val avatarColor = intPreferencesKey("avatarColor")
        val styleName = stringPreferencesKey("styleName")
        val contrast = stringPreferencesKey("contrast")
        val textScale = floatPreferencesKey("textScale")
        val density = stringPreferencesKey("density")
        val cardShape = stringPreferencesKey("cardShape")
        val homeOrder = stringPreferencesKey("homeOrder")
        val homeHidden = stringPreferencesKey("homeHidden")
        val cardCarrier = booleanPreferencesKey("cardCarrier")
        val cardEta = booleanPreferencesKey("cardEta")
        val cardLabels = booleanPreferencesKey("cardLabels")
        val cardProgress = booleanPreferencesKey("cardProgress")
        val cardPhoto = booleanPreferencesKey("cardPhoto")
        val carrierColors = stringPreferencesKey("carrierColors")
        val notifMode = stringPreferencesKey("notifMode")
        val dailyHour = intPreferencesKey("dailyHour")
        val appIcon = stringPreferencesKey("appIcon")
        val sortMode = stringPreferencesKey("sortMode")
        val gridView = booleanPreferencesKey("gridView")
        val groupByStatus = booleanPreferencesKey("groupByStatus")
        val autoBackup = booleanPreferencesKey("autoBackup")
        val reminders = stringPreferencesKey("reminders")
        val mapEnabled = booleanPreferencesKey("mapEnabled")
        val autoUpdateCheck = booleanPreferencesKey("autoUpdateCheck")
        val staleNotified = stringPreferencesKey("staleNotified")
        val quietEnd = intPreferencesKey("quietEnd")
        val quietStart = intPreferencesKey("quietStart")
        val staleDays = intPreferencesKey("staleDays")
        val quietEnabled = booleanPreferencesKey("quietEnabled")
        val notifEtaMorning = booleanPreferencesKey("notifEtaMorning")
        val notifUpdates = booleanPreferencesKey("notifUpdates")
        val notifSummary = booleanPreferencesKey("notifSummary")
        val notifReminders = booleanPreferencesKey("notifReminders")
        val notifIssues = booleanPreferencesKey("notifIssues")
        val notifDelivered = booleanPreferencesKey("notifDelivered")
        val notifOut = booleanPreferencesKey("notifOut")
        val notifStatus = booleanPreferencesKey("notifStatus")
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
            profileName = p[K.profileName] ?: "",
            city = p[K.city] ?: "",
            postalCode = p[K.postalCode] ?: "",
            avatarColor = p[K.avatarColor] ?: Settings().avatarColor,
            styleName = p[K.styleName] ?: "koala",
            contrast = ContrastMode.entries.firstOrNull { it.name == p[K.contrast] } ?: ContrastMode.NORMAL,
            textScale = p[K.textScale] ?: 1f,
            density = DensityMode.entries.firstOrNull { it.name == p[K.density] } ?: DensityMode.COMFORTABLE,
            cardShape = CardShapeMode.entries.firstOrNull { it.name == p[K.cardShape] } ?: CardShapeMode.ROUNDED,
            homeOrder = p[K.homeOrder] ?: Settings().homeOrder,
            homeHidden = p[K.homeHidden] ?: "",
            cardShowCarrier = p[K.cardCarrier] ?: true,
            cardShowEta = p[K.cardEta] ?: true,
            cardShowLabels = p[K.cardLabels] ?: true,
            cardShowProgress = p[K.cardProgress] ?: true,
            cardShowPhoto = p[K.cardPhoto] ?: true,
            carrierColors = p[K.carrierColors] ?: "",
            notifMode = NotifMode.entries.firstOrNull { it.name == p[K.notifMode] } ?: NotifMode.ALL,
            dailyHour = p[K.dailyHour] ?: 9,
            appIcon = p[K.appIcon] ?: "default",
            sortMode = SortMode.entries.firstOrNull { it.name == p[K.sortMode] } ?: SortMode.RECENT,
            gridView = p[K.gridView] ?: false,
            groupByStatus = p[K.groupByStatus] ?: false,
            autoBackup = p[K.autoBackup] ?: false,
            reminders = p[K.reminders] ?: "",
            mapEnabled = p[K.mapEnabled] ?: true,
            autoUpdateCheck = p[K.autoUpdateCheck] ?: true,
            notifStatus = p[K.notifStatus] ?: true,
            notifOut = p[K.notifOut] ?: true,
            notifDelivered = p[K.notifDelivered] ?: true,
            notifIssues = p[K.notifIssues] ?: true,
            notifReminders = p[K.notifReminders] ?: true,
            notifSummary = p[K.notifSummary] ?: true,
            notifUpdates = p[K.notifUpdates] ?: true,
            notifEtaMorning = p[K.notifEtaMorning] ?: true,
            staleDays = p[K.staleDays] ?: 7,
            quietStart = p[K.quietStart] ?: 23,
            quietEnd = p[K.quietEnd] ?: 8,
            quietEnabled = p[K.quietEnabled] ?: true,
            staleNotified = p[K.staleNotified] ?: "",
        )
    }
    suspend fun update(transform: (Settings) -> Settings, current: Settings) {
        val s = transform(current)
        context.dataStore.edit { p ->
            p[K.onboarded] = s.onboarded; p[K.theme] = s.theme.name; p[K.dynamic] = s.dynamicColor
            p[K.seed] = s.seedColor; p[K.language] = s.language.name; p[K.notifications] = s.notifications
            p[K.refreshHours] = s.refreshHours; p[K.autoArchiveDays] = s.autoArchiveDays
            p[K.profileName] = s.profileName; p[K.city] = s.city; p[K.postalCode] = s.postalCode
            p[K.avatarColor] = s.avatarColor; p[K.styleName] = s.styleName
            p[K.contrast] = s.contrast.name; p[K.textScale] = s.textScale
            p[K.density] = s.density.name; p[K.cardShape] = s.cardShape.name
            p[K.homeOrder] = s.homeOrder; p[K.homeHidden] = s.homeHidden
            p[K.cardCarrier] = s.cardShowCarrier; p[K.cardEta] = s.cardShowEta
            p[K.cardLabels] = s.cardShowLabels; p[K.cardProgress] = s.cardShowProgress
            p[K.cardPhoto] = s.cardShowPhoto; p[K.carrierColors] = s.carrierColors
            p[K.notifMode] = s.notifMode.name; p[K.dailyHour] = s.dailyHour; p[K.appIcon] = s.appIcon
            p[K.sortMode] = s.sortMode.name; p[K.gridView] = s.gridView
            p[K.groupByStatus] = s.groupByStatus; p[K.autoBackup] = s.autoBackup
            p[K.reminders] = s.reminders; p[K.mapEnabled] = s.mapEnabled
            p[K.autoUpdateCheck] = s.autoUpdateCheck
            p[K.notifStatus] = s.notifStatus; p[K.notifOut] = s.notifOut
            p[K.notifDelivered] = s.notifDelivered; p[K.notifIssues] = s.notifIssues
            p[K.notifReminders] = s.notifReminders; p[K.notifSummary] = s.notifSummary
            p[K.notifUpdates] = s.notifUpdates; p[K.notifEtaMorning] = s.notifEtaMorning
            p[K.staleDays] = s.staleDays; p[K.quietStart] = s.quietStart
            p[K.quietEnd] = s.quietEnd; p[K.quietEnabled] = s.quietEnabled
            p[K.staleNotified] = s.staleNotified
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
