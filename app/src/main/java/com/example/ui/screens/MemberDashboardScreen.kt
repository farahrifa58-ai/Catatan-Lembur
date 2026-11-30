package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.OvertimeEntry
import com.example.model.OvertimeStatus
import com.example.model.PersonalOvertimeStats
import com.example.model.Workspace
import com.example.model.WorkspaceMember
import com.example.ui.components.AppIcons
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MemberRoleBadge
import com.example.ui.components.OvertimeEntryCard
import com.example.ui.components.SoftNeumorphicCard
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalStatusColors
import com.example.ui.theme.WhatsAppGreen
import com.example.util.OvertimeTimeUtils
import com.example.util.ReportExportUtils

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MemberDashboardScreen(
    workspace: Workspace,
    member: WorkspaceMember,
    stats: PersonalOvertimeStats,
    personalEntries: List<OvertimeEntry>,
    showPayEstimate: Boolean,
    onOpenNewOvertime: () -> Unit,
    onEditEntry: (OvertimeEntry) -> Unit,
    onCancelEntry: (String) -> Unit
) {
    val context = LocalContext.current
    val statusColors = LocalStatusColors.current
    val showPay = workspace.rateEnabled && showPayEstimate
    var statusFilter by remember { mutableStateOf<OvertimeStatus?>(null) }
    var pendingCancelEntry by remember { mutableStateOf<OvertimeEntry?>(null) }
    val scrollState = rememberScrollState()
    val bg = MaterialTheme.colorScheme.background

    val filteredEntries = remember(personalEntries, statusFilter) {
        if (statusFilter == null) personalEntries
        else personalEntries.filter { it.parsedStatus == statusFilter }
    }

    Column(
        modifier = Modifier
            .background(bg)
            .fillMaxSize()
            .verticalScroll(scrollState)
            .background(bg)
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 84.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Profile welcome banner
        SoftNeumorphicCard(
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        modifier = Modifier
                            .size(56.dp)
                            .testTag("dashboard_app_logo"),
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF141937)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.image_90),
                            contentDescription = "Logo Catat Lembur",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(3.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = member.fullName,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${member.division}  •  ${workspace.name}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    MemberRoleBadge(role = member.parsedRole)
            }
        }

        // Personal Approved + Pending Overtime KPI Cards (Week / Month / Year)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Ringkasan Lembur Pribadi (Disetujui)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatKpiCard(
                        title = "Minggu Ini",
                        approvedMinutes = stats.approvedWeekMinutes,
                        pendingMinutes = stats.pendingWeekMinutes,
                        highlighted = true,
                        modifier = Modifier.weight(1f)
                    )
                    StatKpiCard(
                        title = "Bulan Ini",
                        approvedMinutes = stats.approvedMonthMinutes,
                        pendingMinutes = stats.pendingMonthMinutes,
                        highlighted = false,
                        modifier = Modifier.weight(1f)
                    )
                }

                StatKpiCard(
                    title = "Total Lembur Tahun Ini",
                    approvedMinutes = stats.approvedYearMinutes,
                    pendingMinutes = stats.pendingYearMinutes,
                    highlighted = false,
                    modifier = Modifier.fillMaxWidth()
                )

                // Optional Monthly Overtime Pay Estimate Card (only when workspace.rateEnabled is true)
                if (showPay) {
                    SoftNeumorphicCard(
                        shape = RoundedCornerShape(14.dp),
                        containerColor = statusColors.approvedContainer,
                        borderColor = statusColors.onApprovedContainer.copy(alpha = 0.28f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dashboard_monthly_pay_card")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = AppIcons.Payments,
                                        contentDescription = "Estimasi jasa lembur",
                                        tint = statusColors.onApprovedContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Estimasi Upah Lembur Bulan Ini",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = statusColors.onApprovedContainer
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = OvertimeTimeUtils.formatRupiah(stats.approvedMonthPay),
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = statusColors.onApprovedContainer,
                                    modifier = Modifier.testTag("dashboard_monthly_pay_value")
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${OvertimeTimeUtils.formatDuration(stats.approvedMonthMinutes)} • ${OvertimeTimeUtils.describeRateSummary(workspace, member)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = statusColors.onApprovedContainer.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }
                }
        }

        // Quick Action Row: Log Overtime & Share Personal Summary to WhatsApp
        Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onOpenNewOvertime,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("dashboard_add_overtime_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Catat Lembur")
                }

                OutlinedButton(
                    onClick = {
                        val monthEntries = personalEntries.filter {
                            OvertimeTimeUtils.isDateInCurrentMonth(it.dateIso)
                        }
                        val msg = ReportExportUtils.buildWhatsAppSummaryMessage(
                            workspace = workspace,
                            scopeLabel = "${member.fullName} (${member.division})",
                            periodLabel = "Bulan Ini (${OvertimeTimeUtils.formatYearMonthIndonesian(OvertimeTimeUtils.currentYearMonth())})",
                            entries = monthEntries,
                            membersById = mapOf(member.id to member),
                            approvedMinutes = stats.approvedMonthMinutes,
                            pendingMinutes = stats.pendingMonthMinutes,
                            includePayEstimate = showPay,
                            totalApprovedPay = stats.approvedMonthPay
                        )
                        ReportExportUtils.shareTextToWhatsApp(context, msg)
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = WhatsAppGreen),
                    border = BorderStroke(1.dp, WhatsAppGreen.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("dashboard_share_wa_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Kirim ke WA")
                }
        }

        // Personal History Header & Compact Filter Chips
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Riwayat Lembur Saya (${filteredEntries.size})",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            val pendingCount = personalEntries.count { it.parsedStatus == OvertimeStatus.PENDING }
            val approvedCount = personalEntries.count { it.parsedStatus == OvertimeStatus.APPROVED }
            val rejectedCount = personalEntries.count { it.parsedStatus == OvertimeStatus.REJECTED }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilterChip(
                    selected = statusFilter == null,
                    onClick = { statusFilter = null },
                    label = { Text("Semua (${personalEntries.size})", maxLines = 1) }
                )
                FilterChip(
                    selected = statusFilter == OvertimeStatus.PENDING,
                    onClick = {
                        statusFilter = if (statusFilter == OvertimeStatus.PENDING) null else OvertimeStatus.PENDING
                    },
                    label = { Text("Menunggu ($pendingCount)", maxLines = 1) }
                )
                FilterChip(
                    selected = statusFilter == OvertimeStatus.APPROVED,
                    onClick = {
                        statusFilter = if (statusFilter == OvertimeStatus.APPROVED) null else OvertimeStatus.APPROVED
                    },
                    label = { Text("Disetujui ($approvedCount)", maxLines = 1) }
                )
                FilterChip(
                    selected = statusFilter == OvertimeStatus.REJECTED,
                    onClick = {
                        statusFilter = if (statusFilter == OvertimeStatus.REJECTED) null else OvertimeStatus.REJECTED
                    },
                    label = { Text("Ditolak ($rejectedCount)", maxLines = 1) }
                )
            }
        }

        if (filteredEntries.isEmpty()) {
            EmptyStateCard(
                title = "Belum Ada Catatan Lembur",
                subtitle = "Catat jam lembur kerja Anda di sini (baik Anggota maupun Admin). Durasi lintas tengah malam dihitung otomatis.",
                actionLabel = "Catat Lembur Pertama",
                onAction = onOpenNewOvertime
            )
        } else {
            filteredEntries.forEach { entry ->
                key(entry.id) {
                    val entryPay = if (showPay && entry.parsedStatus == OvertimeStatus.APPROVED) {
                        OvertimeTimeUtils.calculateEntryOvertimePay(entry.durationMinutes.toInt(), workspace, member)
                    } else null
                    val breakdown = if (showPay && entry.parsedStatus == OvertimeStatus.APPROVED) {
                        OvertimeTimeUtils.describeEntryRateBreakdown(entry.durationMinutes.toInt(), workspace, member)
                    } else null

                    OvertimeEntryCard(
                        entry = entry,
                        showMemberHeader = false,
                        estimatedPayRupiah = entryPay,
                        rateBreakdownLabel = breakdown,
                        canEditOrCancel = entry.parsedStatus == OvertimeStatus.PENDING,
                        onEditClick = { onEditEntry(entry) },
                        onCancelClick = { pendingCancelEntry = entry }
                    )
                }
            }
        }
    }

    pendingCancelEntry?.let { entryToDelete ->
        AlertDialog(
            onDismissRequest = { pendingCancelEntry = null },
            title = { Text("Batalkan Pengajuan Lembur?") },
            text = {
                Text(
                    "Pengajuan lembur tanggal ${OvertimeTimeUtils.formatDateIndonesian(entryToDelete.dateIso)} " +
                        "(${entryToDelete.startTime}–${entryToDelete.endTime}) akan dihapus permanen."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCancelEntry(entryToDelete.id)
                        pendingCancelEntry = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Ya, Batalkan")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingCancelEntry = null }) {
                    Text("Kembali")
                }
            }
        )
    }
}

@Composable
private fun StatKpiCard(
    title: String,
    approvedMinutes: Int,
    pendingMinutes: Int,
    highlighted: Boolean,
    modifier: Modifier = Modifier
) {
    val statusColors = LocalStatusColors.current
    val bg = if (highlighted) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surface
    }
    val borderColor = if (highlighted) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
    } else {
        statusColors.cardBorder
    }

    SoftNeumorphicCard(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        containerColor = bg,
        borderColor = borderColor
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = if (highlighted) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = OvertimeTimeUtils.formatDuration(approvedMinutes),
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.headlineSmall,
                color = if (highlighted) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            val pendingText = if (pendingMinutes > 0) {
                "+ ${OvertimeTimeUtils.formatDurationCompact(pendingMinutes)} menunggu"
            } else {
                "Tidak ada antrean menunggu"
            }
            Text(
                text = pendingText,
                style = MaterialTheme.typography.labelSmall,
                color = if (pendingMinutes > 0) statusColors.onPendingContainer else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
