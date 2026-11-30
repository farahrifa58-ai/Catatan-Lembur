package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.model.MemberRole
import com.example.model.Workspace
import com.example.ui.components.AppIcons
import com.example.ui.components.FlatTopHeaderBar
import com.example.ui.components.QuickGuideDialog
import com.example.ui.components.SoftNeumorphicCard
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalStatusColors

@Composable
fun WorkspaceSetupScreen(
    currentUserDisplayName: String,
    existingWorkspaces: List<Workspace>,
    canNavigateBack: Boolean,
    isBusy: Boolean,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onBack: () -> Unit,
    onSelectWorkspace: (String) -> Unit,
    onCreateWorkspace: (teamName: String, ownerName: String, ownerDivision: String, pin: String) -> Unit,
    onJoinWorkspace: (joinCode: String, fullName: String, division: String, pin: String, desiredRole: MemberRole) -> Unit,
    onStartDemoMode: () -> Unit,
    onSignOut: () -> Unit
) {
    val statusColors = LocalStatusColors.current
    var showCreateDialog by remember { mutableStateOf(false) }
    var joinDialogRole by remember { mutableStateOf<MemberRole?>(null) }
    var showGuideDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
    ) {
        FlatTopHeaderBar(
            title = "Pilih Peran & Ruang Kerja",
            subtitle = "Login Google: $currentUserDisplayName",
            navigationIcon = if (canNavigateBack) {
                {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("setup_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            tint = statusColors.onHeaderBackground,
                            contentDescription = "Kembali"
                        )
                    }
                }
            } else {
                null
            },
            actions = {
                IconButton(
                    onClick = { showGuideDialog = true },
                    modifier = Modifier.testTag("setup_guide_button")
                ) {
                    Icon(
                        imageVector = AppIcons.HelpOutline,
                        tint = statusColors.onHeaderBackground,
                        contentDescription = "Panduan penggunaan"
                    )
                }
                IconButton(
                    onClick = onToggleTheme,
                    modifier = Modifier.testTag("setup_theme_toggle")
                ) {
                    Icon(
                        imageVector = if (isDarkTheme) AppIcons.LightMode else AppIcons.DarkMode,
                        tint = statusColors.onHeaderBackground,
                        contentDescription = "Ubah mode terang/gelap"
                    )
                }
                IconButton(
                    onClick = onSignOut,
                    modifier = Modifier.testTag("setup_sign_out_button")
                ) {
                    Icon(
                        imageVector = AppIcons.Logout,
                        tint = statusColors.onHeaderBackground,
                        contentDescription = "Keluar akun Google"
                    )
                }
            }
        )

        Box(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.background)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .background(MaterialTheme.colorScheme.background)
                .padding(horizontal = 16.dp, vertical = 18.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 620.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Existing Workspaces (if any)
                if (existingWorkspaces.isNotEmpty()) {
                    Text(
                        text = "Tim Anda (${existingWorkspaces.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    existingWorkspaces.forEach { ws ->
                        SoftNeumorphicCard(
                            onClick = { onSelectWorkspace(ws.id) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("workspace_card_${ws.id}"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .background(
                                            MaterialTheme.colorScheme.primaryContainer,
                                            RoundedCornerShape(12.dp)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = AppIcons.GroupsOutlined,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ws.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Kode: ${ws.joinCode}  •  ${ws.adminUids.size}/10 Admin",
                                        fontFamily = JetBrainsMono,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    imageVector = AppIcons.ChevronRight,
                                    contentDescription = "Buka tim",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                }

                Text(
                    text = "Pilih Peran Anda untuk Bergabung / Membuat Tim",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )

                // BIG CARD 1: Daftar / Masuk sebagai ADMIN (Create New OR Join via Code up to max 10 Admins)
                SoftNeumorphicCard(
                    shape = RoundedCornerShape(18.dp),
                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("role_card_admin")
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .background(
                                        MaterialTheme.colorScheme.primary,
                                        RoundedCornerShape(14.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = AppIcons.AdminPanelSettings,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Daftar / Masuk sebagai ADMIN",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Text(
                                        text = "Dibatasi Maksimal 10 Admin / Tim",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Buat tim/workspace baru sebagai Admin Utama, atau gabung sebagai Admin ke tim yang sudah ada (menunggu persetujuan Admin tim).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = { showCreateDialog = true },
                            enabled = !isBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("open_create_workspace_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = AppIcons.AddBusiness,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Buat Tim Baru (Admin Utama)")
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { joinDialogRole = MemberRole.ADMIN },
                            enabled = !isBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("open_join_as_admin_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = AppIcons.AdminPanelSettings,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Gabung sebagai Admin (Kode Tim)")
                        }
                    }
                }

                // BIG CARD 2: Daftar / Masuk sebagai ANGGOTA (Unlimited Members)
                SoftNeumorphicCard(
                    shape = RoundedCornerShape(18.dp),
                    borderColor = statusColors.approvedAccent.copy(alpha = 0.45f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("role_card_member")
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .background(
                                        statusColors.approvedContainer,
                                        RoundedCornerShape(14.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = AppIcons.GroupAdd,
                                    contentDescription = null,
                                    tint = statusColors.onApprovedContainer,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Daftar / Masuk sebagai ANGGOTA",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Surface(
                                    color = statusColors.approvedContainer,
                                    contentColor = statusColors.onApprovedContainer,
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Text(
                                        text = "Jumlah Anggota Tanpa Batas",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Masukkan Kode Tim dari Admin perusahaan Anda. Permintaan masuk akan dikirim real-time ke seluruh Admin tim.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = { joinDialogRole = MemberRole.MEMBER },
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = statusColors.approvedAccent,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("open_join_workspace_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = AppIcons.GroupAdd,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Daftar / Gabung sebagai Anggota")
                        }
                    }
                }

                // Option 3: Instant Demo Mode Seed (1 Team, 5 Admins, 5 Members, 12 Entries)
                SoftNeumorphicCard(
                    shape = RoundedCornerShape(16.dp),
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.30f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .background(
                                        MaterialTheme.colorScheme.primary,
                                        RoundedCornerShape(12.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = AppIcons.Science,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Coba Mode Demo",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Buat 1 Tim simulasi lengkap dengan 5 Admin, 5 Anggota & 12 data lembur.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = onStartDemoMode,
                            enabled = !isBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("try_demo_mode_button"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Menyiapkan Data Demo...")
                            } else {
                                Text("Coba Mode Demo Sekarang")
                            }
                        }
                    }
                }

                TextButton(
                    onClick = { showGuideDialog = true },
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .testTag("open_guide_from_setup")
                ) {
                    Icon(
                        imageVector = AppIcons.HelpOutline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Lihat Panduan Penggunaan Singkat")
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateWorkspaceDialog(
            defaultOwnerName = currentUserDisplayName,
            isBusy = isBusy,
            onDismiss = { showCreateDialog = false },
            onSubmit = { team, owner, div, pin ->
                showCreateDialog = false
                onCreateWorkspace(team, owner, div, pin)
            }
        )
    }

    joinDialogRole?.let { targetRole ->
        JoinWorkspaceDialog(
            desiredRole = targetRole,
            defaultName = currentUserDisplayName,
            isBusy = isBusy,
            onDismiss = { joinDialogRole = null },
            onSwitchRole = {
                joinDialogRole = if (targetRole == MemberRole.ADMIN) MemberRole.MEMBER else MemberRole.ADMIN
            },
            onSubmit = { code, name, div, pin ->
                joinDialogRole = null
                onJoinWorkspace(code, name, div, pin, targetRole)
            }
        )
    }

    if (showGuideDialog) {
        QuickGuideDialog(onDismiss = { showGuideDialog = false })
    }
}

@Composable
private fun CreateWorkspaceDialog(
    defaultOwnerName: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (teamName: String, ownerName: String, ownerDivision: String, pin: String) -> Unit
) {
    var teamName by remember { mutableStateOf("") }
    var ownerName by remember { mutableStateOf(defaultOwnerName) }
    var division by remember { mutableStateOf("HR & Manajemen") }
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Buat Tim Baru (Admin Utama)") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = teamName,
                    onValueChange = { teamName = it; error = null },
                    label = { Text("Nama Tim / Perusahaan") },
                    placeholder = { Text("Contoh: PT Sinar Karya") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_team_name")
                )
                OutlinedTextField(
                    value = ownerName,
                    onValueChange = { ownerName = it; error = null },
                    label = { Text("Nama Lengkap Anda (Admin Utama)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_owner_name")
                )
                OutlinedTextField(
                    value = division,
                    onValueChange = { division = it; error = null },
                    label = { Text("Divisi / Jabatan") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_owner_division")
                )
                OutlinedTextField(
                    value = pin,
                    onValueChange = { input ->
                        if (input.length <= 6 && input.all { it.isDigit() }) {
                            pin = input
                            error = null
                        }
                    },
                    label = { Text("PIN Keamanan 4–6 Digit (Opsional)") },
                    placeholder = { Text("Opsional untuk verifikasi tambahan") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_owner_pin")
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
                modifier = Modifier.testTag("confirm_create_workspace_button"),
                onClick = {
                    when {
                        teamName.trim().length < 2 -> error = "Nama tim minimal 2 karakter."
                        ownerName.trim().length < 2 -> error = "Nama lengkap minimal 2 karakter."
                        pin.isNotEmpty() && pin.length !in 4..6 -> error = "PIN harus 4–6 digit angka."
                        else -> onSubmit(teamName, ownerName, division, pin)
                    }
                }
            ) {
                Text("Buat Tim")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
private fun JoinWorkspaceDialog(
    desiredRole: MemberRole,
    defaultName: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSwitchRole: () -> Unit,
    onSubmit: (joinCode: String, fullName: String, division: String, pin: String) -> Unit
) {
    var joinCode by remember { mutableStateOf("") }
    var fullName by remember { mutableStateOf(defaultName) }
    var division by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    val isAdminJoin = desiredRole == MemberRole.ADMIN

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (isAdminJoin) "Daftar / Gabung sebagai Admin"
                else "Daftar / Gabung sebagai Anggota"
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = if (isAdminJoin) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = if (isAdminJoin) {
                                "Peran: Calon Admin (Maks. 10 Admin aktif per tim). Permintaan akan disetujui secara real-time oleh Admin tim."
                            } else {
                                "Peran: Anggota Tim (Tanpa batas kuota). Permintaan masuk akan disetujui secara real-time oleh Admin tim."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        TextButton(
                            onClick = onSwitchRole,
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Text(
                                if (isAdminJoin) "Ganti ke Anggota" else "Daftar sebagai Admin"
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = joinCode,
                    onValueChange = { joinCode = it.uppercase(); error = null },
                    label = { Text("Kode Bergabung Tim") },
                    placeholder = { Text("Contoh: LMB-84K2PQ") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_join_code")
                )
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it; error = null },
                    label = { Text("Nama Lengkap") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_join_name")
                )
                OutlinedTextField(
                    value = division,
                    onValueChange = { division = it; error = null },
                    label = { Text("Divisi / Jabatan") },
                    placeholder = { Text("Contoh: Operasional, Finance, IT") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_join_division")
                )
                OutlinedTextField(
                    value = pin,
                    onValueChange = { input ->
                        if (input.length <= 6 && input.all { it.isDigit() }) {
                            pin = input
                            error = null
                        }
                    },
                    label = { Text("PIN Keamanan 4–6 Digit (Opsional)") },
                    placeholder = { Text("Contoh: 1234") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_join_pin")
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
                modifier = Modifier.testTag("confirm_join_workspace_button"),
                onClick = {
                    when {
                        joinCode.trim().length < 4 -> error = "Masukkan Kode Bergabung Tim yang valid."
                        fullName.trim().length < 2 -> error = "Nama lengkap minimal 2 karakter."
                        division.trim().isEmpty() -> error = "Divisi / Jabatan wajib diisi."
                        pin.isNotEmpty() && pin.length !in 4..6 -> error = "PIN wajib 4–6 digit angka."
                        else -> onSubmit(joinCode, fullName, division, pin)
                    }
                }
            ) {
                Text(if (isAdminJoin) "Kirim Permintaan Admin" else "Kirim Permintaan Anggota")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
