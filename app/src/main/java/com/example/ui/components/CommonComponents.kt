package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.MemberRole
import com.example.model.OvertimeEntry
import com.example.model.OvertimeStatus
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalStatusColors
import com.example.util.OvertimeTimeUtils

/**
 * Full-width flat top header with crisp straight bottom edge (0.dp corners),
 * edge-to-edge statusBarsPadding, and subtle hairline divider.
 */
@Composable
fun FlatTopHeaderBar(
    title: String,
    subtitle: String? = null,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: @Composable () -> Unit = {}
) {
    val statusColors = LocalStatusColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RectangleShape,
        color = statusColors.headerBackground,
        contentColor = statusColors.onHeaderBackground,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (navigationIcon != null) {
                    navigationIcon()
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = statusColors.onHeaderBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = statusColors.headerSubtitle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    actions()
                }
            }
            HorizontalDivider(
                thickness = 1.dp,
                color = statusColors.onHeaderBackground.copy(alpha = 0.12f)
            )
        }
    }
}

@Composable
fun OvertimeStatusBadge(status: OvertimeStatus, modifier: Modifier = Modifier) {
    val colors = LocalStatusColors.current
    val (bg, fg, icon) = when (status) {
        OvertimeStatus.APPROVED -> Triple(
            colors.approvedContainer,
            colors.onApprovedContainer,
            Icons.Outlined.CheckCircle
        )
        OvertimeStatus.PENDING -> Triple(
            colors.pendingContainer,
            colors.onPendingContainer,
            AppIcons.PendingActions
        )
        OvertimeStatus.REJECTED -> Triple(
            colors.rejectedContainer,
            colors.onRejectedContainer,
            AppIcons.Cancel
        )
    }

    Surface(
        modifier = modifier,
        color = bg,
        contentColor = fg,
        shape = RoundedCornerShape(999.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = status.label,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = status.label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun MemberRoleBadge(role: MemberRole, modifier: Modifier = Modifier) {
    val (bg, fg) = when (role) {
        MemberRole.PRIMARY_ADMIN -> MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.onPrimary
        MemberRole.ADMIN -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        MemberRole.MEMBER -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        modifier = modifier,
        color = bg,
        contentColor = fg,
        shape = RoundedCornerShape(6.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (role.isAdminRole) {
                Icon(
                    imageVector = AppIcons.AdminPanelSettings,
                    contentDescription = role.label,
                    modifier = Modifier.size(13.dp)
                )
            }
            Text(
                text = role.label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun OvertimeEntryCard(
    entry: OvertimeEntry,
    showMemberHeader: Boolean,
    estimatedPayRupiah: Long? = null,
    canEditOrCancel: Boolean = false,
    canAdminReview: Boolean = false,
    onEditClick: (() -> Unit)? = null,
    onCancelClick: (() -> Unit)? = null,
    onApproveClick: (() -> Unit)? = null,
    onRejectClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val statusColors = LocalStatusColors.current

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (showMemberHeader) {
                        Text(
                            text = entry.memberName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${entry.memberDivision}  •  ${OvertimeTimeUtils.formatDateIndonesian(entry.dateIso)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            text = OvertimeTimeUtils.formatDateIndonesian(entry.dateIso),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                OvertimeStatusBadge(status = entry.parsedStatus)
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Time range & calculated duration row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(10.dp)
                    )
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (entry.overnight) AppIcons.NightsStay else AppIcons.AccessTime,
                        contentDescription = "Rentang waktu",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "${entry.startTime} – ${entry.endTime}",
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (entry.overnight) {
                            Text(
                                text = "Lintas tengah malam (+1 hari)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = OvertimeTimeUtils.formatDuration(entry.durationMinutes.toInt()),
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    if (entry.parsedStatus == OvertimeStatus.APPROVED && estimatedPayRupiah != null && estimatedPayRupiah > 0L) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = OvertimeTimeUtils.formatRupiah(estimatedPayRupiah),
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColors.onApprovedContainer,
                            modifier = Modifier.testTag("entry_estimated_pay_${entry.id}")
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = entry.notes,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Transparency line: which admin approved/rejected
            if (!entry.reviewedByName.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                val actionWord = if (entry.parsedStatus == OvertimeStatus.APPROVED) "Disetujui" else "Ditolak"
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = AppIcons.VerifiedUser,
                        contentDescription = "Admin peninjau",
                        modifier = Modifier.size(15.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "$actionWord oleh ${entry.reviewedByName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // Rejection reason callout
            if (entry.parsedStatus == OvertimeStatus.REJECTED && !entry.rejectionReason.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    color = statusColors.rejectedContainer.copy(alpha = 0.7f),
                    contentColor = statusColors.onRejectedContainer,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Catatan Admin: ${entry.rejectionReason}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }
            }

            // Member Pending actions (Edit & Cancel)
            if (canEditOrCancel && entry.parsedStatus == OvertimeStatus.PENDING) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onCancelClick != null) {
                        TextButton(
                            onClick = onCancelClick,
                            colors = ButtonDefaults.textButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            modifier = Modifier.testTag("cancel_entry_${entry.id}")
                        ) {
                            Icon(
                                imageVector = AppIcons.DeleteOutline,
                                contentDescription = "Batalkan pengajuan",
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Batalkan")
                        }
                    }
                    if (onEditClick != null) {
                        Spacer(modifier = Modifier.width(6.dp))
                        OutlinedButton(
                            onClick = onEditClick,
                            modifier = Modifier.testTag("edit_entry_${entry.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = "Edit pengajuan",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Edit")
                        }
                    }
                }
            }

            // Admin 1-Click Approval / Reject actions
            if (canAdminReview && entry.parsedStatus == OvertimeStatus.PENDING) {
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (onRejectClick != null) {
                        OutlinedButton(
                            onClick = onRejectClick,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("reject_entry_${entry.id}"),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f))
                        ) {
                            Icon(
                                imageVector = AppIcons.Cancel,
                                contentDescription = "Tolak lembur",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Tolak")
                        }
                    }
                    if (onApproveClick != null) {
                        Button(
                            onClick = onApproveClick,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("approve_entry_${entry.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = "Setujui lembur",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Setujui")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EmptyStateCard(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(
                        MaterialTheme.colorScheme.primaryContainer,
                        RoundedCornerShape(12.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = AppIcons.AccessTime,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(14.dp))
                Button(onClick = onAction) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
fun QuickGuideDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = AppIcons.HelpOutline,
                contentDescription = "Panduan",
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = "Panduan Singkat Catat Lembur",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GuideStepItem(
                    number = "1",
                    title = "Buat Tim atau Gabung via Kode",
                    body = "Admin Utama membuat Tim baru untuk mendapatkan Kode Tim (LMB-XXXXXX) dan Link Portal Web yang siap dibagikan ke WhatsApp. Anggota cukup memasukkan Kode Tim, Nama, Divisi, dan PIN 4–6 digit."
                )
                GuideStepItem(
                    number = "2",
                    title = "Catat Lembur & Lintas Tengah Malam",
                    body = "Pilih tanggal, jam mulai, jam selesai, dan keterangan tugas. Sistem menghitung durasi otomatis — termasuk lembur lintas tengah malam (contoh 22:00 s/d 02:00 = 4 jam)."
                )
                GuideStepItem(
                    number = "3",
                    title = "Approval Multi-Admin (Hingga 10 Admin)",
                    body = "Admin Utama dapat mengangkat hingga 10 Admin di menu Tim. Setiap Admin dapat menyetujui lembur dalam 1 klik atau menolak beserta catatan alasan. Nama Admin pemroses tercatat transparan."
                )
                GuideStepItem(
                    number = "4",
                    title = "Rekap Otomatis & Ekspor Excel/PDF/WA",
                    body = "Statistik mingguan, bulanan, dan tahunan hanya menghitung lembur berstatus Disetujui. Gunakan tab Rekap untuk ekspor file Excel (.xlsx), PDF siap cetak, atau kirim ringkasan rapi ke WhatsApp."
                )
                GuideStepItem(
                    number = "5",
                    title = "Mode Demo Instan",
                    body = "Gunakan tombol Coba Mode Demo untuk langsung mencoba 1 Tim lengkap berisi 5 Admin, 5 Anggota, dan 12 riwayat lembur. Anda juga dapat berganti peran demo dari header atas."
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                modifier = Modifier.testTag("close_guide_button")
            ) {
                Text("Mengerti")
            }
        }
    )
}

@Composable
private fun GuideStepItem(number: String, title: String, body: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .background(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(6.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = number,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
