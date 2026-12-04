package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.map.HazardType
import com.example.map.PoiCategory
import com.example.map.VehicleAvatar
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "veloway_prefs")

enum class DistanceUnit(val shortLabel: String, val speedUnitLabel: String) {
    KM("km", "km/j"),
    MILES("mil", "mph")
}

enum class VoiceVerbosity(val label: String, val description: String) {
    FULL("Lengkap", "Semua belokan, batas jalan, & info hambatan"),
    TURNS_ONLY("Belokan Saja", "Hanya instruksi belokan & rute ulang"),
    MUTED("Bisukan", "Tanpa panduan suara")
}

data class UserPreferences(
    val nightMode: Boolean = true,
    val voiceEnabled: Boolean = true,
    val is3DMode: Boolean = true,
    val avoidHazards: Boolean = true,
    val avoidTolls: Boolean = false,
    val activeRegionId: String = "surabaya_center",
    val vehicleAvatar: VehicleAvatar = VehicleAvatar.BUS,
    val distanceUnit: DistanceUnit = DistanceUnit.KM,
    val speedAlertToleranceKmh: Int = 5,
    val keepScreenOn: Boolean = true,
    val voiceVerbosity: VoiceVerbosity = VoiceVerbosity.FULL,
    val voiceSpeechRate: Float = 1.05f,
    val hiddenPoiCategories: Set<PoiCategory> = emptySet(),
    val hiddenHazardTypes: Set<HazardType> = emptySet(),
    val showStreetLabels: Boolean = true,
    val show3DBuildings: Boolean = true,
    val autoPipEnabled: Boolean = true,
    val familyContactName: String = "",
    val familyWhatsappPhone: String = ""
) {
    val activeLayerFilterCount: Int
        get() = hiddenPoiCategories.size +
            hiddenHazardTypes.size +
            (if (!showStreetLabels) 1 else 0) +
            (if (!show3DBuildings) 1 else 0)
}

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val NIGHT_MODE = booleanPreferencesKey("night_mode")
        val VOICE_ENABLED = booleanPreferencesKey("voice_enabled")
        val IS_3D_MODE = booleanPreferencesKey("is_3d_mode")
        val AVOID_HAZARDS = booleanPreferencesKey("avoid_hazards")
        val AVOID_TOLLS = booleanPreferencesKey("avoid_tolls")
        val ACTIVE_REGION_ID = stringPreferencesKey("active_region_id")
        val VEHICLE_AVATAR = stringPreferencesKey("vehicle_avatar")
        val DISTANCE_UNIT = stringPreferencesKey("distance_unit")
        val SPEED_TOLERANCE_KMH = intPreferencesKey("speed_alert_tolerance_kmh")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val VOICE_VERBOSITY = stringPreferencesKey("voice_verbosity")
        val VOICE_SPEECH_RATE = floatPreferencesKey("voice_speech_rate")
        val HIDDEN_POI_CATEGORIES = stringSetPreferencesKey("hidden_poi_categories")
        val HIDDEN_HAZARD_TYPES = stringSetPreferencesKey("hidden_hazard_types")
        val SHOW_STREET_LABELS = booleanPreferencesKey("show_street_labels")
        val SHOW_3D_BUILDINGS = booleanPreferencesKey("show_3d_buildings")
        val AUTO_PIP_ENABLED = booleanPreferencesKey("auto_pip_enabled")
        val FAMILY_CONTACT_NAME = stringPreferencesKey("family_contact_name")
        val FAMILY_WHATSAPP_PHONE = stringPreferencesKey("family_whatsapp_phone")
    }

    val preferences: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val avatarName = prefs[Keys.VEHICLE_AVATAR] ?: VehicleAvatar.BUS.name
        val avatar = VehicleAvatar.entries.firstOrNull { it.name == avatarName } ?: VehicleAvatar.BUS
        val unitName = prefs[Keys.DISTANCE_UNIT] ?: DistanceUnit.KM.name
        val distanceUnit = DistanceUnit.entries.firstOrNull { it.name == unitName } ?: DistanceUnit.KM
        val legacyVoiceEnabled = prefs[Keys.VOICE_ENABLED] ?: true
        val verbosityName = prefs[Keys.VOICE_VERBOSITY]
        val voiceVerbosity = VoiceVerbosity.entries.firstOrNull { it.name == verbosityName }
            ?: if (legacyVoiceEnabled) VoiceVerbosity.FULL else VoiceVerbosity.MUTED
        val hiddenPois = (prefs[Keys.HIDDEN_POI_CATEGORIES] ?: emptySet())
            .mapNotNull { name -> PoiCategory.entries.firstOrNull { it.name == name } }
            .toSet()
        val hiddenHazards = (prefs[Keys.HIDDEN_HAZARD_TYPES] ?: emptySet())
            .mapNotNull { name -> HazardType.entries.firstOrNull { it.name == name } }
            .toSet()

        UserPreferences(
            nightMode = prefs[Keys.NIGHT_MODE] ?: true,
            voiceEnabled = voiceVerbosity != VoiceVerbosity.MUTED,
            is3DMode = prefs[Keys.IS_3D_MODE] ?: true,
            avoidHazards = prefs[Keys.AVOID_HAZARDS] ?: true,
            avoidTolls = prefs[Keys.AVOID_TOLLS] ?: false,
            activeRegionId = prefs[Keys.ACTIVE_REGION_ID] ?: "surabaya_center",
            vehicleAvatar = avatar,
            distanceUnit = distanceUnit,
            speedAlertToleranceKmh = (prefs[Keys.SPEED_TOLERANCE_KMH] ?: 5).coerceIn(0, 20),
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: true,
            voiceVerbosity = voiceVerbosity,
            voiceSpeechRate = (prefs[Keys.VOICE_SPEECH_RATE] ?: 1.05f).coerceIn(0.8f, 1.4f),
            hiddenPoiCategories = hiddenPois,
            hiddenHazardTypes = hiddenHazards,
            showStreetLabels = prefs[Keys.SHOW_STREET_LABELS] ?: true,
            show3DBuildings = prefs[Keys.SHOW_3D_BUILDINGS] ?: true,
            autoPipEnabled = prefs[Keys.AUTO_PIP_ENABLED] ?: true,
            familyContactName = prefs[Keys.FAMILY_CONTACT_NAME].orEmpty(),
            familyWhatsappPhone = prefs[Keys.FAMILY_WHATSAPP_PHONE].orEmpty()
        )
    }

    suspend fun setNightMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NIGHT_MODE] = enabled }
    }

    suspend fun setVoiceEnabled(enabled: Boolean) {
        context.dataStore.edit {
            it[Keys.VOICE_ENABLED] = enabled
            it[Keys.VOICE_VERBOSITY] = if (enabled) VoiceVerbosity.FULL.name else VoiceVerbosity.MUTED.name
        }
    }

    suspend fun set3DMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.IS_3D_MODE] = enabled }
    }

    suspend fun setAvoidHazards(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AVOID_HAZARDS] = enabled }
    }

    suspend fun setAvoidTolls(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AVOID_TOLLS] = enabled }
    }

    suspend fun setActiveRegionId(regionId: String) {
        context.dataStore.edit { it[Keys.ACTIVE_REGION_ID] = regionId }
    }

    suspend fun setVehicleAvatar(avatar: VehicleAvatar) {
        context.dataStore.edit { it[Keys.VEHICLE_AVATAR] = avatar.name }
    }

    suspend fun setDistanceUnit(unit: DistanceUnit) {
        context.dataStore.edit { it[Keys.DISTANCE_UNIT] = unit.name }
    }

    suspend fun setSpeedAlertToleranceKmh(toleranceKmh: Int) {
        context.dataStore.edit { it[Keys.SPEED_TOLERANCE_KMH] = toleranceKmh.coerceIn(0, 20) }
    }

    suspend fun setKeepScreenOn(enabled: Boolean) {
        context.dataStore.edit { it[Keys.KEEP_SCREEN_ON] = enabled }
    }

    suspend fun setAutoPipEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_PIP_ENABLED] = enabled }
    }

    suspend fun setFamilyShareContact(name: String, phone: String) {
        context.dataStore.edit {
            it[Keys.FAMILY_CONTACT_NAME] = name.trim()
            it[Keys.FAMILY_WHATSAPP_PHONE] = phone.trim()
        }
    }

    suspend fun setVoiceVerbosity(verbosity: VoiceVerbosity) {
        context.dataStore.edit {
            it[Keys.VOICE_VERBOSITY] = verbosity.name
            it[Keys.VOICE_ENABLED] = verbosity != VoiceVerbosity.MUTED
        }
    }

    suspend fun setVoiceSpeechRate(rate: Float) {
        context.dataStore.edit { it[Keys.VOICE_SPEECH_RATE] = rate.coerceIn(0.8f, 1.4f) }
    }

    suspend fun togglePoiCategoryVisibility(category: PoiCategory) {
        context.dataStore.edit { prefs ->
            val current = (prefs[Keys.HIDDEN_POI_CATEGORIES] ?: emptySet()).toMutableSet()
            if (!current.add(category.name)) {
                current.remove(category.name)
            }
            prefs[Keys.HIDDEN_POI_CATEGORIES] = current
        }
    }

    suspend fun setAllPoiCategoriesVisible(visible: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.HIDDEN_POI_CATEGORIES] = if (visible) {
                emptySet()
            } else {
                PoiCategory.entries.map { it.name }.toSet()
            }
        }
    }

    suspend fun toggleHazardTypeVisibility(type: HazardType) {
        context.dataStore.edit { prefs ->
            val current = (prefs[Keys.HIDDEN_HAZARD_TYPES] ?: emptySet()).toMutableSet()
            if (!current.add(type.name)) {
                current.remove(type.name)
            }
            prefs[Keys.HIDDEN_HAZARD_TYPES] = current
        }
    }

    suspend fun setAllHazardTypesVisible(visible: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.HIDDEN_HAZARD_TYPES] = if (visible) {
                emptySet()
            } else {
                HazardType.entries.map { it.name }.toSet()
            }
        }
    }

    suspend fun setShowStreetLabels(show: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_STREET_LABELS] = show }
    }

    suspend fun setShow3DBuildings(show: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_3D_BUILDINGS] = show }
    }

    suspend fun resetMapLayers() {
        context.dataStore.edit {
            it[Keys.HIDDEN_POI_CATEGORIES] = emptySet()
            it[Keys.HIDDEN_HAZARD_TYPES] = emptySet()
            it[Keys.SHOW_STREET_LABELS] = true
            it[Keys.SHOW_3D_BUILDINGS] = true
        }
    }
}
