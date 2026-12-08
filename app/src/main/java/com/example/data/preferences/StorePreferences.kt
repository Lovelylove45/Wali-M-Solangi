package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.security.MessageDigest
import java.security.SecureRandom

private val Context.storeDataStore: DataStore<Preferences> by preferencesDataStore(name = "store_settings")

enum class AppLanguage(val code: String, val displayName: String) {
    ENGLISH("en", "English"),
    URDU("ur", "اردو");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: ENGLISH
    }
}

data class StoreSettings(
    val language: AppLanguage = AppLanguage.ENGLISH,
    val storeName: String = "My General Store",
    val storePhone: String = "",
    val storeAddress: String = "",
    val isPinEnabled: Boolean = false,
    val pinSaltHash: String = ""
)

class StorePreferences(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val STORE_NAME = stringPreferencesKey("store_name")
        val STORE_PHONE = stringPreferencesKey("store_phone")
        val STORE_ADDRESS = stringPreferencesKey("store_address")
        val PIN_SALT_HASH = stringPreferencesKey("pin_salt_hash")
    }

    val settingsFlow: Flow<StoreSettings> = context.storeDataStore.data.map { prefs ->
        val pinSaltHash = prefs[Keys.PIN_SALT_HASH].orEmpty()
        StoreSettings(
            language = AppLanguage.fromCode(prefs[Keys.LANGUAGE]),
            storeName = prefs[Keys.STORE_NAME]?.takeIf { it.isNotBlank() } ?: "My General Store",
            storePhone = prefs[Keys.STORE_PHONE].orEmpty(),
            storeAddress = prefs[Keys.STORE_ADDRESS].orEmpty(),
            isPinEnabled = pinSaltHash.contains(":"),
            pinSaltHash = pinSaltHash
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.storeDataStore.edit { prefs ->
            prefs[Keys.LANGUAGE] = language.code
        }
    }

    suspend fun updateStoreProfile(name: String, phone: String, address: String) {
        context.storeDataStore.edit { prefs ->
            prefs[Keys.STORE_NAME] = name.trim().ifBlank { "My General Store" }
            prefs[Keys.STORE_PHONE] = phone.trim()
            prefs[Keys.STORE_ADDRESS] = address.trim()
        }
    }

    suspend fun setPin(pin: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }.toHex()
        val hash = sha256("$salt:$pin")
        context.storeDataStore.edit { prefs ->
            prefs[Keys.PIN_SALT_HASH] = "$salt:$hash"
        }
    }

    suspend fun clearPin() {
        context.storeDataStore.edit { prefs ->
            prefs.remove(Keys.PIN_SALT_HASH)
        }
    }

    fun verifyPin(pin: String, storedSaltHash: String): Boolean {
        val parts = storedSaltHash.split(":")
        if (parts.size != 2) return false
        val expectedHash = sha256("${parts[0]}:$pin")
        return MessageDigest.isEqual(
            expectedHash.toByteArray(Charsets.UTF_8),
            parts[1].toByteArray(Charsets.UTF_8)
        )
    }

    private fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.toHex()
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
}
