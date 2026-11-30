package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.map.VehicleAvatar
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "veloway_prefs")

data class UserPreferences(
    val nightMode: Boolean = true,
    val voiceEnabled: Boolean = true,
    val is3DMode: Boolean = true,
    val avoidHazards: Boolean = true,
    val activeRegionId: String = "surabaya_center",
    val vehicleAvatar: VehicleAvatar = VehicleAvatar.BUS
)

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val NIGHT_MODE = booleanPreferencesKey("night_mode")
        val VOICE_ENABLED = booleanPreferencesKey("voice_enabled")
        val IS_3D_MODE = booleanPreferencesKey("is_3d_mode")
        val AVOID_HAZARDS = booleanPreferencesKey("avoid_hazards")
        val ACTIVE_REGION_ID = stringPreferencesKey("active_region_id")
        val VEHICLE_AVATAR = stringPreferencesKey("vehicle_avatar")
    }

    val preferences: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val avatarName = prefs[Keys.VEHICLE_AVATAR] ?: VehicleAvatar.BUS.name
        val avatar = VehicleAvatar.entries.firstOrNull { it.name == avatarName } ?: VehicleAvatar.BUS
        UserPreferences(
            nightMode = prefs[Keys.NIGHT_MODE] ?: true,
            voiceEnabled = prefs[Keys.VOICE_ENABLED] ?: true,
            is3DMode = prefs[Keys.IS_3D_MODE] ?: true,
            avoidHazards = prefs[Keys.AVOID_HAZARDS] ?: true,
            activeRegionId = prefs[Keys.ACTIVE_REGION_ID] ?: "surabaya_center",
            vehicleAvatar = avatar
        )
    }

    suspend fun setNightMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NIGHT_MODE] = enabled }
    }

    suspend fun setVoiceEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.VOICE_ENABLED] = enabled }
    }

    suspend fun set3DMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.IS_3D_MODE] = enabled }
    }

    suspend fun setAvoidHazards(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AVOID_HAZARDS] = enabled }
    }

    suspend fun setActiveRegionId(regionId: String) {
        context.dataStore.edit { it[Keys.ACTIVE_REGION_ID] = regionId }
    }

    suspend fun setVehicleAvatar(avatar: VehicleAvatar) {
        context.dataStore.edit { it[Keys.VEHICLE_AVATAR] = avatar.name }
    }
}
