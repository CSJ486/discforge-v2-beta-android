package com.example.storage

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.DiscMediaPreset
import com.example.model.FileSystemPreset
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.discForgeDataStore by preferencesDataStore(name = "discforge_prefs")

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val languageCode: String = "system",
    val dynamicColorEnabled: Boolean = true,
    val defaultFileSystemPreset: FileSystemPreset = FileSystemPreset.ISO_9660_JOLIET,
    val defaultMediaPreset: DiscMediaPreset = DiscMediaPreset.CD_R_700,
    val preserveLegacyVcdFiles: Boolean = true,
    val confirmOverwrite: Boolean = true,
    val verifyAfterWrite: Boolean = true,
    val notifyWithDefaultSound: Boolean = true,
    val showBackgroundProgressNotification: Boolean = true,
    val keepAliveForegroundService: Boolean = true,
    val betaV2FeaturesEnabled: Boolean = true
)

class ProjectStorageRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val DYNAMIC_COLOR_ENABLED = booleanPreferencesKey("dynamic_color_enabled")
        val DEFAULT_FS = stringPreferencesKey("default_fs")
        val DEFAULT_MEDIA = stringPreferencesKey("default_media")
        val PRESERVE_LEGACY_VCD = booleanPreferencesKey("preserve_legacy_vcd")
        val CONFIRM_OVERWRITE = booleanPreferencesKey("confirm_overwrite")
        val VERIFY_AFTER_WRITE = booleanPreferencesKey("verify_after_write")
        val NOTIFY_DEFAULT_SOUND = booleanPreferencesKey("notify_default_sound")
        val SHOW_BG_PROGRESS_NOTIF = booleanPreferencesKey("show_bg_progress_notif")
        val KEEP_ALIVE_FGS = booleanPreferencesKey("keep_alive_fgs")
        val BETA_V2_FEATURES_ENABLED = booleanPreferencesKey("beta_v2_features_enabled")
    }

    val settingsFlow: Flow<AppSettings> = context.discForgeDataStore.data.map { prefs ->
        AppSettings(
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
            languageCode = prefs[Keys.APP_LANGUAGE] ?: "system",
            dynamicColorEnabled = prefs[Keys.DYNAMIC_COLOR_ENABLED] ?: true,
            defaultFileSystemPreset = prefs[Keys.DEFAULT_FS]?.let { runCatching { FileSystemPreset.valueOf(it) }.getOrNull() } ?: FileSystemPreset.ISO_9660_JOLIET,
            defaultMediaPreset = prefs[Keys.DEFAULT_MEDIA]?.let { runCatching { DiscMediaPreset.valueOf(it) }.getOrNull() } ?: DiscMediaPreset.CD_R_700,
            preserveLegacyVcdFiles = prefs[Keys.PRESERVE_LEGACY_VCD] ?: true,
            confirmOverwrite = prefs[Keys.CONFIRM_OVERWRITE] ?: true,
            verifyAfterWrite = prefs[Keys.VERIFY_AFTER_WRITE] ?: true,
            notifyWithDefaultSound = prefs[Keys.NOTIFY_DEFAULT_SOUND] ?: true,
            showBackgroundProgressNotification = prefs[Keys.SHOW_BG_PROGRESS_NOTIF] ?: true,
            keepAliveForegroundService = prefs[Keys.KEEP_ALIVE_FGS] ?: true,
            betaV2FeaturesEnabled = prefs[Keys.BETA_V2_FEATURES_ENABLED] ?: true
        )
    }

    suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
        context.discForgeDataStore.edit { prefs ->
            val current = AppSettings(
                themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
                languageCode = prefs[Keys.APP_LANGUAGE] ?: "system",
                dynamicColorEnabled = prefs[Keys.DYNAMIC_COLOR_ENABLED] ?: true,
                defaultFileSystemPreset = prefs[Keys.DEFAULT_FS]?.let { runCatching { FileSystemPreset.valueOf(it) }.getOrNull() } ?: FileSystemPreset.ISO_9660_JOLIET,
                defaultMediaPreset = prefs[Keys.DEFAULT_MEDIA]?.let { runCatching { DiscMediaPreset.valueOf(it) }.getOrNull() } ?: DiscMediaPreset.CD_R_700,
                preserveLegacyVcdFiles = prefs[Keys.PRESERVE_LEGACY_VCD] ?: true,
                confirmOverwrite = prefs[Keys.CONFIRM_OVERWRITE] ?: true,
                verifyAfterWrite = prefs[Keys.VERIFY_AFTER_WRITE] ?: true,
                notifyWithDefaultSound = prefs[Keys.NOTIFY_DEFAULT_SOUND] ?: true,
                showBackgroundProgressNotification = prefs[Keys.SHOW_BG_PROGRESS_NOTIF] ?: true,
                keepAliveForegroundService = prefs[Keys.KEEP_ALIVE_FGS] ?: true,
                betaV2FeaturesEnabled = prefs[Keys.BETA_V2_FEATURES_ENABLED] ?: true
            )
            val updated = transform(current)
            prefs[Keys.THEME_MODE] = updated.themeMode.name
            prefs[Keys.APP_LANGUAGE] = updated.languageCode
            prefs[Keys.DYNAMIC_COLOR_ENABLED] = updated.dynamicColorEnabled
            prefs[Keys.DEFAULT_FS] = updated.defaultFileSystemPreset.name
            prefs[Keys.DEFAULT_MEDIA] = updated.defaultMediaPreset.name
            prefs[Keys.PRESERVE_LEGACY_VCD] = updated.preserveLegacyVcdFiles
            prefs[Keys.CONFIRM_OVERWRITE] = updated.confirmOverwrite
            prefs[Keys.VERIFY_AFTER_WRITE] = updated.verifyAfterWrite
            prefs[Keys.NOTIFY_DEFAULT_SOUND] = updated.notifyWithDefaultSound
            prefs[Keys.SHOW_BG_PROGRESS_NOTIF] = updated.showBackgroundProgressNotification
            prefs[Keys.KEEP_ALIVE_FGS] = updated.keepAliveForegroundService
            prefs[Keys.BETA_V2_FEATURES_ENABLED] = updated.betaV2FeaturesEnabled
        }
    }
}
