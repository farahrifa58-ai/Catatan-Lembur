package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.model.AppThemeMode
import com.example.model.MemberRole
import com.example.model.Workspace
import com.example.model.WorkspaceMember
import com.example.ui.components.AppIcons
import com.example.ui.components.MemberRoleBadge
import com.example.ui.components.QuickGuideDialog
import com.example.ui.theme.JetBrainsMono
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
    onUpdateWorkspaceDefaultRate: (Long) -> Unit,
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
    val portalUrl = workspace.webPortalUrl?.takeIf { it.isNotBlank() }
        ?: OvertimeTimeUtils.buildWebPortalUrl(workspace.joinCode)

    val ownEffectiveRate = activeMember.effectiveHourlyRate(workspace.defaultHourlyRate)
    val hasAnyConfiguredRate = ownEffectiveRate > 0L ||
        (isAdmin && (workspace.defaultHourlyRate > 0L || members.any { it.hourlyRate > 0L }))

    var showProfileDialog by remember { mutableStateOf(false) }
    var showGuideDialog by remember { mutableStateOf(false) }
    var showTeamRateDialog by remember { mutableStateOf(false) }
    var editingRateMember by remember { mutableStateOf<WorkspaceMember?>(null) }

    fun copyToClipboard(label: String, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        onShowMessage("$label disalin ke clipboard.")
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Invite Code & Responsive Web Portal Share Card
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = workspace.name,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Kode Bergabung & Portal Web (iOS / Desktop)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (workspace.demoMode) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "MODE DEMO",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    // Join Code Box
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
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

                    // Web Portal URL row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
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
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { copyToClipboard("Link Portal Web", portalUrl) }) {
                            Text("Salin Link")
                        }
                    }

                    // WhatsApp Share Button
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
            }
        }

        // Demo Persona Switcher Banner (only when workspace.demoMode == true)
        if (workspace.demoMode) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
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
        }

        // Optional Hourly Overtime Rate & Estimate Toggle Card
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("hourly_rate_settings_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = AppIcons.Payments,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Tarif / Jasa Lembur per Jam (Opsional)",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Kosongkan (Rp 0) jika hanya ingin mencatat durasi jam murni.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Own Rate Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                RoundedCornerShape(10.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Tarif Lembur Anda",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val ownRateText = when {
                                activeMember.hourlyRate > 0L -> "${OvertimeTimeUtils.formatRupiah(activeMember.hourlyRate)} / jam (Khusus)"
                                workspace.defaultHourlyRate > 0L -> "${OvertimeTimeUtils.formatRupiah(workspace.defaultHourlyRate)} / jam (Default Tim)"
                                else -> "Belum diatur (Rp 0)"
                            }
                            Text(
                                text = ownRateText,
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        OutlinedButton(
                            onClick = { showProfileDialog = true },
                            enabled = !isBusy,
                            modifier = Modifier.testTag("edit_own_hourly_rate_button")
                        ) {
                            Text("Atur")
                        }
                    }

                    // Admin-only Team Default Hourly Rate Row
                    if (isAdmin) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                    RoundedCornerShape(10.dp)
                                )
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Tarif Default Tim (Pengaturan Admin)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = if (workspace.defaultHourlyRate > 0L) {
                                        "${OvertimeTimeUtils.formatRupiah(workspace.defaultHourlyRate)} / jam"
                                    } else {
                                        "Belum diatur (Rp 0)"
                                    },
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.testTag("team_default_rate_text")
                                )
                            }
                            OutlinedButton(
                                onClick = { showTeamRateDialog = true },
                                enabled = !isBusy,
                                modifier = Modifier.testTag("edit_team_default_rate_button")
                            ) {
                                Text("Atur Tim")
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Toggle "Tampilkan Estimasi Uang Lembur"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Tampilkan Estimasi Uang Lembur",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = when {
                                    !hasAnyConfiguredRate -> "Otomatis tersembunyi karena tarif kosong (Rp 0)."
                                    showPayEstimate -> "Aktif — nominal Rupiah tampil di dashboard, rekap & ekspor."
                                    else -> "Dimatikan — seluruh nominal Rupiah disembunyikan sementara."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = showPayEstimate && hasAnyConfiguredRate,
                            enabled = hasAnyConfiguredRate,
                            onCheckedChange = { onSetShowPayEstimate(it) },
                            modifier = Modifier.testTag("toggle_show_pay_estimate")
                        )
                    }
                }
            }
        }

        // Multi-Admin & Members Roster Header (up to 10 Admins)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Anggota & Multi-Admin (${members.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = if (isPrimaryAdmin) {
                            "Anda dapat mengangkat hingga 10 Admin atau mengatur tarif khusus per anggota"
                        } else if (isAdmin) {
                            "Daftar Admin & Anggota — Anda dapat mengatur tarif lembur khusus per anggota"
                        } else {
                            "Daftar Admin & Anggota aktif dalam tim ini"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = AppIcons.AdminPanelSettings,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "$adminCount / 10 Admin",
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }

        items(members, key = { it.id }) { m ->
            val role = m.parsedRole
            val canToggleRole = isPrimaryAdmin && role != MemberRole.PRIMARY_ADMIN
            val effectiveRate = m.effectiveHourlyRate(workspace.defaultHourlyRate)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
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
                            if (effectiveRate > 0L) {
                                Spacer(modifier = Modifier.height(3.dp))
                                val rateOrigin = if (m.hourlyRate > 0L) "Khusus" else "Default Tim"
                                Text(
                                    text = "Tarif: ${OvertimeTimeUtils.formatRupiah(effectiveRate)}/jam ($rateOrigin)",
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

                    if (isAdmin) {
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
        }

        // App Preferences, PIN Security, Quick Guide & Account Controls
        item {
            Spacer(modifier = Modifier.height(4.dp))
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
                    Text(
                        text = "Pengaturan & Keamanan",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    // Theme Selector (Light / Dark / System)
                    Text(
                        text = "Tampilan Tema",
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
                                label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) },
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
        }
    }

    if (showProfileDialog) {
        EditProfilePinDialog(
            member = activeMember,
            workspaceDefaultRate = workspace.defaultHourlyRate,
            isBusy = isBusy,
            onDismiss = { showProfileDialog = false },
            onSave = { name, div, pin, rate ->
                showProfileDialog = false
                onUpdateOwnProfile(name, div, pin, rate)
            }
        )
    }

    if (showTeamRateDialog) {
        HourlyRateDialog(
            title = "Tarif Default Tim per Jam",
            subtitle = "Berlaku untuk seluruh anggota yang tidak memiliki tarif khusus. Kosongkan atau isi 0 untuk menonaktifkan.",
            initialRate = workspace.defaultHourlyRate,
            isBusy = isBusy,
            onDismiss = { showTeamRateDialog = false },
            onSave = { newRate ->
                showTeamRateDialog = false
                onUpdateWorkspaceDefaultRate(newRate)
            }
        )
    }

    editingRateMember?.let { target ->
        HourlyRateDialog(
            title = "Tarif Khusus • ${target.fullName}",
            subtitle = if (workspace.defaultHourlyRate > 0L) {
                "Kosongkan (0) agar mengikuti Tarif Default Tim (${OvertimeTimeUtils.formatRupiah(workspace.defaultHourlyRate)}/jam)."
            } else {
                "Isi tarif jasa lembur per jam khusus untuk ${target.fullName} (${target.division}). Kosongkan untuk Rp 0."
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
private fun HourlyRateDialog(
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
                        val digits = input.filter { it.isDigit() }.take(9)
                        rateInput = digits
                    },
                    label = { Text("Tarif Jasa Lembur per Jam (Rp)") },
                    placeholder = { Text("Contoh: 50000") },
                    prefix = { Text("Rp ") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    supportingText = {
                        Text(
                            if (parsedRate > 0L) {
                                "Pratinjau: ${OvertimeTimeUtils.formatRupiah(parsedRate)} / jam"
                            } else {
                                "Kosong / Rp 0 — estimasi uang lembur tidak ditampilkan"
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
    workspaceDefaultRate: Long,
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
        title = { Text("Ubah Profil, PIN & Tarif") },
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
                OutlinedTextField(
                    value = rateInput,
                    onValueChange = { input ->
                        rateInput = input.filter { it.isDigit() }.take(9)
                        error = null
                    },
                    label = { Text("Tarif Jasa Lembur per Jam (Rp, Opsional)") },
                    placeholder = { Text("Kosongkan jika tidak perlu") },
                    prefix = { Text("Rp ") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    supportingText = {
                        Text(
                            when {
                                parsedRate > 0L -> "${OvertimeTimeUtils.formatRupiah(parsedRate)} / jam"
                                workspaceDefaultRate > 0L -> "Kosong — mengikuti Tarif Default Tim (${OvertimeTimeUtils.formatRupiah(workspaceDefaultRate)}/jam)"
                                else -> "Kosong / Rp 0 — fokus pencatatan jam murni"
                            }
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_own_hourly_rate")
                )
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
                            parsedRate.coerceIn(0L, 100_000_000L)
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
