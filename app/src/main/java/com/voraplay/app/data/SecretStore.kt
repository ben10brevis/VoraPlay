package com.voraplay.app.data

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/** Stores the user's TMDB key locally using Android Keystore-backed encryption. */
class SecretStore(context: Context) {
    private val preferences = EncryptedSharedPreferences.create(
        context,
        "voraplay_secrets",
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    fun getTmdbApiKey(): String = preferences.getString("tmdb_api_key", "").orEmpty()

    fun setTmdbApiKey(value: String) {
        preferences.edit().putString("tmdb_api_key", value.trim()).apply()
    }
}
