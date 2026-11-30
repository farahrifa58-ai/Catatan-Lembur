package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AppThemeMode
import com.example.model.MemberRole
import com.example.model.OvertimeRateMode
import com.example.model.Workspace
import com.example.model.WorkspaceMember
import com.example.ui.components.AppIcons
import com.example.ui.components.MemberRoleBadge
import com.example.ui.components.QuickGuideDialog
import com.example.ui.components.SoftNeumorphicCard
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalStatusColors
import com.example.ui.theme.WhatsAppGreen
import com.example.ui.theme.WhatsAppOnGreen
import com.example.util.OvertimeTimeUtils
import com.example.util.ReportExportUtils

@Composable
fun TeamSettingsScreen(
    workspace: Workspace,
    activeMember: WorkspaceMember,
    members: List<WorkspaceMember>,
    themeMode: AppThemeMode,
    showPayEstimate: Boolean,
    isBusy: Boolean,
    onToggleMemberAdmin: (WorkspaceMember, Boolean) -> Unit,
    onUpdateOwnProfile: (fullName: String, division: String, newPin: String?, hourlyRate: Long?) -> Unit,
    onSetShowPayEstimate: (Boolean) -> Unit,
    onUpdateWorkspaceRateSettings: (
        rateEnabled: Boolean,
        rateMode: OvertimeRateMode,
        defaultHourlyRate: Long,
        tier1HourlyRate: Long,
        tier2HourlyRate: Long,
        tier3PlusHourlyRate: Long
    ) -> Unit,
    onUpdateMemberHourlyRate: (memberId: String, memberName: String, hourlyRate: Long) -> Unit,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onSwitchWorkspace: () -> Unit,
    onOpenDemoPersonaPicker: () -> Unit,
    onSignOut: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val isAdmin = activeMember.parsedRole.isAdminRole
    val isPrimaryAdmin = activeMember.parsedRole == MemberRole.PRIMARY_ADMIN &&
        workspace.ownerUid == activeMember.userId
    val adminCount = members.count { it.parsedRole.isAdminRole }
    val portalUrl = OvertimeTimeUtils.resolveWebPortalUrl(workspace)

    val statusColors = LocalStatusColors.current
    var showProfileDialog by remember { mutableStateOf(false) }
    var showGuideDialog by remember { mutableStateOf(false) }
    var showTeamRateDialog by remember { mutableStateOf(false) }
    var editingRateMember by remember { mutableStateOf<WorkspaceMember?>(null) }

    var expandedInvite by rememberSaveable { mutableStateOf(false) }
    var expandedRates by rememberSaveable { mutableStateOf(false) }
    var expandedMembers by rememberSaveable { mutableStateOf(false) }
    var expandedSettings by rememberSaveable { mutableStateOf(false) }

    fun copyToClipboard(label: String, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        onShowMessage("$label disalin ke clipboard.")
    }

    Column(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.background)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .background(MaterialTheme.colorScheme.background)
            .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Pengaturan Tim & Workspace",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Ketuk kartu di bawah untuk membuka atau menutup detail",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Demo Persona Switcher Banner
        if (workspace.demoMode) {
            SoftNeumorphicCard(
                shape = RoundedCornerShape(14.dp),
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Simulasi Peran Demo",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = "Aktif sebagai ${activeMember.fullName} (${activeMember.parsedRole.label})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = onOpenDemoPersonaPicker,
                        modifier = Modifier.testTag("switch_demo_persona_button")
                    ) {
                        Text("Ganti Peran")
                    }
                }
            }
        }

        // Card 1: Invite Code & Web Portal (Collapsible)
        ExpandableTeamSectionCard(
                title = workspace.name,
                subtitle = "Kode: ${workspace.joinCode} • Portal iOS & Desktop",
                icon = AppIcons.Language,
                badgeText = workspace.joinCode,
                badgeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                badgeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                expanded = expandedInvite,
                onToggle = { expandedInvite = !expandedInvite },
                headerTestTag = "team_section_invite_card"
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                            RoundedCornerShape(12.dp)
                        )
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "KODE TIM UNIK",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = workspace.joinCode,
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("workspace_join_code_text")
                        )
                    }
                    OutlinedButton(
                        onClick = { copyToClipboard("Kode Tim", workspace.joinCode) },
                        modifier = Modifier.testTag("copy_join_code_button")
                    ) {
                        Icon(
                            imageVector = AppIcons.ContentCopy,
                            contentDescription = "Salin kode",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Salin")
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            RoundedCornerShape(10.dp)
                        )
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = AppIcons.Language,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = portalUrl,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { copyToClipboard("Link Portal Web", portalUrl) }) {
                        Text("Salin Link")
                    }
                }

                Button(
                    onClick = {
                        val msg = ReportExportUtils.buildWhatsAppInviteMessage(
                            workspaceName = workspace.name,
                            joinCode = workspace.joinCode,
                            webPortalUrl = portalUrl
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
                        .testTag("share_invite_whatsapp_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Bagikan Kode & Link Web ke WhatsApp")
                }
        }

        // Card 2: Optional Overtime Rate & Flat / Tiered Rate (Collapsible)
        ExpandableTeamSectionCard(
                title = "Tarif & Upah Lembur",
                subtitle = if (workspace.rateEnabled) {
                    "${workspace.parsedRateMode.label} • ${OvertimeTimeUtils.describeRateSummary(workspace)}"
                } else {
                    "Nonaktif — Fokus total durasi jam lembur"
                },
                icon = AppIcons.Payments,
                badgeText = if (workspace.rateEnabled) "Aktif" else "Nonaktif",
                badgeContainerColor = if (workspace.rateEnabled) statusColors.approvedContainer else MaterialTheme.colorScheme.surfaceVariant,
                badgeContentColor = if (workspace.rateEnabled) statusColors.onApprovedContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                expanded = expandedRates,
                onToggle = { expandedRates = !expandedRates },
                headerTestTag = "hourly_rate_settings_card"
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Aktifkan Perhitungan Tarif / Upah Lembur",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (workspace.rateEnabled) {
                                "Aktif — mendukung Tarif Rata atau Bertingkat (Jam ke-1, ke-2, ke-3+)."
                            } else {
                                "Nonaktif — aplikasi hanya menghitung total durasi jam lembur tanpa kolom Rupiah."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    if (isAdmin) {
                        Switch(
                            checked = workspace.rateEnabled,
                            enabled = !isBusy,
                            onCheckedChange = { enabled ->
                                onUpdateWorkspaceRateSettings(
                                    enabled,
                                    workspace.parsedRateMode,
                                    workspace.defaultHourlyRate,
                                    workspace.tier1HourlyRate,
                                    workspace.tier2HourlyRate,
                                    workspace.tier3PlusHourlyRate
                                )
                            },
                            modifier = Modifier.testTag("switch_workspace_rate_enabled")
                        )
                    }
                }

                if (workspace.rateEnabled) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Mode Tarif Tim: ${workspace.parsedRateMode.label}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = OvertimeTimeUtils.describeRateSummary(workspace),
                                        fontFamily = JetBrainsMono,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.testTag("team_default_rate_text")
                                    )
                                }
                                if (isAdmin) {
                                    OutlinedButton(
                                        onClick = { showTeamRateDialog = true },
                                        enabled = !isBusy,
                                        modifier = Modifier.testTag("edit_team_default_rate_button")
                                    ) {
                                        Text("Atur Tarif")
                                    }
                                }
                            }

                            if (workspace.parsedRateMode == OvertimeRateMode.TIERED) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    TierPreviewChip(
                                        label = "Jam ke-1",
                                        amount = workspace.tier1HourlyRate,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TierPreviewChip(
                                        label = "Jam ke-2",
                                        amount = workspace.tier2HourlyRate,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TierPreviewChip(
                                        label = "Jam ke-3+",
                                        amount = workspace.tier3PlusHourlyRate,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    if (isAdmin) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = workspace.parsedRateMode == OvertimeRateMode.FLAT,
                                onClick = {
                                    if (workspace.parsedRateMode != OvertimeRateMode.FLAT) {
                                        onUpdateWorkspaceRateSettings(
                                            true,
                                            OvertimeRateMode.FLAT,
                                            workspace.defaultHourlyRate,
                                            workspace.tier1HourlyRate,
                                            workspace.tier2HourlyRate,
                                            workspace.tier3PlusHourlyRate
                                        )
                                    }
                                },
                                label = { Text("Mode A: Rata / Jam") },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("rate_mode_flat_chip")
                            )
                            FilterChip(
                                selected = workspace.parsedRateMode == OvertimeRateMode.TIERED,
                                onClick = {
                                    if (workspace.parsedRateMode != OvertimeRateMode.TIERED) {
                                        onUpdateWorkspaceRateSettings(
                                            true,
                                            OvertimeRateMode.TIERED,
                                            workspace.defaultHourlyRate,
                                            workspace.tier1HourlyRate,
                                            workspace.tier2HourlyRate,
                                            workspace.tier3PlusHourlyRate
                                        )
                                    }
                                },
                                label = { Text("Mode B: Bertingkat") },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("rate_mode_tiered_chip")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Tampilkan Estimasi Upah di Layar",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (showPayEstimate) {
                                    "Aktif — nominal Rupiah tampil di ringkasan, rekap & ekspor."
                                } else {
                                    "Disembunyikan di perangkat ini — fokus durasi jam saja."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = showPayEstimate,
                            onCheckedChange = { onSetShowPayEstimate(it) },
                            modifier = Modifier.testTag("toggle_show_pay_estimate")
                        )
                    }
                }
        }

        // Card 3: Members & Multi-Admin Roster (Collapsible)
        ExpandableTeamSectionCard(
                title = "Anggota & Multi-Admin (${members.size})",
                subtitle = if (isPrimaryAdmin) {
                    "Angkat hingga 10 Admin & atur tarif khusus"
                } else {
                    "Daftar Admin & Anggota aktif dalam tim ini"
                },
                icon = AppIcons.GroupsOutlined,
                badgeText = "$adminCount / 10 Admin",
                badgeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                badgeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                expanded = expandedMembers,
                onToggle = { expandedMembers = !expandedMembers },
                headerTestTag = "team_section_members_card"
            ) {
                members.forEachIndexed { index, m ->
                    val role = m.parsedRole
                    val canToggleRole = isPrimaryAdmin && role != MemberRole.PRIMARY_ADMIN
                    val effectiveFlatRate = m.effectiveHourlyRate(workspace.defaultHourlyRate)

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = m.fullName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        MemberRoleBadge(role = role)
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = m.division + if (m.hasPin) "  •  PIN Aktif" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (workspace.rateEnabled && workspace.parsedRateMode == OvertimeRateMode.FLAT && effectiveFlatRate > 0L) {
                                        Spacer(modifier = Modifier.height(3.dp))
                                        val rateOrigin = if (m.hourlyRate > 0L) "Khusus" else "Default Tim"
                                        Text(
                                            text = "Tarif: ${OvertimeTimeUtils.formatRupiah(effectiveFlatRate)}/jam ($rateOrigin)",
                                            fontFamily = JetBrainsMono,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }

                                if (canToggleRole) {
                                    Column(horizontalAlignment = Alignment.End) {
                                        Switch(
                                            checked = role == MemberRole.ADMIN,
                                            enabled = !isBusy && (role == MemberRole.ADMIN || adminCount < 10),
                                            onCheckedChange = { checked -> onToggleMemberAdmin(m, checked) },
                                            modifier = Modifier.testTag("toggle_admin_${m.id}")
                                        )
                                        Text(
                                            text = if (role == MemberRole.ADMIN) "Admin" else "Jadikan Admin",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            if (isAdmin && workspace.rateEnabled && workspace.parsedRateMode == OvertimeRateMode.FLAT) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(
                                        onClick = { editingRateMember = m },
                                        enabled = !isBusy,
                                        modifier = Modifier.testTag("set_member_rate_${m.id}")
                                    ) {
                                        Icon(
                                            imageVector = AppIcons.Payments,
                                            contentDescription = "Atur tarif anggota",
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(if (m.hourlyRate > 0L) "Ubah Tarif Khusus" else "Atur Tarif Khusus")
                                    }
                                }
                            }
                        }
                    }
                    if (index < members.lastIndex) {
                        Spacer(modifier = Modifier.height(2.dp))
                    }
                }
        }

        // Card 4: App Preferences, PIN Security, Quick Guide & Account Controls (Collapsible)
        ExpandableTeamSectionCard(
                title = "Pengaturan, Tema & Akun",
                subtitle = "${themeMode.label} • ${activeMember.fullName}",
                icon = AppIcons.AdminPanelSettings,
                badgeText = null,
                badgeContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                badgeContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                expanded = expandedSettings,
                onToggle = { expandedSettings = !expandedSettings },
                headerTestTag = "team_section_settings_card"
            ) {
                Text(
                    text = "Tampilan Tema (Soft Neumorphism)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = themeMode == mode,
                            onClick = { onSelectThemeMode(mode) },
                            label = {
                                Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("theme_mode_${mode.name.lowercase()}")
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                OutlinedButton(
                    onClick = { showProfileDialog = true },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("edit_profile_pin_button")
                ) {
                    Icon(
                        imageVector = AppIcons.Key,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Ubah Profil, PIN & Tarif Pribadi")
                }

                OutlinedButton(
                    onClick = { showGuideDialog = true },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_guide_button")
                ) {
                    Icon(
                        imageVector = AppIcons.HelpOutline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Panduan Penggunaan Singkat")
                }

                OutlinedButton(
                    onClick = onSwitchWorkspace,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("switch_workspace_button")
                ) {
                    Icon(
                        imageVector = AppIcons.SwapHoriz,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Ganti / Buat Ruang Kerja Tim")
                }

                TextButton(
                    onClick = onSignOut,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_sign_out_button")
                ) {
                    Icon(
                        imageVector = AppIcons.Logout,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Keluar Akun Google")
                }
        }
    }

    if (showProfileDialog) {
        EditProfilePinDialog(
            member = activeMember,
            workspace = workspace,
            isBusy = isBusy,
            onDismiss = { showProfileDialog = false },
            onSave = { name, div, pin, rate ->
                showProfileDialog = false
                onUpdateOwnProfile(name, div, pin, rate)
            }
        )
    }

    if (showTeamRateDialog) {
        TeamRateConfigDialog(
            workspace = workspace,
            isBusy = isBusy,
            onDismiss = { showTeamRateDialog = false },
            onSave = { mode, flatRate, t1, t2, t3 ->
                showTeamRateDialog = false
                onUpdateWorkspaceRateSettings(true, mode, flatRate, t1, t2, t3)
            }
        )
    }

    editingRateMember?.let { target ->
        MemberFlatRateDialog(
            title = "Tarif Khusus • ${target.fullName}",
            subtitle = if (workspace.defaultHourlyRate > 0L) {
                "Kosongkan (0) agar mengikuti Tarif Rata Tim (${OvertimeTimeUtils.formatRupiah(workspace.defaultHourlyRate)}/jam)."
            } else {
                "Isi tarif jasa lembur per jam khusus untuk ${target.fullName} (${target.division})."
            },
            initialRate = target.hourlyRate,
            isBusy = isBusy,
            onDismiss = { editingRateMember = null },
            onSave = { newRate ->
                editingRateMember = null
                onUpdateMemberHourlyRate(target.id, target.fullName, newRate)
            }
        )
    }

    if (showGuideDialog) {
        QuickGuideDialog(onDismiss = { showGuideDialog = false })
    }
}

@Composable
private fun ExpandableTeamSectionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    badgeText: String?,
    badgeContainerColor: Color,
    badgeContentColor: Color,
    expanded: Boolean,
    onToggle: () -> Unit,
    headerTestTag: String,
    content: @Composable ColumnScope.() -> Unit
) {
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        label = "team_card_chevron"
    )

    SoftNeumorphicCard(
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(headerTestTag)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(11.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(21.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (!badgeText.isNullOrBlank()) {
                    Surface(
                        color = badgeContainerColor,
                        contentColor = badgeContentColor,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = badgeText,
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Icon(
                    imageVector = AppIcons.ExpandMore,
                    contentDescription = if (expanded) "Tutup kartu" else "Buka kartu",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(22.dp)
                        .graphicsLayer { rotationZ = chevronRotation }
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        content = content
                    )
                }
            }
        }
    }
}

@Composable
private fun TierPreviewChip(
    label: String,
    amount: Long,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = OvertimeTimeUtils.formatRupiahCompact(amount),
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun TeamRateConfigDialog(
    workspace: Workspace,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        rateMode: OvertimeRateMode,
        flatRate: Long,
        tier1: Long,
        tier2: Long,
        tier3Plus: Long
    ) -> Unit
) {
    var selectedMode by remember(workspace) { mutableStateOf(workspace.parsedRateMode) }
    var flatInput by remember(workspace) {
        mutableStateOf(if (workspace.defaultHourlyRate > 0L) workspace.defaultHourlyRate.toString() else "25000")
    }
    var tier1Input by remember(workspace) {
        mutableStateOf(if (workspace.tier1HourlyRate > 0L) workspace.tier1HourlyRate.toString() else "20000")
    }
    var tier2Input by remember(workspace) {
        mutableStateOf(if (workspace.tier2HourlyRate > 0L) workspace.tier2HourlyRate.toString() else "30000")
    }
    var tier3Input by remember(workspace) {
        mutableStateOf(if (workspace.tier3PlusHourlyRate > 0L) workspace.tier3PlusHourlyRate.toString() else "40000")
    }

    val flatRate = flatInput.toLongOrNull() ?: 0L
    val tier1 = tier1Input.toLongOrNull() ?: 0L
    val tier2 = tier2Input.toLongOrNull() ?: 0L
    val tier3 = tier3Input.toLongOrNull() ?: 0L

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(imageVector = AppIcons.Payments, contentDescription = null) },
        title = { Text("Pengaturan Tarif Lembur Tim") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedMode == OvertimeRateMode.FLAT,
                        onClick = { selectedMode = OvertimeRateMode.FLAT },
                        label = { Text("Rata / Jam") },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = selectedMode == OvertimeRateMode.TIERED,
                        onClick = { selectedMode = OvertimeRateMode.TIERED },
                        label = { Text("Bertingkat") },
                        modifier = Modifier.weight(1f)
                    )
                }

                if (selectedMode == OvertimeRateMode.FLAT) {
                    Text(
                        text = "Mode A — Tarif Rata per Jam berlaku konstan untuk setiap jam lembur (bisa ditimpa per anggota).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = flatInput,
                        onValueChange = { flatInput = it.filter(Char::isDigit).take(9) },
                        label = { Text("Tarif Rata per Jam (Rp)") },
                        placeholder = { Text("25000") },
                        prefix = { Text("Rp ") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        supportingText = {
                            Text("Pratinjau: ${OvertimeTimeUtils.formatRupiah(flatRate)} / jam")
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_hourly_rate_dialog")
                    )
                } else {
                    Text(
                        text = "Mode B — Tarif Bertingkat menghitung proporsional berdasarkan urutan jam lembur dalam satu pengajuan:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = tier1Input,
                        onValueChange = { tier1Input = it.filter(Char::isDigit).take(9) },
                        label = { Text("Jam ke-1 (0–60 menit)") },
                        prefix = { Text("Rp ") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_tier1_rate")
                    )
                    OutlinedTextField(
                        value = tier2Input,
                        onValueChange = { tier2Input = it.filter(Char::isDigit).take(9) },
                        label = { Text("Jam ke-2 (61–120 menit)") },
                        prefix = { Text("Rp ") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_tier2_rate")
                    )
                    OutlinedTextField(
                        value = tier3Input,
                        onValueChange = { tier3Input = it.filter(Char::isDigit).take(9) },
                        label = { Text("Jam ke-3 dan seterusnya") },
                        prefix = { Text("Rp ") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_tier3_rate")
                    )
                    val sample3h = tier1 + tier2 + tier3
                    Text(
                        text = "Contoh lembur 3 jam = ${OvertimeTimeUtils.formatRupiah(sample3h)}",
                        fontFamily = JetBrainsMono,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isBusy,
                modifier = Modifier.testTag("save_hourly_rate_button"),
                onClick = {
                    onSave(
                        selectedMode,
                        flatRate.coerceIn(0L, 100_000_000L),
                        tier1.coerceIn(0L, 100_000_000L),
                        tier2.coerceIn(0L, 100_000_000L),
                        tier3.coerceIn(0L, 100_000_000L)
                    )
                }
            ) {
                Text("Simpan Tarif")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
private fun MemberFlatRateDialog(
    title: String,
    subtitle: String,
    initialRate: Long,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (Long) -> Unit
) {
    var rateInput by remember(initialRate) {
        mutableStateOf(if (initialRate > 0L) initialRate.toString() else "")
    }
    val parsedRate = rateInput.toLongOrNull() ?: 0L

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(imageVector = AppIcons.Payments, contentDescription = null) },
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = rateInput,
                    onValueChange = { input ->
                        rateInput = input.filter { it.isDigit() }.take(9)
                    },
                    label = { Text("Tarif Khusus per Jam (Rp)") },
                    placeholder = { Text("Contoh: 50000") },
                    prefix = { Text("Rp ") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    supportingText = {
                        Text(
                            if (parsedRate > 0L) {
                                "Pratinjau: ${OvertimeTimeUtils.formatRupiah(parsedRate)} / jam"
                            } else {
                                "Kosong (0) — mengikuti tarif rata tim"
                            }
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_hourly_rate_dialog")
                )
            }
        },
        confirmButton = {
            Button(
                enabled = !isBusy,
                modifier = Modifier.testTag("save_hourly_rate_button"),
                onClick = { onSave(parsedRate.coerceIn(0L, 100_000_000L)) }
            ) {
                Text("Simpan Tarif")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
private fun EditProfilePinDialog(
    member: WorkspaceMember,
    workspace: Workspace,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (fullName: String, division: String, newPin: String?, hourlyRate: Long?) -> Unit
) {
    var fullName by remember(member) { mutableStateOf(member.fullName) }
    var division by remember(member) { mutableStateOf(member.division) }
    var newPin by remember { mutableStateOf("") }
    var rateInput by remember(member) {
        mutableStateOf(if (member.hourlyRate > 0L) member.hourlyRate.toString() else "")
    }
    var error by remember { mutableStateOf<String?>(null) }

    val parsedRate = rateInput.toLongOrNull() ?: 0L

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(imageVector = Icons.Outlined.Edit, contentDescription = null) },
        title = { Text("Ubah Profil & PIN") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it; error = null },
                    label = { Text("Nama Lengkap") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = division,
                    onValueChange = { division = it; error = null },
                    label = { Text("Divisi / Jabatan") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (workspace.rateEnabled && workspace.parsedRateMode == OvertimeRateMode.FLAT) {
                    OutlinedTextField(
                        value = rateInput,
                        onValueChange = { input ->
                            rateInput = input.filter { it.isDigit() }.take(9)
                            error = null
                        },
                        label = { Text("Tarif Khusus per Jam (Rp, Opsional)") },
                        placeholder = { Text("Kosongkan jika ikut tim") },
                        prefix = { Text("Rp ") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        supportingText = {
                            Text(
                                when {
                                    parsedRate > 0L -> "${OvertimeTimeUtils.formatRupiah(parsedRate)} / jam"
                                    workspace.defaultHourlyRate > 0L -> "Mengikuti tarif rata tim (${OvertimeTimeUtils.formatRupiah(workspace.defaultHourlyRate)}/jam)"
                                    else -> "Kosong / Rp 0"
                                }
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_own_hourly_rate")
                    )
                }
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { input ->
                        if (input.length <= 6 && input.all { it.isDigit() }) {
                            newPin = input
                            error = null
                        }
                    },
                    label = { Text("PIN Baru 4–6 Digit (Kosongkan jika tetap)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) {
                    Text(
                        text = error!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isBusy,
                onClick = {
                    when {
                        fullName.trim().length < 2 -> error = "Nama minimal 2 karakter."
                        division.trim().isEmpty() -> error = "Divisi wajib diisi."
                        newPin.isNotEmpty() && newPin.length !in 4..6 -> error = "PIN harus 4–6 digit angka."
                        else -> onSave(
                            fullName.trim(),
                            division.trim(),
                            newPin.takeIf { it.isNotEmpty() },
                            if (workspace.rateEnabled && workspace.parsedRateMode == OvertimeRateMode.FLAT) {
                                parsedRate.coerceIn(0L, 100_000_000L)
                            } else null
                        )
                    }
                }
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
