package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.keyboardDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "ancient_uyghur_keyboard_prefs"
)

enum class KeyboardThemeMode(val id: String, val label: String) {
    SYSTEM("system", "System"),
    LIGHT("light", "Parchment Light"),
    DARK("dark", "Inkstone Dark");

    companion object {
        fun fromId(id: String?): KeyboardThemeMode =
            entries.firstOrNull { it.id == id } ?: SYSTEM
    }
}

enum class BundledFontChoice(val id: String, val displayName: String, val versionBadge: String) {
    QOCHO("qocho", "QochoOldUyghur-Regular", "v1.002 • Primary Authentic"),
    NOTO("noto", "NotoSerifOldUyghur-Regular", "Bundled Secondary");

    companion object {
        fun fromId(id: String?): BundledFontChoice =
            entries.firstOrNull { it.id == id } ?: QOCHO
    }
}

data class KeyboardSettings(
    val layoutId: String = LAYOUT_PHONETIC,
    val fontChoice: BundledFontChoice = BundledFontChoice.QOCHO,
    val themeMode: KeyboardThemeMode = KeyboardThemeMode.SYSTEM,
    val hapticFeedback: Boolean = true,
    val keyPreviewPopup: Boolean = true,
    val showKeyHints: Boolean = true
) {
    companion object {
        const val LAYOUT_PHONETIC = "old_uyghur"
        const val LAYOUT_QWERTY = "old_uyghur_qwerty"
    }
}

class KeyboardPreferencesRepository(private val context: Context) {

    private object Keys {
        val LAYOUT_ID = stringPreferencesKey("layout_id")
        val FONT_CHOICE = stringPreferencesKey("font_choice")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val HAPTIC_FEEDBACK = booleanPreferencesKey("haptic_feedback")
        val KEY_PREVIEW_POPUP = booleanPreferencesKey("key_preview_popup")
        val SHOW_KEY_HINTS = booleanPreferencesKey("show_key_hints")
    }

    val settingsFlow: Flow<KeyboardSettings> = context.keyboardDataStore.data.map { prefs ->
        KeyboardSettings(
            layoutId = prefs[Keys.LAYOUT_ID] ?: KeyboardSettings.LAYOUT_PHONETIC,
            fontChoice = BundledFontChoice.fromId(prefs[Keys.FONT_CHOICE]),
            themeMode = KeyboardThemeMode.fromId(prefs[Keys.THEME_MODE]),
            hapticFeedback = prefs[Keys.HAPTIC_FEEDBACK] ?: true,
            keyPreviewPopup = prefs[Keys.KEY_PREVIEW_POPUP] ?: true,
            showKeyHints = prefs[Keys.SHOW_KEY_HINTS] ?: true
        )
    }

    suspend fun setLayoutId(layoutId: String) {
        context.keyboardDataStore.edit { it[Keys.LAYOUT_ID] = layoutId }
    }

    suspend fun setFontChoice(choice: BundledFontChoice) {
        context.keyboardDataStore.edit { it[Keys.FONT_CHOICE] = choice.id }
    }

    suspend fun setThemeMode(mode: KeyboardThemeMode) {
        context.keyboardDataStore.edit { it[Keys.THEME_MODE] = mode.id }
    }

    suspend fun setHapticFeedback(enabled: Boolean) {
        context.keyboardDataStore.edit { it[Keys.HAPTIC_FEEDBACK] = enabled }
    }

    suspend fun setKeyPreviewPopup(enabled: Boolean) {
        context.keyboardDataStore.edit { it[Keys.KEY_PREVIEW_POPUP] = enabled }
    }

    suspend fun setShowKeyHints(enabled: Boolean) {
        context.keyboardDataStore.edit { it[Keys.SHOW_KEY_HINTS] = enabled }
    }
}
