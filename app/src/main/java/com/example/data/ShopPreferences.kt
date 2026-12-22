package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.localization.AppLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.smartShopDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "smartshop_prefs"
)

class ShopPreferences(private val context: Context) {
    private val keyLanguage = stringPreferencesKey("language_code")
    private val keyPosGridMode = booleanPreferencesKey("pos_grid_mode")
    private fun keyActiveShopId(userId: String) = stringPreferencesKey("active_shop_id_$userId")
    private fun keyHideGetStarted(shopId: String) = booleanPreferencesKey("hide_get_started_$shopId")
    private fun keyReceiptShared(shopId: String) = booleanPreferencesKey("receipt_shared_$shopId")
    private val keyDailySummary = booleanPreferencesKey("daily_summary_enabled")

    val languageFlow: Flow<AppLanguage> = context.applicationContext.smartShopDataStore.data
        .map { prefs -> AppLanguage.fromCode(prefs[keyLanguage]) }

    val posGridModeFlow: Flow<Boolean> = context.applicationContext.smartShopDataStore.data
        .map { prefs -> prefs[keyPosGridMode] ?: true }

    val dailySummaryEnabledFlow: Flow<Boolean> = context.applicationContext.smartShopDataStore.data
        .map { prefs -> prefs[keyDailySummary] ?: false }

    fun activeShopIdFlow(userId: String): Flow<String> = context.applicationContext.smartShopDataStore.data
        .map { prefs -> prefs[keyActiveShopId(userId)] ?: "" }

    fun hideGetStartedFlow(shopId: String): Flow<Boolean> = context.applicationContext.smartShopDataStore.data
        .map { prefs -> prefs[keyHideGetStarted(shopId)] ?: false }

    fun receiptSharedFlow(shopId: String): Flow<Boolean> = context.applicationContext.smartShopDataStore.data
        .map { prefs -> prefs[keyReceiptShared(shopId)] ?: false }

    suspend fun setLanguage(language: AppLanguage) {
        context.applicationContext.smartShopDataStore.edit { prefs ->
            prefs[keyLanguage] = language.code
        }
    }

    suspend fun setActiveShopId(userId: String, shopId: String) {
        context.applicationContext.smartShopDataStore.edit { prefs ->
            prefs[keyActiveShopId(userId)] = shopId
        }
    }

    suspend fun setPosGridMode(isGrid: Boolean) {
        context.applicationContext.smartShopDataStore.edit { prefs ->
            prefs[keyPosGridMode] = isGrid
        }
    }

    suspend fun setDailySummaryEnabled(enabled: Boolean) {
        context.applicationContext.smartShopDataStore.edit { prefs ->
            prefs[keyDailySummary] = enabled
        }
    }

    suspend fun setHideGetStarted(shopId: String, hidden: Boolean) {
        context.applicationContext.smartShopDataStore.edit { prefs ->
            prefs[keyHideGetStarted(shopId)] = hidden
        }
    }

    suspend fun setReceiptShared(shopId: String, shared: Boolean) {
        context.applicationContext.smartShopDataStore.edit { prefs ->
            prefs[keyReceiptShared(shopId)] = shared
        }
    }
}
