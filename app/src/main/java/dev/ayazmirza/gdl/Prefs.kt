package dev.ayazmirza.gdl

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableStateOf

/** SharedPreferences values exposed as Compose state, so the UI recomposes when they change. */
object Prefs {
    internal lateinit var sp: SharedPreferences

    val configureFirst = BoolPref("configure_first", true)
    val dynamicColor = BoolPref("dynamic_color", true)
    val darkTheme = StringPref("dark_theme", "system") // system | light | dark
    val writeMetadata = BoolPref("write_metadata", false)
    val writeInfoJson = BoolPref("write_info_json", false)
    val noSkip = BoolPref("no_skip", false)
    val useArchive = BoolPref("use_archive", false)
    val extraArgs = StringPref("extra_args", "")

    fun init(context: Context) {
        if (::sp.isInitialized) return
        sp = context.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)
        listOf(configureFirst, dynamicColor, writeMetadata, writeInfoJson, noSkip, useArchive).forEach { it.load() }
        listOf(darkTheme, extraArgs).forEach { it.load() }
    }
}

class BoolPref(private val key: String, default: Boolean) {
    private val state = mutableStateOf(default)
    var value: Boolean
        get() = state.value
        set(v) {
            state.value = v
            Prefs.sp.edit().putBoolean(key, v).apply()
        }

    fun load() {
        state.value = Prefs.sp.getBoolean(key, state.value)
    }
}

class StringPref(private val key: String, default: String) {
    private val state = mutableStateOf(default)
    var value: String
        get() = state.value
        set(v) {
            state.value = v
            Prefs.sp.edit().putString(key, v).apply()
        }

    fun load() {
        state.value = Prefs.sp.getString(key, state.value) ?: state.value
    }
}
