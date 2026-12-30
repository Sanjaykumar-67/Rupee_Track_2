package com.example.data.local.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.calculation.MoneyUtils
import com.example.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.rupeeTrackDataStore: DataStore<Preferences> by preferencesDataStore(name = "rupee_track_prefs")

class AppPreferencesDataStore(private val context: Context) {
  companion object {
    val KEY_DEFAULT_DAILY_BUDGET_PAISE = longPreferencesKey("default_daily_budget_paise")
    val KEY_SMS_AUTO_SYNC_ENABLED = booleanPreferencesKey("sms_auto_sync_enabled")
    val KEY_ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    val KEY_PERMISSION_REQUESTED_ONCE = booleanPreferencesKey("permission_requested_once")
    val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
  }

  val defaultDailyBudgetPaise: Flow<Long> = context.rupeeTrackDataStore.data
    .map { prefs -> prefs[KEY_DEFAULT_DAILY_BUDGET_PAISE] ?: MoneyUtils.DEFAULT_DAILY_BUDGET_PAISE }

  val smsAutoSyncEnabled: Flow<Boolean> = context.rupeeTrackDataStore.data
    .map { prefs -> prefs[KEY_SMS_AUTO_SYNC_ENABLED] ?: true }

  val onboardingCompleted: Flow<Boolean> = context.rupeeTrackDataStore.data
    .map { prefs -> prefs[KEY_ONBOARDING_COMPLETED] ?: false }

  val permissionRequestedOnce: Flow<Boolean> = context.rupeeTrackDataStore.data
    .map { prefs -> prefs[KEY_PERMISSION_REQUESTED_ONCE] ?: false }

  val themeMode: Flow<ThemeMode> = context.rupeeTrackDataStore.data
    .map { prefs ->
      prefs[KEY_THEME_MODE]?.let { raw -> runCatching { ThemeMode.valueOf(raw) }.getOrNull() } ?: ThemeMode.SYSTEM
    }

  suspend fun getDefaultDailyBudgetPaise(): Long = defaultDailyBudgetPaise.first()

  suspend fun setDefaultDailyBudgetPaise(paise: Long) {
    context.rupeeTrackDataStore.edit { it[KEY_DEFAULT_DAILY_BUDGET_PAISE] = paise }
  }

  suspend fun isSmsAutoSyncEnabled(): Boolean = smsAutoSyncEnabled.first()

  suspend fun setSmsAutoSyncEnabled(enabled: Boolean) {
    context.rupeeTrackDataStore.edit { it[KEY_SMS_AUTO_SYNC_ENABLED] = enabled }
  }

  suspend fun setOnboardingCompleted(completed: Boolean) {
    context.rupeeTrackDataStore.edit { it[KEY_ONBOARDING_COMPLETED] = completed }
  }

  suspend fun setPermissionRequestedOnce(requested: Boolean) {
    context.rupeeTrackDataStore.edit { it[KEY_PERMISSION_REQUESTED_ONCE] = requested }
  }

  suspend fun setThemeMode(mode: ThemeMode) {
    context.rupeeTrackDataStore.edit { it[KEY_THEME_MODE] = mode.name }
  }
}
