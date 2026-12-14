package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.ShopSession
import com.example.model.UserRole
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "business_khata_prefs")

class SessionPreferences(private val context: Context) {
    private object Keys {
        val DEMO_MODE = booleanPreferencesKey("demo_mode")
        val SHOP_CODE = stringPreferencesKey("shop_code")
        val USER_ROLE = stringPreferencesKey("user_role")
        val DEVICE_NAME = stringPreferencesKey("device_name")
    }

    val isDemoMode: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.DEMO_MODE] ?: false
    }

    val savedSession: Flow<ShopSession?> = context.dataStore.data.map { prefs ->
        val code = prefs[Keys.SHOP_CODE] ?: return@map null
        val roleRaw = prefs[Keys.USER_ROLE] ?: return@map null
        val role = enumValues<UserRole>().firstOrNull { it.name == roleRaw } ?: return@map null
        val device = prefs[Keys.DEVICE_NAME] ?: "আমার ফোন"
        ShopSession(shopCode = code, role = role, deviceName = device)
    }

    suspend fun setDemoMode(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[Keys.DEMO_MODE] = enabled }
    }

    suspend fun saveSession(session: ShopSession?) {
        context.dataStore.edit { prefs ->
            if (session == null) {
                prefs.remove(Keys.SHOP_CODE)
                prefs.remove(Keys.USER_ROLE)
                prefs.remove(Keys.DEVICE_NAME)
            } else {
                prefs[Keys.SHOP_CODE] = session.shopCode
                prefs[Keys.USER_ROLE] = session.role.name
                prefs[Keys.DEVICE_NAME] = session.deviceName
            }
        }
    }
}
