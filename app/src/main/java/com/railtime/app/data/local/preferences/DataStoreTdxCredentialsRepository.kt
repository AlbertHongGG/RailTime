package com.railtime.app.data.local.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.railtime.app.domain.model.CachedAuthToken
import com.railtime.app.domain.model.TdxCredentials
import com.railtime.app.domain.repository.TdxCredentialsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.tdxCredentialsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "railtime_tdx_credentials"
)

class DataStoreTdxCredentialsRepository(
    private val context: Context
) : TdxCredentialsRepository {

    private object Keys {
        val CLIENT_ID = stringPreferencesKey("tdx_client_id")
        val CLIENT_SECRET = stringPreferencesKey("tdx_client_secret")
        val IS_VERIFIED = booleanPreferencesKey("tdx_is_verified")
        val ACCESS_TOKEN = stringPreferencesKey("tdx_access_token")
        val TOKEN_EXPIRES_AT = longPreferencesKey("tdx_token_expires_at")
    }

    override val credentials: Flow<TdxCredentials> = context.tdxCredentialsDataStore.data.map { prefs ->
        TdxCredentials(
            clientId = prefs[Keys.CLIENT_ID].orEmpty(),
            clientSecret = prefs[Keys.CLIENT_SECRET].orEmpty(),
            isVerified = prefs[Keys.IS_VERIFIED] ?: false
        )
    }

    override suspend fun getCurrentCredentials(): TdxCredentials = credentials.first()

    override suspend fun getCachedToken(): CachedAuthToken? {
        val prefs = context.tdxCredentialsDataStore.data.first()
        val token = prefs[Keys.ACCESS_TOKEN]?.takeIf { it.isNotBlank() } ?: return null
        val expiresAt = prefs[Keys.TOKEN_EXPIRES_AT] ?: return null
        return CachedAuthToken(accessToken = token, expiresAtEpochMillis = expiresAt)
    }

    override suspend fun saveCredentials(
        clientId: String,
        clientSecret: String,
        isVerified: Boolean
    ) {
        context.tdxCredentialsDataStore.edit { prefs ->
            prefs[Keys.CLIENT_ID] = clientId.trim()
            prefs[Keys.CLIENT_SECRET] = clientSecret.trim()
            prefs[Keys.IS_VERIFIED] = isVerified
        }
    }

    override suspend fun saveToken(token: String, expiresAtEpochMillis: Long) {
        context.tdxCredentialsDataStore.edit { prefs ->
            prefs[Keys.ACCESS_TOKEN] = token
            prefs[Keys.TOKEN_EXPIRES_AT] = expiresAtEpochMillis
        }
    }

    override suspend fun clearToken() {
        context.tdxCredentialsDataStore.edit { prefs ->
            prefs.remove(Keys.ACCESS_TOKEN)
            prefs.remove(Keys.TOKEN_EXPIRES_AT)
        }
    }

    override suspend fun clearCredentials() {
        context.tdxCredentialsDataStore.edit { prefs ->
            prefs.remove(Keys.CLIENT_ID)
            prefs.remove(Keys.CLIENT_SECRET)
            prefs.remove(Keys.IS_VERIFIED)
            prefs.remove(Keys.ACCESS_TOKEN)
            prefs.remove(Keys.TOKEN_EXPIRES_AT)
        }
    }
}
