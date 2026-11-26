package com.example.ui.screens

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.example.ui.components.AppIcons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.OvertimeEntry
import com.example.ui.theme.JetBrainsMono
import com.example.util.OvertimeTimeUtils
import java.util.Calendar

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OvertimeEntryDialog(
    editingEntry: OvertimeEntry?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (dateIso: String, startTime: String, endTime: String, notes: String) -> Unit
) {
    val context = LocalContext.current
    var dateIso by remember(editingEntry) {
        mutableStateOf(editingEntry?.dateIso?.ifBlank { OvertimeTimeUtils.todayIso() } ?: OvertimeTimeUtils.todayIso())
    }
    var startTime by remember(editingEntry) {
        mutableStateOf(editingEntry?.startTime?.ifBlank { "17:00" } ?: "17:00")
    }
    var endTime by remember(editingEntry) {
        mutableStateOf(editingEntry?.endTime?.ifBlank { "21:30" } ?: "21:30")
    }
    var notes by remember(editingEntry) {
        mutableStateOf(editingEntry?.notes ?: "")
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    val durationResult = remember(startTime, endTime) {
        OvertimeTimeUtils.calculateDuration(startTime, endTime)
    }

    fun openDatePicker() {
        val cal = Calendar.getInstance().apply {
            timeInMillis = OvertimeTimeUtils.parseIsoToMillis(dateIso)
        }
        DatePickerDialog(
            context,
            { _, year, month, day ->
                dateIso = String.format(java.util.Locale.US, "%04d-%02d-%02d", year, month + 1, day)
                validationError = null
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    fun openTimePicker(current: String, onPicked: (String) -> Unit) {
        val parts = current.split(":")
        val initH = parts.getOrNull(0)?.toIntOrNull() ?: 17
        val initM = parts.getOrNull(1)?.toIntOrNull() ?: 0
        TimePickerDialog(
            context,
            { _, hour, minute ->
                onPicked(OvertimeTimeUtils.formatTime(hour, minute))
                validationError = null
            },
            initH,
            initM,
            true
        ).show()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (editingEntry == null) "Catat Jam Lembur" else "Edit Pengajuan Lembur",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Date picker row
                Text(
                    text = "Tanggal Lembur",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { openDatePicker() }
                        .testTag("pick_overtime_date"),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = OvertimeTimeUtils.formatDateIndonesian(dateIso),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = dateIso,
                                fontFamily = JetBrainsMono,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = AppIcons.CalendarToday,
                            contentDescription = "Pilih tanggal",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                // Quick date shortcuts
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val today = OvertimeTimeUtils.todayIso()
                    val yesterday = OvertimeTimeUtils.daysAgoIso(1)
                    FilterChip(
                        selected = dateIso == today,
                        onClick = { dateIso = today },
                        label = { Text("Hari Ini") }
                    )
                    FilterChip(
                        selected = dateIso == yesterday,
                        onClick = { dateIso = yesterday },
                        label = { Text("Kemarin") }
                    )
                }

                // Start & End Time Pickers
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TimePickerCard(
                        label = "Jam Mulai",
                        value = startTime,
                        onClick = { openTimePicker(startTime) { startTime = it } },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pick_start_time")
                    )
                    TimePickerCard(
                        label = "Jam Selesai",
                        value = endTime,
                        onClick = { openTimePicker(endTime) { endTime = it } },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pick_end_time")
                    )
                }

                // Quick Shift Presets (including overnight example 22:00 - 02:00)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(
                        "17:00" to "20:00",
                        "17:00" to "21:30",
                        "18:00" to "22:00",
                        "22:00" to "02:00"
                    ).forEach { (s, e) ->
                        FilterChip(
                            selected = startTime == s && endTime == e,
                            onClick = { startTime = s; endTime = e },
                            label = {
                                Text(
                                    text = "$s–$e",
                                    fontFamily = JetBrainsMono,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        )
                    }
                }

                // Live Calculated Duration Card
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (durationResult.overnight) AppIcons.NightsStay else AppIcons.AccessTime,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Column {
                                Text(
                                    text = "Total Durasi Lembur",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                if (durationResult.overnight) {
                                    Text(
                                        text = "Otomatis lintas tengah malam (+1 hari)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                        Text(
                            text = OvertimeTimeUtils.formatDuration(durationResult.durationMinutes),
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.testTag("calculated_duration_text")
                        )
                    }
                }

                // Notes input
                OutlinedTextField(
                    value = notes,
                    onValueChange = { if (it.length <= 500) { notes = it; validationError = null } },
                    label = { Text("Keterangan / Tugas Lembur") },
                    placeholder = { Text("Contoh: Deploy rilis produksi, rekonsiliasi laporan...") },
                    minLines = 3,
                    maxLines = 4,
                    supportingText = { Text("${notes.length}/500 karakter") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_overtime_notes")
                )

                if (validationError != null) {
                    Text(
                        text = validationError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isBusy,
                modifier = Modifier.testTag("submit_overtime_button"),
                onClick = {
                    when {
                        notes.trim().isEmpty() -> validationError = "Keterangan tugas lembur wajib diisi."
                        durationResult.durationMinutes <= 0 -> validationError = "Rentang jam lembur tidak valid."
                        else -> onSubmit(dateIso, startTime, endTime, notes.trim())
                    }
                }
            ) {
                Text(if (editingEntry == null) "Kirim Pengajuan" else "Simpan Perubahan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
private fun TimePickerCard(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = AppIcons.AccessTime,
                    contentDescription = label,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = value,
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
