package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.stempelDataStore: DataStore<Preferences> by preferencesDataStore(name = "stempelku_prefs")

class LocalPreferences(private val context: Context) {

    private object Keys {
        val LAST_WHATSAPP = stringPreferencesKey("last_whatsapp")
        val LAST_CUSTOMER_NAME = stringPreferencesKey("last_customer_name")
        val SELLER_PIN = stringPreferencesKey("seller_pin")
    }

    val lastWhatsappFlow: Flow<String> = context.stempelDataStore.data
        .map { prefs -> prefs[Keys.LAST_WHATSAPP] ?: "" }

    val lastCustomerNameFlow: Flow<String> = context.stempelDataStore.data
        .map { prefs -> prefs[Keys.LAST_CUSTOMER_NAME] ?: "" }

    val sellerPinFlow: Flow<String> = context.stempelDataStore.data
        .map { prefs -> prefs[Keys.SELLER_PIN] ?: DEFAULT_SELLER_PIN }

    suspend fun saveCustomerIdentity(whatsapp: String, name: String) {
        context.stempelDataStore.edit { prefs ->
            prefs[Keys.LAST_WHATSAPP] = whatsapp
            if (name.isNotBlank()) {
                prefs[Keys.LAST_CUSTOMER_NAME] = name
            }
        }
    }

    suspend fun clearCustomerIdentity() {
        context.stempelDataStore.edit { prefs ->
            prefs.remove(Keys.LAST_WHATSAPP)
            prefs.remove(Keys.LAST_CUSTOMER_NAME)
        }
    }

    suspend fun saveSellerPin(newPin: String) {
        context.stempelDataStore.edit { prefs ->
            prefs[Keys.SELLER_PIN] = newPin
        }
    }

    companion object {
        const val DEFAULT_SELLER_PIN = "1234"
    }
}
