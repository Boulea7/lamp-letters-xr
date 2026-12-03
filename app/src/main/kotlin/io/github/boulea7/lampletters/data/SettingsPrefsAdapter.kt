package io.github.boulea7.lampletters.data

import android.content.SharedPreferences
import io.github.boulea7.lampletters.core.model.AppSettings
import io.github.boulea7.lampletters.core.rules.SettingsPrefs

/**
 * Android adapter between the pure [SettingsPrefs] typed key map and
 * [SharedPreferences] (`lamp_letters_settings`, SPEC §7.2).
 *
 * Restore goes through [SettingsPrefs.fromMap] which tolerates missing keys,
 * wrong types and unknown enum names and normalizes numeric ranges. Persistence
 * uses `apply()` (async disk write) for every settings change.
 */
class SettingsPrefsAdapter(private val prefs: SharedPreferences) {

    fun load(): AppSettings = SettingsPrefs.fromMap(prefs.all as Map<String, *>)

    fun save(settings: AppSettings) {
        val map = SettingsPrefs.toMap(settings)
        prefs.edit().apply {
            for ((key, value) in map) {
                when (value) {
                    is Boolean -> putBoolean(key, value)
                    is Float -> putFloat(key, value)
                    is Int -> putInt(key, value)
                    is Long -> putLong(key, value)
                    is String -> putString(key, value)
                    else -> putString(key, value.toString())
                }
            }
        }.apply()
    }

    companion object {
        const val PREFS_NAME: String = SettingsPrefs.PREFS_NAME
    }
}
