package com.kuki.agent.core

import android.content.Context
import android.util.Base64
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.crypto.tink.Aead
import com.google.crypto.tink.KeyTemplates
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.integration.android.AndroidKeysetManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "aiko_settings")

data class AikoSettings(
    val endpoint: String = "https://anime-world-api-ten.vercel.app",
    val assistantName: String = "Aiko",
    val speakReplies: Boolean = true,
    val voiceSpeed: Float = 1.0f,
    val theme: String = "system", // system|light|dark
    val reduceEffects: String = "auto", // auto|on|off
    val onDeviceSpeechOnly: Boolean = false,
    val recognitionLanguage: String = "en-US",
    val onboardingDone: Boolean = false,
    val sendWhitelist: Set<String> = emptySet() // "package|contact" or "package|*"
)

class SettingsStore(private val context: Context) {
    private object Keys {
        val endpoint = stringPreferencesKey("endpoint")
        val name = stringPreferencesKey("assistant_name")
        val speak = booleanPreferencesKey("speak_replies")
        val speed = floatPreferencesKey("voice_speed")
        val theme = stringPreferencesKey("theme")
        val effects = stringPreferencesKey("reduce_effects")
        val onDeviceOnly = booleanPreferencesKey("on_device_speech_only")
        val lang = stringPreferencesKey("recognition_language")
        val onboarding = booleanPreferencesKey("onboarding_done")
        val whitelist = stringSetPreferencesKey("send_whitelist")
        val keyCipher = stringPreferencesKey("api_key_cipher")
    }

    val settings: Flow<AikoSettings> = context.dataStore.data.map { p ->
        AikoSettings(
            endpoint = p[Keys.endpoint] ?: "https://anime-world-api-ten.vercel.app",
            assistantName = p[Keys.name] ?: "Aiko",
            speakReplies = p[Keys.speak] ?: true,
            voiceSpeed = p[Keys.speed] ?: 1.0f,
            theme = p[Keys.theme] ?: "system",
            reduceEffects = p[Keys.effects] ?: "auto",
            onDeviceSpeechOnly = p[Keys.onDeviceOnly] ?: false,
            recognitionLanguage = p[Keys.lang] ?: "en-US",
            onboardingDone = p[Keys.onboarding] ?: false,
            sendWhitelist = p[Keys.whitelist] ?: emptySet()
        )
    }

    suspend fun current(): AikoSettings = settings.first()

    suspend fun update(transform: (AikoSettings) -> AikoSettings) {
        val next = transform(current())
        context.dataStore.edit { p ->
            p[Keys.endpoint] = next.endpoint.trimEnd('/')
            p[Keys.name] = next.assistantName
            p[Keys.speak] = next.speakReplies
            p[Keys.speed] = next.voiceSpeed
            p[Keys.theme] = next.theme
            p[Keys.effects] = next.reduceEffects
            p[Keys.onDeviceOnly] = next.onDeviceSpeechOnly
            p[Keys.lang] = next.recognitionLanguage
            p[Keys.onboarding] = next.onboardingDone
            p[Keys.whitelist] = next.sendWhitelist
        }
    }

    // ---- API key: Tink AEAD, Keystore-wrapped keyset, ciphertext in DataStore ----
    @Volatile private var aead: Aead? = null
    private fun aead(): Aead {
        aead?.let { return it }
        AeadConfig.register()
        val manager = AndroidKeysetManager.Builder()
            .withSharedPref(context, "aiko_tink_keyset", "aiko_tink_keyset")
            .withKeyTemplate(KeyTemplates.get("AES256_GCM"))
            .withMasterKeyUri("android-keystore://aiko_master_key")
            .build()
        val primitive = manager.keysetHandle.getPrimitive(Aead::class.java)
        aead = primitive
        return primitive
    }

    suspend fun saveApiKey(key: String) {
        val cipher = aead().encrypt(key.toByteArray(Charsets.UTF_8), null)
        val encoded = Base64.encodeToString(cipher, Base64.NO_WRAP)
        context.dataStore.edit { it[Keys.keyCipher] = encoded }
    }

    suspend fun apiKey(): String? {
        val encoded = context.dataStore.data.first()[Keys.keyCipher] ?: return null
        return try {
            val cipher = Base64.decode(encoded, Base64.NO_WRAP)
            String(aead().decrypt(cipher, null), Charsets.UTF_8)
        } catch (e: Exception) { null }
    }

    suspend fun hasApiKey(): Boolean =
        context.dataStore.data.first()[Keys.keyCipher] != null

    suspend fun resetAll() {
        context.dataStore.edit { it.clear() }
    }

    companion object {
        fun validEndpoint(url: String): Boolean {
            val u = url.trim()
            if (u.startsWith("https://")) return u.length > 10 && !u.contains(" ")
            if (u.startsWith("http://localhost") || u.startsWith("http://127.0.0.1")) return true
            return false
        }
    }
}
