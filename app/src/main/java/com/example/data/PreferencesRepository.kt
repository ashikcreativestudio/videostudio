package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.studioDataStore: DataStore<Preferences> by preferencesDataStore(name = "video_studio_prefs")

data class StudioPreferences(
    val lang: AppLang = AppLang.BN,
    val isDark: Boolean? = null,
    val accentHue: Float = -1f,
    val branding: BrandingSettings = BrandingSettings(),
    val aiVoice: GeminiVoiceOption = GeminiVoiceOption.KORE,
    val aiStyle: String = "",
    val checklistIndices: Set<Int> = emptySet()
)

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val LANG = stringPreferencesKey("vs_lang")
        val DARK_MODE = stringPreferencesKey("vs_theme")
        val ACCENT_HUE = floatPreferencesKey("vs_hue")
        val CH_NAME = stringPreferencesKey("vs_chName")
        val CH_TAG = stringPreferencesKey("vs_chTag")
        val CH_LOGO = stringPreferencesKey("vs_logoPath")
        val CH_COLOR = intPreferencesKey("vs_chColor")
        val LT_DELAY = floatPreferencesKey("vs_ltDelay")
        val LT_DUR = floatPreferencesKey("vs_ltDur")
        val WM_ON = booleanPreferencesKey("vs_wmOn")
        val AUTO_GALLERY = booleanPreferencesKey("vs_autoDL")
        val AI_VOICE = stringPreferencesKey("vs_gVoice")
        val AI_STYLE = stringPreferencesKey("vs_gStyle")
        val CHECKLIST = stringSetPreferencesKey("vs_ck")
    }

    val preferences: Flow<StudioPreferences> = context.studioDataStore.data.map { p ->
        val lang = if (p[Keys.LANG] == "en") AppLang.EN else AppLang.BN
        val dark = when (p[Keys.DARK_MODE]) {
            "dark" -> true
            "light" -> false
            else -> null
        }
        val voice = GeminiVoiceOption.entries.find { it.voiceName == p[Keys.AI_VOICE] }
            ?: GeminiVoiceOption.KORE
        val ck = p[Keys.CHECKLIST]?.mapNotNull { it.toIntOrNull() }?.toSet() ?: emptySet()
        StudioPreferences(
            lang = lang,
            isDark = dark,
            accentHue = p[Keys.ACCENT_HUE] ?: -1f,
            branding = BrandingSettings(
                channelName = p[Keys.CH_NAME].orEmpty(),
                tagline = p[Keys.CH_TAG].orEmpty(),
                logoPath = p[Keys.CH_LOGO],
                accentColorInt = p[Keys.CH_COLOR] ?: 0xFF6366F1.toInt(),
                lowerThirdDelaySec = p[Keys.LT_DELAY] ?: 1f,
                lowerThirdDurationSec = p[Keys.LT_DUR] ?: 6f,
                watermarkEnabled = p[Keys.WM_ON] ?: false,
                autoSaveToGallery = p[Keys.AUTO_GALLERY] ?: true
            ),
            aiVoice = voice,
            aiStyle = p[Keys.AI_STYLE].orEmpty(),
            checklistIndices = ck
        )
    }

    suspend fun setLang(lang: AppLang) {
        context.studioDataStore.edit { it[Keys.LANG] = if (lang == AppLang.EN) "en" else "bn" }
    }

    suspend fun setDarkMode(isDark: Boolean) {
        context.studioDataStore.edit { it[Keys.DARK_MODE] = if (isDark) "dark" else "light" }
    }

    suspend fun setAccentHue(hue: Float) {
        context.studioDataStore.edit { it[Keys.ACCENT_HUE] = hue }
    }

    suspend fun updateBranding(branding: BrandingSettings) {
        context.studioDataStore.edit {
            it[Keys.CH_NAME] = branding.channelName
            it[Keys.CH_TAG] = branding.tagline
            if (branding.logoPath != null) {
                it[Keys.CH_LOGO] = branding.logoPath
            } else {
                it.remove(Keys.CH_LOGO)
            }
            it[Keys.CH_COLOR] = branding.accentColorInt
            it[Keys.LT_DELAY] = branding.lowerThirdDelaySec
            it[Keys.LT_DUR] = branding.lowerThirdDurationSec
            it[Keys.WM_ON] = branding.watermarkEnabled
            it[Keys.AUTO_GALLERY] = branding.autoSaveToGallery
        }
    }

    suspend fun setAiVoice(voice: GeminiVoiceOption) {
        context.studioDataStore.edit { it[Keys.AI_VOICE] = voice.voiceName }
    }

    suspend fun setAiStyle(style: String) {
        context.studioDataStore.edit { it[Keys.AI_STYLE] = style }
    }

    suspend fun toggleChecklist(index: Int) {
        context.studioDataStore.edit { prefs ->
            val current = prefs[Keys.CHECKLIST]?.toMutableSet() ?: mutableSetOf()
            val key = index.toString()
            if (!current.add(key)) current.remove(key)
            prefs[Keys.CHECKLIST] = current
        }
    }
}
