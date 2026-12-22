package com.cliento.crm.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import java.io.IOException

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "cliento_prefs")

@Serializable
enum class AppLanguage {
    PERSIAN,
    ENGLISH
}

@Serializable
enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

@Serializable
enum class CustomerViewMode {
    MODERN_CARDS,
    COMPACT_LIST
}

@Serializable
enum class CurrencyUnit {
    TOMAN,
    RIAL
}

@Serializable
data class UserPreferences(
    val language: AppLanguage = AppLanguage.PERSIAN,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val viewMode: CustomerViewMode = CustomerViewMode.MODERN_CARDS,
    val currency: CurrencyUnit = CurrencyUnit.TOMAN,
    val appLockEnabled: Boolean = false,
    // -1 = ask once, 0 = SIM 1, 1 = SIM 2, 2 = system default
    val preferredSimSlot: Int = -1
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val VIEW_MODE = stringPreferencesKey("view_mode")
        val CURRENCY = stringPreferencesKey("currency")
        val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val PREFERRED_SIM_SLOT = intPreferencesKey("preferred_sim_slot")
    }

    val preferences: Flow<UserPreferences> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(androidx.datastore.preferences.core.emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            UserPreferences(
                language = prefs[Keys.LANGUAGE]?.let { runCatching { AppLanguage.valueOf(it) }.getOrNull() }
                    ?: AppLanguage.PERSIAN,
                themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                    ?: ThemeMode.SYSTEM,
                viewMode = prefs[Keys.VIEW_MODE]?.let { runCatching { CustomerViewMode.valueOf(it) }.getOrNull() }
                    ?: CustomerViewMode.MODERN_CARDS,
                currency = prefs[Keys.CURRENCY]?.let { runCatching { CurrencyUnit.valueOf(it) }.getOrNull() }
                    ?: CurrencyUnit.TOMAN,
                appLockEnabled = prefs[Keys.APP_LOCK_ENABLED] ?: false,
                preferredSimSlot = prefs[Keys.PREFERRED_SIM_SLOT] ?: -1
            )
        }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { it[Keys.LANGUAGE] = language.name }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setViewMode(mode: CustomerViewMode) {
        context.dataStore.edit { it[Keys.VIEW_MODE] = mode.name }
    }

    suspend fun setCurrency(currency: CurrencyUnit) {
        context.dataStore.edit { it[Keys.CURRENCY] = currency.name }
    }

    suspend fun setAppLockEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.APP_LOCK_ENABLED] = enabled }
    }

    suspend fun setPreferredSimSlot(slot: Int) {
        context.dataStore.edit { it[Keys.PREFERRED_SIM_SLOT] = slot }
    }

    suspend fun replaceAll(prefs: UserPreferences) {
        context.dataStore.edit {
            it[Keys.LANGUAGE] = prefs.language.name
            it[Keys.THEME_MODE] = prefs.themeMode.name
            it[Keys.VIEW_MODE] = prefs.viewMode.name
            it[Keys.CURRENCY] = prefs.currency.name
            it[Keys.APP_LOCK_ENABLED] = prefs.appLockEnabled
            it[Keys.PREFERRED_SIM_SLOT] = prefs.preferredSimSlot
        }
    }
}
