package com.example.ui.theme

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.example.LoanBookApp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

object ThemeHelper {
    private const val PREFS_NAME = "theme_prefs"
    private const val KEY_THEME_MODE = "theme_mode" // 0 = System, 1 = Light, 2 = Dark

    private lateinit var prefs: SharedPreferences

    private val _themeMode = MutableStateFlow(0)
    val themeMode: StateFlow<Int> get() = _themeMode

    fun init(context: Context) {
        prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _themeMode.value = prefs.getInt(KEY_THEME_MODE, 0)
    }

    fun setThemeMode(mode: Int) {
        prefs.edit().putInt(KEY_THEME_MODE, mode).apply()
        _themeMode.value = mode
        try {
            LoanBookApp.instance.repository.syncCurrentSettingsAsync("theme_mode")
        } catch (e: Exception) {
            Log.w("ThemeHelper", "Cloud theme sync unavailable", e)
        }
    }

    fun getThemeMode(): Int {
        return _themeMode.value
    }
}
