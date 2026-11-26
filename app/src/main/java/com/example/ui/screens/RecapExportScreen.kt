package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.model.MemberOvertimeSummary
import com.example.model.OvertimeEntry
import com.example.model.OvertimeStatus
import com.example.model.RecapPeriod
import com.example.model.Workspace
import com.example.model.WorkspaceMember
import com.example.ui.components.AppIcons
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MemberRoleBadge
import com.example.ui.components.OvertimeEntryCard
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalStatusColors
import com.example.ui.theme.WhatsAppGreen
import com.example.ui.theme.WhatsAppOnGreen
import com.example.util.OvertimeTimeUtils
import com.example.util.ReportExportUtils
import com.example.viewmodel.RecapFilterState

@Composable
fun RecapExportScreen(
    workspace: Workspace,
    activeMember: WorkspaceMember,
    allMembers: List<WorkspaceMember>,
    filterState: RecapFilterState,
    periodLabel: String,
    summaries: List<MemberOvertimeSummary>,
    filteredEntries: List<OvertimeEntry>,
    showPayEstimate: Boolean,
    onSelectPeriod: (RecapPeriod) -> Unit,
    onSelectYearMonth: (String) -> Unit,
    onSelectMemberFilter: (String?) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val statusColors = LocalStatusColors.current
    val isAdmin = activeMember.parsedRole.isAdminRole

    var monthDropdownExpanded by remember { mutableStateOf(false) }
    var memberDropdownExpanded by remember { mutableStateOf(false) }

    val totalApprovedMinutes = remember(summaries) { summaries.sumOf { it.approvedPeriodMinutes } }
    val totalPendingMinutes = remember(summaries) { summaries.sumOf { it.pendingPeriodMinutes } }
    val totalApprovedPay = remember(summaries) { summaries.sumOf { it.approvedPeriodPay } }
    val anyRateActive = remember(showPayEstimate, summaries) {
        showPayEstimate && summaries.any { it.effectiveHourlyRate > 0L }
    }
    val ratesByMember = remember(summaries) {
        summaries.associate { it.memberId to it.effectiveHourlyRate }
    }

    val selectedMemberLabel = remember(filterState.selectedMemberId, allMembers, isAdmin, activeMember) {
        if (!isAdmin) activeMember.fullName
        else if (filterState.selectedMemberId == null) "Semua Anggota (${allMembers.size})"
        else allMembers.firstOrNull { it.id == filterState.selectedMemberId }?.fullName ?: "Anggota Dipilih"
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Period Filter Chips
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (isAdmin) "Rekap Lembur Tim & Ekspor" else "Rekap & Ekspor Pribadi",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(RecapPeriod.entries) { period ->
                        FilterChip(
                            selected = filterState.period == period,
                            onClick = {
                                onSelectPeriod(period)
                                if (period == RecapPeriod.CUSTOM_MONTH) {
                                    monthDropdownExpanded = true
                                }
                            },
                            label = { Text(period.label) },
                            modifier = Modifier.testTag("recap_period_${period.name.lowercase()}")
                        )
                    }
                }

                // Month Selector (visible when Pilih Bulan is selected) & Member Filter (Admin only)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (filterState.period == RecapPeriod.CUSTOM_MONTH) {
                        Box(modifier = Modifier.weight(1f)) {
                            OutlinedButton(
                                onClick = { monthDropdownExpanded = true },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("select_custom_month_button")
                            ) {
                                Icon(
                                    imageVector = AppIcons.CalendarMonth,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = OvertimeTimeUtils.formatYearMonthIndonesian(filterState.selectedYearMonth),
                                    maxLines = 1
                                )
                                Icon(imageVector = Icons.Outlined.ArrowDropDown, contentDescription = null)
                            }
                            DropdownMenu(
                                expanded = monthDropdownExpanded,
                                onDismissRequest = { monthDropdownExpanded = false }
                            ) {
                                OvertimeTimeUtils.recentYearMonths(12).forEach { ym ->
                                    DropdownMenuItem(
                                        text = { Text(OvertimeTimeUtils.formatYearMonthIndonesian(ym)) },
                                        onClick = {
                                            monthDropdownExpanded = false
                                            onSelectYearMonth(ym)
                                        }
                                    )
                                }
                            }
                        }
                    }

                    if (isAdmin) {
                        Box(modifier = Modifier.weight(1f)) {
                            OutlinedButton(
                                onClick = { memberDropdownExpanded = true },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("select_member_filter_button")
                            ) {
                                Icon(
                                    imageVector = AppIcons.PersonSearch,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(text = selectedMemberLabel, maxLines = 1)
                                Icon(imageVector = Icons.Outlined.ArrowDropDown, contentDescription = null)
                            }
                            DropdownMenu(
                                expanded = memberDropdownExpanded,
                                onDismissRequest = { memberDropdownExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Semua Anggota (${allMembers.size})") },
                                    onClick = {
                                        memberDropdownExpanded = false
                                        onSelectMemberFilter(null)
                                    }
                                )
                                allMembers.forEach { m ->
                                    DropdownMenuItem(
                                        text = { Text("${m.fullName} (${m.division})") },
                                        onClick = {
                                            memberDropdownExpanded = false
                                            onSelectMemberFilter(m.id)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Totals Banner + Export Buttons (.xlsx, .pdf, WhatsApp)
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Total Disetujui • $periodLabel",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = OvertimeTimeUtils.formatDuration(totalApprovedMinutes),
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (totalPendingMinutes > 0) {
                            Surface(
                                color = statusColors.pendingContainer,
                                contentColor = statusColors.onPendingContainer,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "+ ${OvertimeTimeUtils.formatDurationCompact(totalPendingMinutes)} menunggu",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    if (anyRateActive) {
                        Surface(
                            color = statusColors.approvedContainer.copy(alpha = 0.72f),
                            contentColor = statusColors.onApprovedContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("recap_total_pay_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = AppIcons.Payments,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Total Estimasi Jasa Lembur",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Text(
                                    text = OvertimeTimeUtils.formatRupiah(totalApprovedPay),
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Export Excel (.xlsx) & PDF Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                try {
                                    val file = ReportExportUtils.exportToXlsx(
                                        context = context,
                                        workspaceName = workspace.name,
                                        periodLabel = periodLabel,
                                        summaries = summaries,
                                        entries = filteredEntries,
                                        includePayEstimate = anyRateActive
                                    )
                                    ReportExportUtils.shareFile(
                                        context = context,
                                        file = file,
                                        mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                        chooserTitle = "Simpan / Bagikan Laporan Excel (.xlsx)"
                                    )
                                } catch (e: Exception) {
                                    onShowMessage("Gagal mengekspor Excel: ${e.localizedMessage}")
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("export_xlsx_button")
                        ) {
                            Icon(
                                imageVector = AppIcons.Description,
                                contentDescription = "Ekspor Excel",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Excel (.xlsx)")
                        }

                        OutlinedButton(
                            onClick = {
                                try {
                                    val file = ReportExportUtils.exportToPdf(
                                        context = context,
                                        workspaceName = workspace.name,
                                        periodLabel = periodLabel,
                                        summaries = summaries,
                                        entries = filteredEntries,
                                        includePayEstimate = anyRateActive
                                    )
                                    ReportExportUtils.shareFile(
                                        context = context,
                                        file = file,
                                        mimeType = "application/pdf",
                                        chooserTitle = "Simpan / Cetak Laporan PDF"
                                    )
                                } catch (e: Exception) {
                                    onShowMessage("Gagal mengekspor PDF: ${e.localizedMessage}")
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("export_pdf_button")
                        ) {
                            Icon(
                                imageVector = AppIcons.PictureAsPdf,
                                contentDescription = "Ekspor PDF",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("PDF")
                        }
                    }

                    // Send Formatted Summary to WhatsApp
                    Button(
                        onClick = {
                            val singleRate = summaries.singleOrNull()?.effectiveHourlyRate?.takeIf { it > 0L }
                            val msg = ReportExportUtils.buildWhatsAppSummaryMessage(
                                workspaceName = workspace.name,
                                scopeLabel = selectedMemberLabel,
                                periodLabel = periodLabel,
                                entries = filteredEntries,
                                approvedMinutes = totalApprovedMinutes,
                                pendingMinutes = totalPendingMinutes,
                                includePayEstimate = anyRateActive,
                                memberRatesById = ratesByMember,
                                singleMemberHourlyRate = singleRate,
                                totalApprovedPay = totalApprovedPay
                            )
                            ReportExportUtils.shareTextToWhatsApp(context, msg)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = WhatsAppGreen,
                            contentColor = WhatsAppOnGreen
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("export_whatsapp_summary_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = "Kirim ke WhatsApp",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Kirim Ringkasan Lembur ke WhatsApp")
                    }
                }
            }
        }

        // Per-Member Recap Breakdown Table/Cards (Weekly & Monthly Approved Hours)
        item {
            Text(
                text = "Rekap Per Anggota (Mingguan & Bulanan)",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        if (summaries.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "Belum Ada Data Anggota",
                    subtitle = "Data rekap akan tampil otomatis setelah anggota bergabung dan mencatat lembur."
                )
            }
        } else {
            items(summaries, key = { it.memberId }) { s ->
                MemberRecapCard(
                    summary = s,
                    periodLabel = periodLabel,
                    showPayEstimate = showPayEstimate
                )
            }
        }

        // Detailed entries for selected period
        item {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Rincian Catatan (${filteredEntries.size})",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        if (filteredEntries.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "Tidak Ada Catatan pada Periode Ini",
                    subtitle = "Coba ubah filter periode atau anggota untuk melihat riwayat lembur lainnya."
                )
            }
        } else {
            items(filteredEntries, key = { "recap_${it.id}" }) { entry ->
                val rate = ratesByMember[entry.memberId] ?: 0L
                val entryPay = if (anyRateActive && rate > 0L && entry.parsedStatus == OvertimeStatus.APPROVED) {
                    OvertimeTimeUtils.calculateOvertimePay(entry.durationMinutes.toInt(), rate)
                } else null
                OvertimeEntryCard(
                    entry = entry,
                    showMemberHeader = isAdmin,
                    estimatedPayRupiah = entryPay
                )
            }
        }
    }
}

@Composable
private fun MemberRecapCard(
    summary: MemberOvertimeSummary,
    periodLabel: String,
    showPayEstimate: Boolean
) {
    val statusColors = LocalStatusColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = summary.memberName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = summary.division,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                MemberRoleBadge(role = summary.role)
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RecapMetricPill(
                    label = "Minggu Ini",
                    value = OvertimeTimeUtils.formatDurationCompact(summary.approvedWeekMinutes),
                    modifier = Modifier.weight(1f)
                )
                RecapMetricPill(
                    label = "Bulan Ini",
                    value = OvertimeTimeUtils.formatDurationCompact(summary.approvedMonthMinutes),
                    modifier = Modifier.weight(1f)
                )
                RecapMetricPill(
                    label = "Filter Aktif",
                    value = OvertimeTimeUtils.formatDurationCompact(summary.approvedPeriodMinutes),
                    highlighted = true,
                    modifier = Modifier.weight(1f)
                )
            }

            if (showPayEstimate && summary.effectiveHourlyRate > 0L) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = statusColors.approvedContainer.copy(alpha = 0.65f),
                    contentColor = statusColors.onApprovedContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Total Estimasi Jasa Lembur",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Tarif: ${OvertimeTimeUtils.formatRupiah(summary.effectiveHourlyRate)}/jam",
                                style = MaterialTheme.typography.labelSmall,
                                color = statusColors.onApprovedContainer.copy(alpha = 0.8f)
                            )
                        }
                        Text(
                            text = OvertimeTimeUtils.formatRupiah(summary.approvedPeriodPay),
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Periode $periodLabel: ${summary.approvedCount} disetujui • ${summary.pendingCount} menunggu • ${summary.rejectedCount} ditolak",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun RecapMetricPill(
    label: String,
    value: String,
    highlighted: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = if (highlighted) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
        }
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (highlighted) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleSmall,
                color = if (highlighted) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
