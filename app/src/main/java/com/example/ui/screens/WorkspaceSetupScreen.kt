package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.model.Workspace
import com.example.ui.components.AppIcons
import com.example.ui.components.FlatTopHeaderBar
import com.example.ui.components.QuickGuideDialog
import com.example.ui.theme.JetBrainsMono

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
    onJoinWorkspace: (joinCode: String, fullName: String, division: String, pin: String) -> Unit,
    onStartDemoMode: () -> Unit,
    onSignOut: () -> Unit
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var showJoinDialog by remember { mutableStateOf(false) }
    var showGuideDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
    ) {
        FlatTopHeaderBar(
            title = "Ruang Kerja Tim",
            subtitle = "Halo, $currentUserDisplayName",
            navigationIcon = if (canNavigateBack) {
                {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("setup_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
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
                        contentDescription = "Panduan penggunaan"
                    )
                }
                IconButton(
                    onClick = onToggleTheme,
                    modifier = Modifier.testTag("setup_theme_toggle")
                ) {
                    Icon(
                        imageVector = if (isDarkTheme) AppIcons.LightMode else AppIcons.DarkMode,
                        contentDescription = "Ubah mode terang/gelap"
                    )
                }
                IconButton(
                    onClick = onSignOut,
                    modifier = Modifier.testTag("setup_sign_out_button")
                ) {
                    Icon(
                        imageVector = AppIcons.Logout,
                        contentDescription = "Keluar akun Google"
                    )
                }
            }
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 18.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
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
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectWorkspace(ws.id) }
                                .testTag("workspace_card_${ws.id}"),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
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
                                        text = "Kode: ${ws.joinCode}  •  ${ws.adminUids.size} Admin",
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
                    text = "Pilih Cara Memulai",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )

                // Option 1: Create New Team (Become Primary Admin)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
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
                                    imageVector = AppIcons.AddBusiness,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Buat Tim / Perusahaan Baru",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Jadi Admin Utama, buat Kode Tim unik (LMB-XXXXXX) & Link Web WhatsApp",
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
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Buat Tim Baru (Admin Utama)")
                        }
                    }
                }

                // Option 2: Join Existing Team via Invite Code
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .background(
                                        MaterialTheme.colorScheme.secondaryContainer,
                                        RoundedCornerShape(12.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = AppIcons.GroupAdd,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Gabung ke Tim (Kode Undangan)",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Masukkan Kode Tim, Nama Lengkap, Divisi/Jabatan, & PIN 4–6 digit",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        OutlinedButton(
                            onClick = { showJoinDialog = true },
                            enabled = !isBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("open_join_workspace_button"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Gabung dengan Kode Tim")
                        }
                    }
                }

                // Option 3: Instant Demo Mode Seed (1 Team, 5 Admins, 5 Members, 12 Entries)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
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
                                    text = "Otomatis buat 1 Tim contoh dengan 5 Admin, 5 Anggota & 12 data lembur (Disetujui, Menunggu, Ditolak)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = onStartDemoMode,
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = MaterialTheme.colorScheme.onSecondary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("try_demo_mode_button"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = MaterialTheme.colorScheme.onSecondary,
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

                // Quick Guide Banner Button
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

    if (showJoinDialog) {
        JoinWorkspaceDialog(
            defaultName = currentUserDisplayName,
            isBusy = isBusy,
            onDismiss = { showJoinDialog = false },
            onSubmit = { code, name, div, pin ->
                showJoinDialog = false
                onJoinWorkspace(code, name, div, pin)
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
        title = { Text("Buat Tim / Perusahaan Baru") },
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
                    placeholder = { Text("Untuk login ulang di iOS / Web") },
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
    defaultName: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (joinCode: String, fullName: String, division: String, pin: String) -> Unit
) {
    var joinCode by remember { mutableStateOf("") }
    var fullName by remember { mutableStateOf(defaultName) }
    var division by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Gabung ke Tim") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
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
                    label = { Text("PIN Keamanan (4–6 Digit)") },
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
                        pin.length !in 4..6 -> error = "PIN wajib 4–6 digit angka."
                        else -> onSubmit(joinCode, fullName, division, pin)
                    }
                }
            ) {
                Text("Gabung Tim")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
