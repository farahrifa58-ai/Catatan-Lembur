package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.MemberRole
import com.example.model.OvertimeEntry
import com.example.model.OvertimeStatus
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalStatusColors
import com.example.util.OvertimeTimeUtils

/**
 * Executive Soft Neumorphism container card:
 * - Light mode: crisp white card with soft ambient shadow & subtle cool hairline border on #F4F6FA canvas
 * - Dark mode: elevated #181E2B card with clean 1.dp border on #11151E canvas
 */
@Composable
fun SoftNeumorphicCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color? = null,
    elevation: Dp? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val statusColors = LocalStatusColors.current
    val resolvedBorder = borderColor ?: statusColors.cardBorder
    val resolvedElevation = elevation ?: if (statusColors.isDark) 7.dp else 9.dp
    val opaqueContainer = if (containerColor.alpha < 1f) {
        containerColor.compositeOver(MaterialTheme.colorScheme.surface)
    } else {
        containerColor
    }
    val bevelBrush = if (statusColors.isDark) {
        Brush.verticalGradient(
            colors = listOf(Color(0xFF3E4E6E), resolvedBorder)
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(Color.White, resolvedBorder)
        )
    }
    val ambientShadow = if (statusColors.isDark) {
        Color.Black.copy(alpha = 0.65f)
    } else {
        Color(0xFF475569).copy(alpha = 0.34f)
    }
    val spotShadow = if (statusColors.isDark) {
        Color.Black.copy(alpha = 0.75f)
    } else {
        Color(0xFF1E3A8A).copy(alpha = 0.24f)
    }
    val cardModifier = modifier.shadow(
        elevation = resolvedElevation,
        shape = shape,
        clip = false,
        ambientColor = ambientShadow,
        spotColor = spotShadow
    )

    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = cardModifier,
            shape = shape,
            color = opaqueContainer,
            border = BorderStroke(1.2.dp, bevelBrush),
            shadowElevation = 0.dp,
            tonalElevation = 0.dp
        ) {
            Column(content = content)
        }
    } else {
        Surface(
            modifier = cardModifier,
            shape = shape,
            color = opaqueContainer,
            border = BorderStroke(1.2.dp, bevelBrush),
            shadowElevation = 0.dp,
            tonalElevation = 0.dp
        ) {
            Column(content = content)
        }
    }
}

/**
 * Full-width executive top header with Royal Indigo -> Deep Slate gradient,
 * edge-to-edge statusBarsPadding, and crisp hairline divider.
 */
@Composable
fun FlatTopHeaderBar(
    title: String,
    subtitle: String? = null,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: @Composable () -> Unit = {}
) {
    val statusColors = LocalStatusColors.current
    val headerBrush = Brush.horizontalGradient(
        colors = listOf(statusColors.headerBackgroundStart, statusColors.headerBackgroundEnd)
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(headerBrush)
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
                color = statusColors.onHeaderBackground.copy(alpha = 0.14f)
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
    rateBreakdownLabel: String? = null,
    canEditOrCancel: Boolean = false,
    canAdminReview: Boolean = false,
    blockedSelfReviewNotice: String? = null,
    onEditClick: (() -> Unit)? = null,
    onCancelClick: (() -> Unit)? = null,
    onApproveClick: (() -> Unit)? = null,
    onRejectClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val statusColors = LocalStatusColors.current

    SoftNeumorphicCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (showMemberHeader) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = entry.memberName,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (!entry.submitterRole.isNullOrBlank()) {
                                MemberRoleBadge(role = entry.parsedSubmitterRole)
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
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
                        shape = RoundedCornerShape(12.dp)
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
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColors.onApprovedContainer,
                            modifier = Modifier.testTag("entry_estimated_pay_${entry.id}")
                        )
                    }
                }
            }

            if (!rateBreakdownLabel.isNullOrBlank() && rateBreakdownLabel != "-") {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Rincian Tarif: $rateBreakdownLabel",
                    fontFamily = JetBrainsMono,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = entry.notes,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Transparency line: which admin approved/rejected + timestamp
            val reviewerName = entry.effectiveReviewerName()
            if (!reviewerName.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                val actionWord = when (entry.parsedStatus) {
                    OvertimeStatus.APPROVED -> "Disetujui oleh"
                    OvertimeStatus.REJECTED -> "Ditolak oleh"
                    OvertimeStatus.PENDING -> "Diproses oleh"
                }
                val reviewedTime = OvertimeTimeUtils.formatTimestampIndonesian(entry.effectiveReviewedAt())
                val reviewerLine = if (reviewedTime.isNotBlank()) {
                    "$actionWord: $reviewerName • $reviewedTime"
                } else {
                    "$actionWord: $reviewerName"
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = AppIcons.VerifiedUser,
                        contentDescription = "Admin penyetuju",
                        modifier = Modifier.size(15.dp),
                        tint = if (entry.parsedStatus == OvertimeStatus.APPROVED) {
                            statusColors.onApprovedContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    Text(
                        text = reviewerLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.testTag("entry_reviewer_${entry.id}")
                    )
                }
            }

            // Rejection reason callout
            if (entry.parsedStatus == OvertimeStatus.REJECTED && !entry.rejectionReason.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    color = statusColors.rejectedContainer.copy(alpha = 0.75f),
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

            // Peer-admin review notice if multi-admin views own overtime entry
            if (!blockedSelfReviewNotice.isNullOrBlank() && entry.parsedStatus == OvertimeStatus.PENDING) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    color = statusColors.pendingContainer.copy(alpha = 0.7f),
                    contentColor = statusColors.onPendingContainer,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = blockedSelfReviewNotice,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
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
                                .height(48.dp)
                                .testTag("reject_entry_${entry.id}"),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f))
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
                            colors = ButtonDefaults.buttonColors(
                                containerColor = statusColors.approvedAccent,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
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
    SoftNeumorphicCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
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
                Button(
                    onClick = onAction,
                    modifier = Modifier.height(48.dp)
                ) {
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
                    title = "Masuk Google & Pilih Peran Jelas",
                    body = "Daftar/Masuk sebagai ADMIN (buat tim baru atau gabung dengan kode hingga maksimal 10 Admin) atau sebagai ANGGOTA (tanpa batas jumlah). Pendaftar baru menunggu persetujuan real-time dari Admin tim."
                )
                GuideStepItem(
                    number = "2",
                    title = "Catat Lembur & Lintas Tengah Malam",
                    body = "Anggota maupun Admin dapat mengajukan lembur. Pilih tanggal, jam mulai, jam selesai, dan catatan tugas. Durasi lintas tengah malam (22:00 s/d 02:00 = 4 jam) dihitung otomatis."
                )
                GuideStepItem(
                    number = "3",
                    title = "Persetujuan Real-Time & Tarif Opsional",
                    body = "Admin dapat menyetujui anggota baru & pengajuan lembur secara real-time (lembur Admin disetujui oleh Admin lain jika tim memiliki >1 Admin). Tarif per jam (Rata atau Bertingkat Jam ke-1, ke-2, ke-3+) bersifat opsional."
                )
                GuideStepItem(
                    number = "4",
                    title = "Laporan Lengkap & Ekspor PDF A4 / Excel",
                    body = "Filter periode Hari Ini, Tanggal Spesifik, Mingguan, atau Bulanan serta per anggota. Ekspor PDF A4 siap cetak, Excel (.xlsx) dengan rincian tarif & tanda tangan, atau kirim ke WhatsApp."
                )
                GuideStepItem(
                    number = "5",
                    title = "Sinkronisasi iOS & Android Real-Time",
                    body = "Pengguna iPhone/iOS dapat mengakses Portal Web Safari yang terhubung ke database Firebase yang sama persis dengan Android."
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
