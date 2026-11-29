package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.MemberRole
import com.example.model.OvertimeEntry
import com.example.model.OvertimeStatus
import com.example.model.Workspace
import com.example.model.WorkspaceMember
import com.example.ui.components.AppIcons
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MemberRoleBadge
import com.example.ui.components.OvertimeEntryCard
import com.example.ui.components.SoftNeumorphicCard
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalStatusColors
import com.example.util.OvertimeTimeUtils

@Composable
fun AdminApprovalScreen(
    workspace: Workspace,
    activeAdminUid: String,
    activeAdminName: String,
    pendingMembers: List<WorkspaceMember>,
    allEntries: List<OvertimeEntry>,
    membersById: Map<String, WorkspaceMember>,
    showPayEstimate: Boolean,
    isBusy: Boolean,
    onApproveMember: (member: WorkspaceMember, approveAsAdmin: Boolean) -> Unit,
    onRejectMember: (member: WorkspaceMember, reason: String) -> Unit,
    onApproveOvertime: (OvertimeEntry) -> Unit,
    onRejectOvertime: (entry: OvertimeEntry, reason: String) -> Unit
) {
    val statusColors = LocalStatusColors.current
    // 0 = Menunggu Lembur, 1 = Anggota & Calon Admin Baru, 2 = Sudah Diproses
    var selectedTab by remember { mutableIntStateOf(0) }
    var rejectingEntry by remember { mutableStateOf<OvertimeEntry?>(null) }
    var rejectingMember by remember { mutableStateOf<WorkspaceMember?>(null) }
    var rejectReason by remember { mutableStateOf("") }
    var rejectError by remember { mutableStateOf<String?>(null) }

    val pendingEntries = remember(allEntries) {
        allEntries.filter { it.parsedStatus == OvertimeStatus.PENDING }
    }
    val processedEntries = remember(allEntries) {
        allEntries.filter { it.parsedStatus != OvertimeStatus.PENDING }
    }
    val totalPending = pendingEntries.size + pendingMembers.size
    val adminCount = workspace.adminUids.size
    val adminQuotaFull = adminCount >= 10
    val showPay = workspace.rateEnabled && showPayEstimate

    LazyColumn(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.background)
            .fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Real-Time Approval Queue Summary Header
        item {
            SoftNeumorphicCard(
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Persetujuan Real-Time",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Admin Aktif: $activeAdminName • Kuota Admin $adminCount/10",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        color = statusColors.pendingContainer,
                        contentColor = statusColors.onPendingContainer,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = totalPending.toString(),
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = "Antrean",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }
        }

        // Queue Filter Chips (Overtime Pending / New Members / Processed)
        item {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        label = { Text("Lembur (${pendingEntries.size})") },
                        modifier = Modifier.testTag("filter_approvals_pending")
                    )
                }
                item {
                    FilterChip(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        label = { Text("Anggota Baru (${pendingMembers.size})") },
                        modifier = Modifier.testTag("filter_approvals_members")
                    )
                }
                item {
                    FilterChip(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        label = { Text("Riwayat (${processedEntries.size})") },
                        modifier = Modifier.testTag("filter_approvals_processed")
                    )
                }
            }
        }

        when (selectedTab) {
            0 -> {
                if (pendingEntries.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = "Antrean Lembur Kosong",
                            subtitle = if (pendingMembers.isNotEmpty()) {
                                "Ada ${pendingMembers.size} pendaftar anggota/calon admin baru yang menunggu persetujuan pada tab Anggota Baru."
                            } else {
                                "Semua pengajuan lembur anggota dan admin telah diproses secara real-time."
                            }
                        )
                    }
                } else {
                    items(pendingEntries, key = { it.id }) { entry ->
                        val isOwnEntry = entry.userId == activeAdminUid
                        val requiresPeerAdmin = isOwnEntry && adminCount > 1 && !workspace.demoMode
                        val canReview = !isBusy && !requiresPeerAdmin
                        val member = membersById[entry.memberId]
                        val estimatedPay = if (showPay) {
                            OvertimeTimeUtils.calculateEntryOvertimePay(entry.durationMinutes.toInt(), workspace, member)
                        } else null
                        val breakdown = if (showPay) {
                            OvertimeTimeUtils.describeEntryRateBreakdown(entry.durationMinutes.toInt(), workspace, member)
                        } else null

                        OvertimeEntryCard(
                            entry = entry,
                            showMemberHeader = true,
                            estimatedPayRupiah = estimatedPay,
                            rateBreakdownLabel = breakdown,
                            canAdminReview = canReview,
                            blockedSelfReviewNotice = if (requiresPeerAdmin) {
                                "Pengajuan lembur Admin harus disetujui oleh Admin lain dalam tim ini ($adminCount Admin aktif)."
                            } else null,
                            onApproveClick = { onApproveOvertime(entry) },
                            onRejectClick = {
                                rejectingEntry = entry
                                rejectReason = ""
                                rejectError = null
                            }
                        )
                    }
                }
            }

            1 -> {
                if (pendingMembers.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = "Tidak Ada Pendaftar Baru",
                            subtitle = "Setiap anggota atau calon Admin baru yang mendaftar ke tim akan langsung muncul real-time di sini."
                        )
                    }
                } else {
                    items(pendingMembers, key = { "pm_${it.id}" }) { candidate ->
                        PendingMemberApprovalCard(
                            candidate = candidate,
                            adminCount = adminCount,
                            adminQuotaFull = adminQuotaFull,
                            isBusy = isBusy,
                            onApproveAsMember = { onApproveMember(candidate, false) },
                            onApproveAsAdmin = { onApproveMember(candidate, true) },
                            onReject = {
                                rejectingMember = candidate
                                rejectReason = ""
                                rejectError = null
                            }
                        )
                    }
                }
            }

            2 -> {
                if (processedEntries.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = "Belum Ada Riwayat Persetujuan",
                            subtitle = "Pengajuan lembur yang disetujui atau ditolak oleh Admin tim akan tampil transparan di sini."
                        )
                    }
                } else {
                    items(processedEntries, key = { "proc_${it.id}" }) { entry ->
                        val member = membersById[entry.memberId]
                        val estimatedPay = if (showPay && entry.parsedStatus == OvertimeStatus.APPROVED) {
                            OvertimeTimeUtils.calculateEntryOvertimePay(entry.durationMinutes.toInt(), workspace, member)
                        } else null
                        val breakdown = if (showPay && entry.parsedStatus == OvertimeStatus.APPROVED) {
                            OvertimeTimeUtils.describeEntryRateBreakdown(entry.durationMinutes.toInt(), workspace, member)
                        } else null

                        OvertimeEntryCard(
                            entry = entry,
                            showMemberHeader = true,
                            estimatedPayRupiah = estimatedPay,
                            rateBreakdownLabel = breakdown,
                            canAdminReview = false
                        )
                    }
                }
            }
        }
    }

    // Reject Overtime Dialog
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
                            onRejectOvertime(target, rejectReason.trim())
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

    // Reject Pending Member Dialog
    rejectingMember?.let { target ->
        AlertDialog(
            onDismissRequest = { rejectingMember = null },
            title = { Text("Tolak Pendaftaran Anggota") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "${target.fullName} (${target.division}) mendaftar sebagai ${target.parsedRequestedRole.label}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = rejectReason,
                        onValueChange = {
                            if (it.length <= 240) {
                                rejectReason = it
                                rejectError = null
                            }
                        },
                        label = { Text("Alasan Penolakan (Wajib)") },
                        placeholder = { Text("Contoh: Akun tidak dikenal atau salah kode tim") },
                        minLines = 2,
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_reject_member_reason")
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
                    modifier = Modifier.testTag("confirm_reject_member_button"),
                    onClick = {
                        if (rejectReason.trim().isEmpty()) {
                            rejectError = "Mohon tuliskan alasan penolakan."
                        } else {
                            onRejectMember(target, rejectReason.trim())
                            rejectingMember = null
                        }
                    }
                ) {
                    Text("Tolak Pendaftar")
                }
            },
            dismissButton = {
                TextButton(onClick = { rejectingMember = null }) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun PendingMemberApprovalCard(
    candidate: WorkspaceMember,
    adminCount: Int,
    adminQuotaFull: Boolean,
    isBusy: Boolean,
    onApproveAsMember: () -> Unit,
    onApproveAsAdmin: () -> Unit,
    onReject: () -> Unit
) {
    val statusColors = LocalStatusColors.current
    val wantsAdmin = candidate.parsedRequestedRole == MemberRole.ADMIN

    SoftNeumorphicCard(
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("pending_member_card_${candidate.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = candidate.fullName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = candidate.division,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    color = statusColors.pendingContainer,
                    contentColor = statusColors.onPendingContainer,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = if (wantsAdmin) "Calon Admin ($adminCount/10)" else "Calon Anggota",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            if (wantsAdmin && adminQuotaFull) {
                Surface(
                    color = statusColors.rejectedContainer.copy(alpha = 0.7f),
                    contentColor = statusColors.onRejectedContainer,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Kuota maksimal 10 Admin sudah penuh. Anda hanya dapat menyetujui pendaftar ini sebagai Anggota.",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onReject,
                    enabled = !isBusy,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("reject_member_${candidate.id}")
                ) {
                    Icon(imageVector = AppIcons.Cancel, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Tolak")
                }

                if (wantsAdmin && !adminQuotaFull) {
                    OutlinedButton(
                        onClick = onApproveAsMember,
                        enabled = !isBusy,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("approve_as_member_${candidate.id}")
                    ) {
                        Text("Sbg Anggota", maxLines = 1)
                    }
                    Button(
                        onClick = onApproveAsAdmin,
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = statusColors.approvedAccent,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("approve_as_admin_${candidate.id}")
                    ) {
                        Icon(imageVector = Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Sbg Admin", maxLines = 1)
                    }
                } else {
                    Button(
                        onClick = onApproveAsMember,
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = statusColors.approvedAccent,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("approve_member_${candidate.id}")
                    ) {
                        Icon(imageVector = Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Setujui sbg Anggota")
                    }
                }
            }
        }
    }
}
