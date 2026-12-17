package io.singbox.compose.data

import android.content.Context

/**
 * Small persistence facade for preference-only stores. File names and keys
 * remain owned by each feature store so existing installations stay
 * compatible.
 */
class AppPreferences(
    context: Context,
    fileName: String,
) {
    private val preferences = context.applicationContext.getSharedPreferences(
        fileName,
        Context.MODE_PRIVATE,
    )

    fun getString(key: String, defaultValue: String? = null): String? =
        preferences.getString(key, defaultValue)

    fun putString(key: String, value: String?) {
        preferences.edit().putString(key, value).apply()
    }

    fun remove(key: String) {
        preferences.edit().remove(key).apply()
    }

    fun commitString(key: String, value: String) {
        preferences.edit().putString(key, value).commit()
    }
}
