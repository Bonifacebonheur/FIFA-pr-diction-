package com.example.data.local

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.data.model.ApiProviderType
import com.example.data.model.AppConfig
import com.example.data.model.ProviderOptions
import com.example.data.model.RawAppConfig
import java.security.KeyStore
import java.util.Calendar
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Stockage sécurisé local chiffré via Android Keystore (AES-256-GCM).
 * La clé API utilisateur n'est jamais écrite en clair sur disque ni exposée dans le code source.
 */
class SecureConfigStore(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun readRawConfig(): RawAppConfig {
        val provider = ApiProviderType.fromId(
            prefs.getString(KEY_PROVIDER, ApiProviderType.BETSAPI.id) ?: ApiProviderType.BETSAPI.id
        )
        val encryptedKey = prefs.getString(KEY_API_KEY_ENC, "").orEmpty()
        val apiKey = if (encryptedKey.isNotEmpty()) decrypt(encryptedKey) else ""
        val demoMode = prefs.getBoolean(KEY_DEMO_MODE, false)
        val minHistory = prefs.getInt(KEY_MIN_HISTORY, 5).coerceIn(3, 20)
        val defaultYear = Calendar.getInstance().get(Calendar.YEAR).toString()

        return RawAppConfig(
            provider = provider,
            apiKey = apiKey,
            demoMode = demoMode,
            minHistoryMatches = minHistory,
            providerOptions = ProviderOptions(
                betsapiLeagueId = prefs.getString(KEY_BETSAPI_LEAGUE, "").orEmpty(),
                apiFootballLeagueId = prefs.getString(KEY_APIFOOTBALL_LEAGUE, "").orEmpty(),
                apiFootballSeason = prefs.getString(KEY_APIFOOTBALL_SEASON, defaultYear).orEmpty()
                    .ifBlank { defaultYear },
                customUpcomingUrl = prefs.getString(KEY_CUSTOM_UPCOMING, "").orEmpty(),
                customResultsUrl = prefs.getString(KEY_CUSTOM_RESULTS, "").orEmpty(),
                customAuthHeader = prefs.getString(KEY_CUSTOM_HEADER, "x-api-key").orEmpty()
                    .ifBlank { "x-api-key" }
            )
        )
    }

    fun readPublicConfig(): AppConfig {
        val raw = readRawConfig()
        return AppConfig(
            provider = raw.provider,
            hasApiKey = raw.apiKey.isNotBlank(),
            apiKeyMasked = maskApiKey(raw.apiKey),
            demoMode = raw.demoMode,
            minHistoryMatches = raw.minHistoryMatches,
            providerOptions = raw.providerOptions
        )
    }

    fun saveConfig(
        provider: ApiProviderType,
        newApiKey: String?,
        clearApiKey: Boolean,
        minHistoryMatches: Int,
        options: ProviderOptions
    ): AppConfig {
        val editor = prefs.edit()
            .putString(KEY_PROVIDER, provider.id)
            .putInt(KEY_MIN_HISTORY, minHistoryMatches.coerceIn(3, 20))
            .putString(KEY_BETSAPI_LEAGUE, options.betsapiLeagueId.trim())
            .putString(KEY_APIFOOTBALL_LEAGUE, options.apiFootballLeagueId.trim())
            .putString(KEY_APIFOOTBALL_SEASON, options.apiFootballSeason.trim())
            .putString(KEY_CUSTOM_UPCOMING, options.customUpcomingUrl.trim())
            .putString(KEY_CUSTOM_RESULTS, options.customResultsUrl.trim())
            .putString(KEY_CUSTOM_HEADER, options.customAuthHeader.trim().ifBlank { "x-api-key" })

        when {
            clearApiKey -> editor.remove(KEY_API_KEY_ENC)
            !newApiKey.isNullOrBlank() -> editor.putString(KEY_API_KEY_ENC, encrypt(newApiKey.trim()))
        }

        editor.apply()
        return readPublicConfig()
    }

    fun setDemoMode(enabled: Boolean): AppConfig {
        prefs.edit().putBoolean(KEY_DEMO_MODE, enabled).apply()
        return readPublicConfig()
    }

    fun clearApiKey(): AppConfig {
        prefs.edit().remove(KEY_API_KEY_ENC).apply()
        return readPublicConfig()
    }

    private fun getOrCreateKey(): SecretKey? {
        return try {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
            if (existing != null) return existing

            val keyGenerator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES,
                ANDROID_KEYSTORE
            )
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            keyGenerator.init(spec)
            keyGenerator.generateKey()
        } catch (_: Exception) {
            null
        }
    }

    private fun encrypt(plainText: String): String {
        val secretKey = getOrCreateKey() ?: return ""
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, secretKey)
            val iv = cipher.iv
            val ciphertext = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
            val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
            val ctB64 = Base64.encodeToString(ciphertext, Base64.NO_WRAP)
            "$ivB64:$ctB64"
        } catch (_: Exception) {
            ""
        }
    }

    private fun decrypt(payload: String): String {
        val secretKey = getOrCreateKey() ?: return ""
        return try {
            val parts = payload.split(":")
            if (parts.size != 2) return ""
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val ct = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
            String(cipher.doFinal(ct), Charsets.UTF_8)
        } catch (_: Exception) {
            ""
        }
    }

    companion object {
        private const val PREFS_NAME = "fifa_predictor_secure_prefs"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "fifa_predictor_api_key_aes"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"

        private const val KEY_PROVIDER = "provider"
        private const val KEY_API_KEY_ENC = "api_key_enc"
        private const val KEY_DEMO_MODE = "demo_mode"
        private const val KEY_MIN_HISTORY = "min_history"
        private const val KEY_BETSAPI_LEAGUE = "betsapi_league"
        private const val KEY_APIFOOTBALL_LEAGUE = "apifootball_league"
        private const val KEY_APIFOOTBALL_SEASON = "apifootball_season"
        private const val KEY_CUSTOM_UPCOMING = "custom_upcoming"
        private const val KEY_CUSTOM_RESULTS = "custom_results"
        private const val KEY_CUSTOM_HEADER = "custom_header"

        fun maskApiKey(key: String): String {
            if (key.isBlank()) return ""
            if (key.length <= 4) return "••••"
            val hiddenCount = (key.length - 4).coerceAtMost(12)
            return "•".repeat(hiddenCount) + key.takeLast(4)
        }
    }
}
