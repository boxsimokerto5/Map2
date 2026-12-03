package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.NeonMint
import com.example.ui.theme.PoliceBlue

private val WhatsAppGreen = Color(0xFF25D366)
private val WhatsAppDarkGreen = Color(0xFF063218)

private val QuickStatusNotes = listOf(
    "Di perjalanan",
    "Sebentar lagi sampai",
    "Jalan lancar",
    "Macet ringan",
    "Sudah di lokasi"
)

@Composable
fun ShareEtaSheetOverlay(
    state: NavUiState,
    onSaveFamilyContact: (name: String, phone: String) -> Unit,
    onNotifyMessage: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onClose)

    val context = LocalContext.current
    val initialContext = remember(
        state.navPhase,
        state.selectedRoute?.id,
        state.droppedPin,
        state.selectedPoiPreview?.id,
        state.sharePreferredMode
    ) {
        buildShareTargetContext(state, preferredMode = state.sharePreferredMode)
    }

    var activeMode by remember(initialContext.mode) { mutableStateOf(initialContext.mode) }
    var selectedStatusNote by remember { mutableStateOf("") }

    val savedName = state.preferences.familyContactName
    val savedPhone = state.preferences.familyWhatsappPhone
    val hasSavedFamily = formatWhatsappPhone(savedPhone).isNotEmpty()
    var isEditingFamily by remember { mutableStateOf(false) }
    var draftFamilyName by remember(savedName) { mutableStateOf(savedName.ifBlank { "Keluarga" }) }
    var draftFamilyPhone by remember(savedPhone) { mutableStateOf(savedPhone) }

    val shareContext = remember(
        state.vehiclePosition,
        state.currentRoadName,
        state.remainingDistanceMeters,
        state.remainingDurationSeconds,
        state.selectedRoute?.id,
        state.navPhase,
        activeMode
    ) {
        buildShareTargetContext(state, preferredMode = activeMode)
    }
    val payload = remember(shareContext, selectedStatusNote) {
        buildShareMessagePayload(shareContext, selectedStatusNote)
    }

    val canToggleCurrentLocation = state.selectedRoute != null ||
        state.droppedPin != null ||
        state.selectedPoiPreview != null

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("share_eta_overlay")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.48f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClose
                )
        )

        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            tonalElevation = 8.dp,
            shadowElevation = 22.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .statusBarsPadding()
                .padding(top = 24.dp)
                .widthIn(max = 580.dp)
                .fillMaxWidth()
                .imePadding()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .testTag("share_eta_sheet")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Drag Handle
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(40.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f))
                    )
                }

                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .background(NeonMint.copy(alpha = 0.16f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = null,
                            tint = NeonMint,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (shareContext.mode == ShareMode.TRIP_ETA) {
                                "Bagikan Lokasi & Estimasi Tiba"
                            } else {
                                "Bagikan Posisi ke Kontak"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Kirim tautan peta & jam tiba ke WhatsApp atau keluarga",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("share_eta_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Tutup panel bagikan"
                        )
                    }
                }

                // Optional mode toggle when user has a route or pin/POI open
                if (canToggleCurrentLocation) {
                    val primaryMode = when {
                        state.selectedRoute != null &&
                            (state.navPhase == NavPhase.NAVIGATING || state.navPhase == NavPhase.ROUTE_PREVIEW) ->
                            ShareMode.TRIP_ETA
                        state.droppedPin != null && initialContext.mode == ShareMode.DROPPED_PIN ->
                            ShareMode.DROPPED_PIN
                        state.selectedPoiPreview != null && initialContext.mode == ShareMode.POI_PREVIEW ->
                            ShareMode.POI_PREVIEW
                        else -> ShareMode.CURRENT_LOCATION
                    }
                    if (primaryMode != ShareMode.CURRENT_LOCATION) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ShareModeTabChip(
                                label = if (primaryMode == ShareMode.TRIP_ETA) "Lokasi & ETA Rute" else shareContext.title,
                                selected = activeMode == primaryMode,
                                accent = NeonMint,
                                onClick = { activeMode = primaryMode },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("share_mode_primary_chip")
                            )
                            ShareModeTabChip(
                                label = "Posisi Saya Saja",
                                selected = activeMode == ShareMode.CURRENT_LOCATION,
                                accent = PoliceBlue,
                                onClick = { activeMode = ShareMode.CURRENT_LOCATION },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("share_mode_current_chip")
                            )
                        }
                    }
                }

                // Live Summary Card
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, NeonMint.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (shareContext.mode == ShareMode.TRIP_ETA) {
                                    Icons.Rounded.Schedule
                                } else {
                                    Icons.Rounded.MyLocation
                                },
                                contentDescription = null,
                                tint = NeonMint,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = shareContext.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (shareContext.etaClock != null) {
                                Surface(
                                    color = NeonMint.copy(alpha = 0.18f),
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = "Tiba ${shareContext.etaClock}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = NeonMint,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }

                        if (shareContext.mode == ShareMode.TRIP_ETA &&
                            shareContext.remainingDurationText != null &&
                            shareContext.remainingDistanceText != null
                        ) {
                            Text(
                                text = "${shareContext.remainingDurationText} lagi • ${shareContext.remainingDistanceText} • Posisi: ${shareContext.currentRoadName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            Text(
                                text = "${shareContext.address} • ${payload.coordinatesText}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Quick Status Notes
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Catatan Cepat (Opsional)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QuickStatusNotes.forEach { note ->
                            val isSelected = selectedStatusNote == note
                            Surface(
                                onClick = {
                                    selectedStatusNote = if (isSelected) "" else note
                                },
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                                ),
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                    Text(
                                        text = note,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Message Preview Box
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("share_message_preview")
                ) {
                    Text(
                        text = payload.body,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f),
                        modifier = Modifier.padding(12.dp)
                    )
                }

                // Quick Family WhatsApp Contact Shortcut
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (hasSavedFamily) Icons.Rounded.LocationOn else Icons.Rounded.PersonAdd,
                                    contentDescription = null,
                                    tint = AmberAlert,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    Text(
                                        text = if (hasSavedFamily) {
                                            "Kontak Cepat: ${savedName.ifBlank { "Keluarga" }}"
                                        } else {
                                            "Kontak Keluarga WhatsApp (Opsional)"
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (hasSavedFamily) {
                                            "+${formatWhatsappPhone(savedPhone)}"
                                        } else {
                                            "Simpan 1 nomor WA keluarga untuk kirim 1 ketuk"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Surface(
                                onClick = { isEditingFamily = !isEditingFamily },
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("edit_family_contact_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = "Ubah kontak keluarga",
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = if (isEditingFamily) "Batal" else if (hasSavedFamily) "Ubah" else "Atur",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        if (hasSavedFamily && !isEditingFamily) {
                            Button(
                                onClick = {
                                    launchWhatsAppShare(context, payload.body, savedPhone)
                                    onClose()
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = WhatsAppGreen.copy(alpha = 0.18f),
                                    contentColor = WhatsAppGreen
                                ),
                                border = BorderStroke(1.dp, WhatsAppGreen.copy(alpha = 0.6f)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                                    .testTag("share_saved_family_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Kirim Langsung ke ${savedName.ifBlank { "Keluarga" }}",
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        AnimatedVisibility(visible = isEditingFamily) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = draftFamilyName,
                                    onValueChange = { draftFamilyName = it },
                                    label = { Text("Nama Kontak (mis. Keluarga / Rumah)") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("family_name_input")
                                )
                                OutlinedTextField(
                                    value = draftFamilyPhone,
                                    onValueChange = { draftFamilyPhone = it },
                                    label = { Text("Nomor WhatsApp (mis. 081234567890)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("family_phone_input")
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (hasSavedFamily) {
                                        OutlinedButton(
                                            onClick = {
                                                onSaveFamilyContact("", "")
                                                draftFamilyName = "Keluarga"
                                                draftFamilyPhone = ""
                                                isEditingFamily = false
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.height(44.dp)
                                        ) {
                                            Text("Hapus")
                                        }
                                    }
                                    Button(
                                        onClick = {
                                            val normalized = formatWhatsappPhone(draftFamilyPhone)
                                            if (draftFamilyPhone.isNotBlank() && normalized.isEmpty()) {
                                                onNotifyMessage("Masukkan nomor WhatsApp yang valid (min. 9 digit)")
                                            } else {
                                                onSaveFamilyContact(
                                                    draftFamilyName.ifBlank { "Keluarga" },
                                                    draftFamilyPhone
                                                )
                                                isEditingFamily = false
                                            }
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                            .testTag("save_family_contact_button")
                                    ) {
                                        Text("Simpan Kontak")
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

                // Primary Action: Kirim via WhatsApp (contact picker)
                Button(
                    onClick = {
                        launchWhatsAppShare(context, payload.body)
                        onClose()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = WhatsAppGreen,
                        contentColor = WhatsAppDarkGreen
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("share_whatsapp_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = null,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Kirim ke WhatsApp",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                // Secondary Actions: Other Apps / Contacts + Copy Text & Link
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            launchSystemShareChooser(context, payload.subject, payload.body)
                            onClose()
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("share_system_chooser_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Aplikasi Lain",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            copyShareMessageToClipboard(context, payload.subject, payload.body)
                            onNotifyMessage("Pesan & tautan lokasi disalin")
                            onClose()
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("share_copy_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = null,
                            tint = NeonMint,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Salin Tautan",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ShareModeTabChip(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        color = if (selected) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            1.dp,
            if (selected) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
        ),
        modifier = modifier.minimumInteractiveComponentSize()
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
