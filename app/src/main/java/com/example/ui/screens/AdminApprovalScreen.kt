package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.OvertimeEntry
import com.example.model.OvertimeStatus
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.OvertimeEntryCard
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalStatusColors
import com.example.util.OvertimeTimeUtils

@Composable
fun AdminApprovalScreen(
    allEntries: List<OvertimeEntry>,
    activeAdminName: String,
    isBusy: Boolean,
    onApprove: (String) -> Unit,
    onReject: (entryId: String, reason: String) -> Unit
) {
    val statusColors = LocalStatusColors.current
    var showProcessed by remember { mutableStateOf(false) }
    var rejectingEntry by remember { mutableStateOf<OvertimeEntry?>(null) }
    var rejectReason by remember { mutableStateOf("") }
    var rejectError by remember { mutableStateOf<String?>(null) }

    val pendingEntries = remember(allEntries) {
        allEntries.filter { it.parsedStatus == OvertimeStatus.PENDING }
    }
    val processedEntries = remember(allEntries) {
        allEntries.filter { it.parsedStatus != OvertimeStatus.PENDING }
    }

    val visibleList = if (showProcessed) processedEntries else pendingEntries

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Approval Queue Summary Header
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Kotak Masuk Persetujuan",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Diproses atas nama Admin: $activeAdminName",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        color = statusColors.pendingContainer,
                        contentColor = statusColors.onPendingContainer,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = pendingEntries.size.toString(),
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = "Menunggu",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }
        }

        // Toggle Pending vs Processed
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !showProcessed,
                    onClick = { showProcessed = false },
                    label = { Text("Menunggu (${pendingEntries.size})") },
                    modifier = Modifier.testTag("filter_approvals_pending")
                )
                FilterChip(
                    selected = showProcessed,
                    onClick = { showProcessed = true },
                    label = { Text("Sudah Diproses (${processedEntries.size})") },
                    modifier = Modifier.testTag("filter_approvals_processed")
                )
            }
        }

        if (visibleList.isEmpty()) {
            item {
                EmptyStateCard(
                    title = if (showProcessed) "Belum Ada Riwayat Persetujuan" else "Semua Pengajuan Sudah Beres!",
                    subtitle = if (showProcessed) {
                        "Pengajuan lembur yang disetujui atau ditolak oleh Admin tim akan tampil transparan di sini."
                    } else {
                        "Tidak ada pengajuan lembur yang menunggu persetujuan saat ini."
                    }
                )
            }
        } else {
            items(visibleList, key = { it.id }) { entry ->
                OvertimeEntryCard(
                    entry = entry,
                    showMemberHeader = true,
                    canAdminReview = entry.parsedStatus == OvertimeStatus.PENDING && !isBusy,
                    onApproveClick = { onApprove(entry.id) },
                    onRejectClick = {
                        rejectingEntry = entry
                        rejectReason = ""
                        rejectError = null
                    }
                )
            }
        }
    }

    rejectingEntry?.let { target ->
        AlertDialog(
            onDismissRequest = { rejectingEntry = null },
            title = { Text("Tolak Pengajuan Lembur") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "${target.memberName} • ${OvertimeTimeUtils.formatDateIndonesian(target.dateIso)} (${target.startTime}–${target.endTime})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = rejectReason,
                        onValueChange = {
                            if (it.length <= 300) {
                                rejectReason = it
                                rejectError = null
                            }
                        },
                        label = { Text("Alasan Penolakan (Wajib)") },
                        placeholder = { Text("Contoh: Belum ada persetujuan jadwal lembur dari supervisor") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_reject_reason")
                    )
                    if (rejectError != null) {
                        Text(
                            text = rejectError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_reject_button"),
                    onClick = {
                        if (rejectReason.trim().isEmpty()) {
                            rejectError = "Mohon tuliskan catatan singkat alasan penolakan."
                        } else {
                            onReject(target.id, rejectReason.trim())
                            rejectingEntry = null
                        }
                    }
                ) {
                    Text("Tolak Lembur")
                }
            },
            dismissButton = {
                TextButton(onClick = { rejectingEntry = null }) {
                    Text("Batal")
                }
            }
        )
    }
}
