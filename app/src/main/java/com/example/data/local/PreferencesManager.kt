package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class UserPrefs(
    val isDarkMode: Boolean = false,
    val bookEdition: String = "full",
    val playgroundChannel: String = "stable",
    val playgroundMode: String = "debug",
    val playgroundEdition: String = "2021",
    val lastLessonPosition: Int = 1,
    val lastBookSlug: String = "01-01-installation",
    val lastRustlingsSlug: String = "00_intro-intro1",
    val hasCompletedOnboarding: Boolean = false,
    val offlineOnlyMode: Boolean = false,
    val batterySaverEnabled: Boolean = true,
    val syncOnWifiOnly: Boolean = false,
)

class PreferencesManager(private val context: Context) {
    private val dataStore: DataStore<Preferences> = PreferenceDataStoreFactory.create(
        scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
        produceFile = { context.applicationContext.preferencesDataStoreFile("getrustynow_prefs") },
    )
    private object Keys {
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val BOOK_EDITION = stringPreferencesKey("book_edition")
        val CHANNEL = stringPreferencesKey("playground_channel")
        val MODE = stringPreferencesKey("playground_mode")
        val EDITION = stringPreferencesKey("playground_edition")
        val LAST_LESSON = intPreferencesKey("last_lesson_pos")
        val LAST_BOOK = stringPreferencesKey("last_book_slug")
        val LAST_RUSTLINGS = stringPreferencesKey("last_rustlings_slug")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val OFFLINE_ONLY_MODE = booleanPreferencesKey("offline_only_mode")
        val BATTERY_SAVER_ENABLED = booleanPreferencesKey("battery_saver_enabled")
        val SYNC_ON_WIFI_ONLY = booleanPreferencesKey("sync_on_wifi_only")
    }

    val prefsFlow: Flow<UserPrefs> = dataStore.data.map { prefs ->
        UserPrefs(
            isDarkMode = prefs[Keys.DARK_MODE] ?: false,
            bookEdition = prefs[Keys.BOOK_EDITION] ?: "full",
            playgroundChannel = prefs[Keys.CHANNEL] ?: "stable",
            playgroundMode = prefs[Keys.MODE] ?: "debug",
            playgroundEdition = prefs[Keys.EDITION] ?: "2021",
            lastLessonPosition = prefs[Keys.LAST_LESSON] ?: 1,
            lastBookSlug = prefs[Keys.LAST_BOOK] ?: "01-01-installation",
            lastRustlingsSlug = prefs[Keys.LAST_RUSTLINGS] ?: "00_intro-intro1",
            hasCompletedOnboarding = prefs[Keys.ONBOARDING_DONE] ?: false,
            offlineOnlyMode = prefs[Keys.OFFLINE_ONLY_MODE] ?: false,
            batterySaverEnabled = prefs[Keys.BATTERY_SAVER_ENABLED] ?: true,
            syncOnWifiOnly = prefs[Keys.SYNC_ON_WIFI_ONLY] ?: false,
        )
    }

    suspend fun setDarkMode(enabled: Boolean) {
        dataStore.edit { it[Keys.DARK_MODE] = enabled }
    }

    suspend fun setBookEdition(edition: String) {
        dataStore.edit { it[Keys.BOOK_EDITION] = edition }
    }

    suspend fun setPlaygroundChannel(channel: String) {
        dataStore.edit { it[Keys.CHANNEL] = channel }
    }

    suspend fun setPlaygroundMode(mode: String) {
        dataStore.edit { it[Keys.MODE] = mode }
    }

    suspend fun setPlaygroundEdition(edition: String) {
        dataStore.edit { it[Keys.EDITION] = edition }
    }

    suspend fun setLastLesson(position: Int) {
        dataStore.edit { it[Keys.LAST_LESSON] = position }
    }

    suspend fun setLastBookSlug(slug: String) {
        dataStore.edit { it[Keys.LAST_BOOK] = slug }
    }

    suspend fun setLastRustlingsSlug(slug: String) {
        dataStore.edit { it[Keys.LAST_RUSTLINGS] = slug }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        dataStore.edit { it[Keys.ONBOARDING_DONE] = completed }
    }

    suspend fun setOfflineOnlyMode(enabled: Boolean) {
        dataStore.edit { it[Keys.OFFLINE_ONLY_MODE] = enabled }
    }

    suspend fun setBatterySaverEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.BATTERY_SAVER_ENABLED] = enabled }
    }

    suspend fun setSyncOnWifiOnly(enabled: Boolean) {
        dataStore.edit { it[Keys.SYNC_ON_WIFI_ONLY] = enabled }
    }
}
