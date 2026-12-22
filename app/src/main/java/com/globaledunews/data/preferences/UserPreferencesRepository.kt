package com.globaledunews.data.preferences

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "user_prefs")

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class UserPreferences(
    val onboardingCompleted: Boolean = false,
    val selectedRegions: Set<String> = emptySet(), // empty = Global/All
    val selectedCountries: Set<String> = emptySet(),
    val selectedLanguages: Set<String> = setOf("en"),
    val selectedInstitutionTypes: Set<String> = emptySet(),
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val textScale: Float = 1.0f,
    val syncIntervalHours: Int = 2,
    val wifiOnlySync: Boolean = true,
    val lowBandwidthMode: Boolean = false, // Skip images on metered/cellular
    val offlineDownloadMode: Boolean = false,
    val breakingAlertsEnabled: Boolean = true,
    val dailyDigestEnabled: Boolean = true,
    val policyAlertsEnabled: Boolean = true,
    val dailyDigestHour: Int = 8,
    val quietHoursStart: Int = 22,
    val quietHoursEnd: Int = 7,
    val verifiedOnlyFilter: Boolean = false,
    val lastSyncTimestamp: Long = 0L
)

@Singleton
class UserPreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val REGIONS = stringSetPreferencesKey("selected_regions")
        val COUNTRIES = stringSetPreferencesKey("selected_countries")
        val LANGUAGES = stringSetPreferencesKey("selected_languages")
        val INSTITUTION_TYPES = stringSetPreferencesKey("selected_institution_types")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val TEXT_SCALE = floatPreferencesKey("text_scale")
        val SYNC_INTERVAL_HOURS = intPreferencesKey("sync_interval_hours")
        val WIFI_ONLY_SYNC = booleanPreferencesKey("wifi_only_sync")
        val LOW_BANDWIDTH_MODE = booleanPreferencesKey("low_bandwidth_mode")
        val OFFLINE_DOWNLOAD_MODE = booleanPreferencesKey("offline_download_mode")
        val BREAKING_ALERTS = booleanPreferencesKey("breaking_alerts")
        val DAILY_DIGEST = booleanPreferencesKey("daily_digest")
        val POLICY_ALERTS = booleanPreferencesKey("policy_alerts")
        val DAILY_DIGEST_HOUR = intPreferencesKey("daily_digest_hour")
        val QUIET_START = intPreferencesKey("quiet_hours_start")
        val QUIET_END = intPreferencesKey("quiet_hours_end")
        val VERIFIED_ONLY = booleanPreferencesKey("verified_only")
        val LAST_SYNC = longPreferencesKey("last_sync_timestamp")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { p ->
        UserPreferences(
            onboardingCompleted = p[Keys.ONBOARDING_COMPLETED] ?: false,
            selectedRegions = p[Keys.REGIONS] ?: emptySet(),
            selectedCountries = p[Keys.COUNTRIES] ?: emptySet(),
            selectedLanguages = p[Keys.LANGUAGES] ?: setOf("en"),
            selectedInstitutionTypes = p[Keys.INSTITUTION_TYPES] ?: emptySet(),
            themeMode = runCatching { ThemeMode.valueOf(p[Keys.THEME_MODE] ?: "SYSTEM") }
                .getOrDefault(ThemeMode.SYSTEM),
            textScale = (p[Keys.TEXT_SCALE] ?: 1.0f).coerceIn(0.85f, 1.4f),
            syncIntervalHours = (p[Keys.SYNC_INTERVAL_HOURS] ?: 2).coerceIn(1, 24),
            wifiOnlySync = p[Keys.WIFI_ONLY_SYNC] ?: true,
            lowBandwidthMode = p[Keys.LOW_BANDWIDTH_MODE] ?: false,
            offlineDownloadMode = p[Keys.OFFLINE_DOWNLOAD_MODE] ?: false,
            breakingAlertsEnabled = p[Keys.BREAKING_ALERTS] ?: true,
            dailyDigestEnabled = p[Keys.DAILY_DIGEST] ?: true,
            policyAlertsEnabled = p[Keys.POLICY_ALERTS] ?: true,
            dailyDigestHour = p[Keys.DAILY_DIGEST_HOUR] ?: 8,
            quietHoursStart = p[Keys.QUIET_START] ?: 22,
            quietHoursEnd = p[Keys.QUIET_END] ?: 7,
            verifiedOnlyFilter = p[Keys.VERIFIED_ONLY] ?: false,
            lastSyncTimestamp = p[Keys.LAST_SYNC] ?: 0L
        )
    }

    suspend fun completeOnboarding(regions: Set<String>, languages: Set<String>) {
        context.dataStore.edit { p ->
            p[Keys.ONBOARDING_COMPLETED] = true
            p[Keys.REGIONS] = regions
            p[Keys.LANGUAGES] = languages.ifEmpty { setOf("en") }
        }
    }

    suspend fun updateFilters(
        regions: Set<String>,
        countries: Set<String>,
        languages: Set<String>,
        institutionTypes: Set<String>,
        verifiedOnly: Boolean
    ) {
        context.dataStore.edit { p ->
            p[Keys.REGIONS] = regions
            p[Keys.COUNTRIES] = countries
            p[Keys.LANGUAGES] = languages
            p[Keys.INSTITUTION_TYPES] = institutionTypes
            p[Keys.VERIFIED_ONLY] = verifiedOnly
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setTextScale(scale: Float) {
        context.dataStore.edit { it[Keys.TEXT_SCALE] = scale.coerceIn(0.85f, 1.4f) }
    }

    suspend fun setSyncSettings(intervalHours: Int, wifiOnly: Boolean, lowBandwidth: Boolean, downloadMode: Boolean) {
        context.dataStore.edit { p ->
            p[Keys.SYNC_INTERVAL_HOURS] = intervalHours.coerceIn(1, 24)
            p[Keys.WIFI_ONLY_SYNC] = wifiOnly
            p[Keys.LOW_BANDWIDTH_MODE] = lowBandwidth
            p[Keys.OFFLINE_DOWNLOAD_MODE] = downloadMode
        }
    }

    suspend fun setNotificationSettings(
        breaking: Boolean,
        digest: Boolean,
        policy: Boolean,
        digestHour: Int,
        quietStart: Int,
        quietEnd: Int
    ) {
        context.dataStore.edit { p ->
            p[Keys.BREAKING_ALERTS] = breaking
            p[Keys.DAILY_DIGEST] = digest
            p[Keys.POLICY_ALERTS] = policy
            p[Keys.DAILY_DIGEST_HOUR] = digestHour.coerceIn(0, 23)
            p[Keys.QUIET_START] = quietStart.coerceIn(0, 23)
            p[Keys.QUIET_END] = quietEnd.coerceIn(0, 23)
        }
    }

    suspend fun setLastSyncTimestamp(epochMs: Long) {
        context.dataStore.edit { it[Keys.LAST_SYNC] = epochMs }
    }
}
