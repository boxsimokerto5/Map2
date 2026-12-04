package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.Toll
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.DistanceUnit
import com.example.data.local.UserPreferences
import com.example.data.local.VoiceVerbosity
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.NeonMint
import com.example.ui.theme.PoliceBlue
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun SettingsMenuContent(
    preferences: UserPreferences,
    onSelectDistanceUnit: (DistanceUnit) -> Unit,
    onSelectSpeedTolerance: (Int) -> Unit,
    onToggleKeepScreenOn: (Boolean) -> Unit,
    onToggleAutoPip: (Boolean) -> Unit,
    onToggleNightMode: () -> Unit,
    onToggle3DMode: () -> Unit,
    onToggleAvoidHazards: () -> Unit,
    onToggleAvoidTolls: () -> Unit = {},
    onSelectVoiceVerbosity: (VoiceVerbosity) -> Unit,
    onSelectVoiceRate: (Float) -> Unit,
    onTestVoice: () -> Unit,
    onOpenMapLayers: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("settings_menu_content"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. SATUAN JARAK & KECEPATAN
        SettingsSectionHeader(title = "SATUAN & PERINGATAN KECEPATAN")

        SettingsCardContainer {
            SettingsCardTitleRow(
                icon = Icons.Rounded.Straighten,
                iconTint = MaterialTheme.colorScheme.primary,
                iconBg = MaterialTheme.colorScheme.primaryContainer,
                title = "Satuan Jarak & Kecepatan",
                subtitle = "Berlaku pada spidometer, jarak rute, skala peta, & suara"
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SelectableOptionCard(
                    label = "Kilometer",
                    sublabel = "km • km/j",
                    selected = preferences.distanceUnit == DistanceUnit.KM,
                    accent = NeonMint,
                    testTag = "settings_unit_km",
                    onClick = { onSelectDistanceUnit(DistanceUnit.KM) },
                    modifier = Modifier.weight(1f)
                )
                SelectableOptionCard(
                    label = "Mil",
                    sublabel = "mil • mph",
                    selected = preferences.distanceUnit == DistanceUnit.MILES,
                    accent = NeonMint,
                    testTag = "settings_unit_miles",
                    onClick = { onSelectDistanceUnit(DistanceUnit.MILES) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 2. TOLERANSI BATAS KECEPATAN
        val toleranceOptions = listOf(0, 5, 10, 15)
        val unitLabel = preferences.distanceUnit.speedUnitLabel
        val currentToleranceDisplay = if (preferences.distanceUnit == DistanceUnit.MILES) {
            (preferences.speedAlertToleranceKmh * 0.621371).roundToInt()
        } else {
            preferences.speedAlertToleranceKmh
        }

        SettingsCardContainer {
            SettingsCardTitleRow(
                icon = Icons.Rounded.Speed,
                iconTint = AmberAlert,
                iconBg = AmberAlert.copy(alpha = 0.16f),
                title = "Toleransi Peringatan Kecepatan",
                subtitle = if (preferences.speedAlertToleranceKmh == 0) {
                    "Peringatan menyala tepat saat melewati batas jalan"
                } else {
                    "Peringatan merah aktif setelah +$currentToleranceDisplay $unitLabel di atas batas"
                }
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                toleranceOptions.forEach { tolKmh ->
                    val displayVal = if (preferences.distanceUnit == DistanceUnit.MILES) {
                        (tolKmh * 0.621371).roundToInt()
                    } else {
                        tolKmh
                    }
                    SelectableOptionCard(
                        label = if (tolKmh == 0) "0" else "+$displayVal",
                        sublabel = unitLabel,
                        selected = preferences.speedAlertToleranceKmh == tolKmh,
                        accent = AmberAlert,
                        testTag = "settings_tol_$tolKmh",
                        onClick = { onSelectSpeedTolerance(tolKmh) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 3. PANDUAN SUARA
        SettingsSectionHeader(title = "PANDUAN SUARA")

        SettingsCardContainer {
            SettingsCardTitleRow(
                icon = if (preferences.voiceVerbosity == VoiceVerbosity.MUTED) {
                    Icons.AutoMirrored.Rounded.VolumeOff
                } else {
                    Icons.AutoMirrored.Rounded.VolumeUp
                },
                iconTint = PoliceBlue,
                iconBg = PoliceBlue.copy(alpha = 0.16f),
                title = "Tingkat Detail Suara",
                subtitle = preferences.voiceVerbosity.description
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val verbosityTag = mapOf(
                    VoiceVerbosity.FULL to "settings_voice_full",
                    VoiceVerbosity.TURNS_ONLY to "settings_voice_turns",
                    VoiceVerbosity.MUTED to "settings_voice_muted"
                )
                VoiceVerbosity.entries.forEach { mode ->
                    SelectableOptionCard(
                        label = mode.label,
                        sublabel = when (mode) {
                            VoiceVerbosity.FULL -> "Semua info"
                            VoiceVerbosity.TURNS_ONLY -> "Belokan"
                            VoiceVerbosity.MUTED -> "Senyap"
                        },
                        selected = preferences.voiceVerbosity == mode,
                        accent = PoliceBlue,
                        testTag = verbosityTag[mode] ?: "settings_voice_${mode.name.lowercase()}",
                        onClick = { onSelectVoiceVerbosity(mode) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            SettingsCardTitleRow(
                icon = Icons.Rounded.GraphicEq,
                iconTint = NeonMint,
                iconBg = NeonMint.copy(alpha = 0.15f),
                title = "Kecepatan Bicara Panduan",
                subtitle = "Atur tempo suara instruksi saat mengemudi"
            )
            Spacer(Modifier.height(10.dp))

            val speechRates = listOf(
                Triple(0.90f, "Santai", "settings_rate_slow"),
                Triple(1.05f, "Normal", "settings_rate_normal"),
                Triple(1.25f, "Cepat", "settings_rate_fast")
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                speechRates.forEach { (rate, label, tag) ->
                    val isSelected = abs(preferences.voiceSpeechRate - rate) < 0.06f
                    SelectableOptionCard(
                        label = label,
                        sublabel = "${rate}x",
                        selected = isSelected,
                        accent = NeonMint,
                        enabled = preferences.voiceVerbosity != VoiceVerbosity.MUTED,
                        testTag = tag,
                        onClick = { onSelectVoiceRate(rate) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            OutlinedButton(
                onClick = onTestVoice,
                enabled = preferences.voiceVerbosity != VoiceVerbosity.MUTED,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(
                    1.dp,
                    if (preferences.voiceVerbosity != VoiceVerbosity.MUTED) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                    }
                ),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("settings_test_voice")
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Uji Suara Panduan",
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // 4. LAYAR, TAMPILAN PETA & RUTE
        SettingsSectionHeader(title = "LAYAR & PREFERENSI PETA")

        SettingsToggleRowCard(
            icon = Icons.Rounded.BrightnessHigh,
            iconTint = AmberAlert,
            iconBg = AmberAlert.copy(alpha = 0.16f),
            title = "Layar Tetap Menyala",
            subtitle = "Cegah layar meredup/terkunci otomatis saat navigasi berjalan",
            checked = preferences.keepScreenOn,
            testTag = "settings_keep_screen_on",
            onCheckedChange = onToggleKeepScreenOn
        )

        SettingsToggleRowCard(
            icon = Icons.Rounded.PictureInPictureAlt,
            iconTint = NeonMint,
            iconBg = NeonMint.copy(alpha = 0.15f),
            title = "Jendela Mini (PiP) Otomatis",
            subtitle = "Tampilkan peta mini saat membuka aplikasi lain selama navigasi",
            checked = preferences.autoPipEnabled,
            testTag = "settings_auto_pip",
            onCheckedChange = onToggleAutoPip
        )

        SettingsToggleRowCard(
            icon = Icons.Rounded.DarkMode,
            iconTint = PoliceBlue,
            iconBg = PoliceBlue.copy(alpha = 0.16f),
            title = "Mode Malam Peta",
            subtitle = "Tema gelap kontras tinggi untuk kenyamanan berkendara",
            checked = preferences.nightMode,
            testTag = "settings_night_mode",
            onCheckedChange = { onToggleNightMode() }
        )

        SettingsToggleRowCard(
            icon = if (preferences.is3DMode) Icons.Rounded.ViewInAr else Icons.Rounded.Layers,
            iconTint = MaterialTheme.colorScheme.primary,
            iconBg = MaterialTheme.colorScheme.primaryContainer,
            title = "Kamera Perspektif 3D",
            subtitle = "Tampilkan bangunan dan arah jalan 3D miring ke depan",
            checked = preferences.is3DMode,
            testTag = "settings_3d_mode",
            onCheckedChange = { onToggle3DMode() }
        )

        SettingsToggleRowCard(
            icon = Icons.Rounded.Shield,
            iconTint = NeonMint,
            iconBg = NeonMint.copy(alpha = 0.15f),
            title = "Hindari Kemacetan & Bahaya",
            subtitle = "Prioritaskan rute bebas hambatan laporan komunitas",
            checked = preferences.avoidHazards,
            testTag = "settings_avoid_hazards",
            onCheckedChange = { onToggleAvoidHazards() }
        )

        SettingsToggleRowCard(
            icon = Icons.Rounded.Toll,
            iconTint = AmberAlert,
            iconBg = AmberAlert.copy(alpha = 0.16f),
            title = "Hindari Jalan Tol (Mobil/Bus)",
            subtitle = "Motor otomatis menghindari jalan tol & layang khusus mobil",
            checked = preferences.avoidTolls,
            testTag = "settings_avoid_tolls",
            onCheckedChange = { onToggleAvoidTolls() }
        )

        val layerCount = preferences.activeLayerFilterCount
        SettingsActionRowCard(
            icon = Icons.Rounded.Layers,
            iconTint = AmberAlert,
            iconBg = AmberAlert.copy(alpha = 0.16f),
            title = "Filter Lapisan Peta",
            subtitle = if (layerCount == 0) {
                "Semua kategori POI, laporan jalan, & bangunan 3D tampil"
            } else {
                "$layerCount lapisan disembunyikan • Ketuk untuk atur"
            },
            testTag = "settings_map_layers",
            onClick = onOpenMapLayers
        )

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun SettingsSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(horizontal = 4.dp)
    )
}

@Composable
private fun SettingsCardContainer(
    content: @Composable () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            content()
        }
    }
}

@Composable
private fun SettingsCardTitleRow(
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    title: String,
    subtitle: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .then(
                    Modifier
                ),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                color = iconBg,
                shape = CircleShape,
                modifier = Modifier.fillMaxSize()
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SelectableOptionCard(
    label: String,
    sublabel: String,
    selected: Boolean,
    accent: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val bgColor = when {
        !enabled -> MaterialTheme.colorScheme.surface.copy(alpha = 0.4f)
        selected -> accent.copy(alpha = 0.16f)
        else -> MaterialTheme.colorScheme.surface
    }
    val borderColor = when {
        !enabled -> MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
        selected -> accent
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
    }

    Surface(
        onClick = onClick,
        enabled = enabled,
        color = bgColor,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (!enabled) {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                } else if (selected) {
                    accent
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = sublabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 1f else 0.5f),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SettingsToggleRowCard(
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        onClick = { onCheckedChange(!checked) },
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                color = iconBg,
                shape = CircleShape,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color(0xFF002412),
                    checkedTrackColor = NeonMint
                )
            )
        }
    }
}

@Composable
private fun SettingsActionRowCard(
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                color = iconBg,
                shape = CircleShape,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
