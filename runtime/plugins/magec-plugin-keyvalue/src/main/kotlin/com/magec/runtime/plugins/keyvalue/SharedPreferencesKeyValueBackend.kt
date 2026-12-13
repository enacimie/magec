package com.magec.runtime.plugins.keyvalue

import android.content.Context

/**
 * Backend persistente sobre SharedPreferences.
 *
 * Values are stored as String; `readAll` ignores keys of another type
 * (defensive against a shared preferences file).
 */
class SharedPreferencesKeyValueBackend(context: Context, storeName: String) : KeyValueBackend {

    private val prefs = context.applicationContext.getSharedPreferences(storeName, Context.MODE_PRIVATE)

    override fun readAll(): Map<String, String> =
        prefs.all.mapNotNull { (key, value) -> (value as? String)?.let { key to it } }.toMap()

    override fun writeAll(values: Map<String, String>) {
        val editor = prefs.edit()
        for (key in prefs.all.keys - values.keys) {
            editor.remove(key)
        }
        for ((key, value) in values) {
            editor.putString(key, value)
        }
        editor.apply()
    }
}
