package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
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
    private val keyActiveShopId = stringPreferencesKey("active_shop_id")

    val languageFlow: Flow<AppLanguage> = context.applicationContext.smartShopDataStore.data
        .map { prefs -> AppLanguage.fromCode(prefs[keyLanguage]) }

    val activeShopIdFlow: Flow<String> = context.applicationContext.smartShopDataStore.data
        .map { prefs -> prefs[keyActiveShopId] ?: "" }

    suspend fun setLanguage(language: AppLanguage) {
        context.applicationContext.smartShopDataStore.edit { prefs ->
            prefs[keyLanguage] = language.code
        }
    }

    suspend fun setActiveShopId(shopId: String) {
        context.applicationContext.smartShopDataStore.edit { prefs ->
            prefs[keyActiveShopId] = shopId
        }
    }
}
