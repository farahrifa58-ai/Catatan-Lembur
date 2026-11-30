package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.MembershipStatus
import com.example.model.OvertimeEntry
import com.example.model.OvertimeStatus
import com.example.model.UiState
import com.example.model.WorkspaceMember
import com.example.ui.components.AppIcons
import com.example.ui.components.FlatTopHeaderBar
import com.example.ui.components.MemberRoleBadge
import com.example.ui.components.SoftNeumorphicCard
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalStatusColors
import com.example.ui.theme.WhatsAppGreen
import com.example.ui.theme.WhatsAppOnGreen
import com.example.util.OvertimeTimeUtils
import com.example.util.ReportExportUtils
import com.example.viewmodel.CatatLemburViewModel
import com.example.viewmodel.WorkspaceTab

@Composable
fun MainWorkspaceRoot(
    viewModel: CatatLemburViewModel,
    isDarkTheme: Boolean,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val statusColors = LocalStatusColors.current
    val workspacesState by viewModel.workspacesState.collectAsStateWithLifecycle()
    val activeWorkspace by viewModel.activeWorkspace.collectAsStateWithLifecycle()
    val membersState by viewModel.membersState.collectAsStateWithLifecycle()
    val approvedMembers by viewModel.approvedMembers.collectAsStateWithLifecycle()
    val pendingMemberRequests by viewModel.pendingMemberRequests.collectAsStateWithLifecycle()
    val entriesState by viewModel.entriesState.collectAsStateWithLifecycle()
    val activeMember by viewModel.activeMember.collectAsStateWithLifecycle()
    val personalStats by viewModel.personalStats.collectAsStateWithLifecycle()
    val recapFilter by viewModel.recapFilter.collectAsStateWithLifecycle()
    val filteredRecapEntries by viewModel.filteredRecapEntries.collectAsStateWithLifecycle()
    val memberSummaries by viewModel.memberSummaries.collectAsStateWithLifecycle()
    val showWorkspaceSetup by viewModel.showWorkspaceSetup.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val showPayEstimate by viewModel.showPayEstimate.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val newlyCreatedWorkspace by viewModel.newlyCreatedWorkspace.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var showOvertimeDialog by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<OvertimeEntry?>(null) }
    var showDemoPersonaDialog by remember { mutableStateOf(false) }

    LaunchedEffect(snackbarMessage) {
        if (!snackbarMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(snackbarMessage!!)
            viewModel.clearSnackbar()
        }
    }

    val existingWorkspaces = (workspacesState as? UiState.Success)?.data.orEmpty()
    val allMembers = (membersState as? UiState.Success)?.data.orEmpty()
    val entries = (entriesState as? UiState.Success)?.data.orEmpty()
    val membersById = remember(allMembers) { allMembers.associateBy { it.id } }

    // Real-time notification when new approval items arrive for active Admin
    val totalPendingForAdmin = pendingMemberRequests.size + entries.count { it.parsedStatus == OvertimeStatus.PENDING }
    var prevPendingCount by remember(activeWorkspace?.id) { mutableIntStateOf(-1) }
    LaunchedEffect(totalPendingForAdmin, activeMember?.id) {
        val isAdminActive = activeMember?.parsedRole?.isAdminRole == true && activeMember?.isApprovedMember == true
        if (isAdminActive) {
            if (prevPendingCount >= 0 && totalPendingForAdmin > prevPendingCount) {
                snackbarHostState.showSnackbar("Pembaruan real-time: Ada pengajuan baru menunggu persetujuan Admin ($totalPendingForAdmin).")
            }
            prevPendingCount = totalPendingForAdmin
        } else {
            prevPendingCount = -1
        }
    }

    // Handle Android system back button cleanly for sub-screens / non-home tabs
    BackHandler(enabled = showWorkspaceSetup && activeWorkspace != null) {
        viewModel.closeWorkspaceSetup()
    }
    BackHandler(enabled = !showWorkspaceSetup && selectedTab != WorkspaceTab.DASHBOARD) {
        viewModel.selectTab(WorkspaceTab.DASHBOARD)
    }

    when {
        workspacesState is UiState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Menghubungkan ke ruang kerja Firebase...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        workspacesState is UiState.Error -> {
            val errMsg = (workspacesState as UiState.Error).message
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Gagal Memuat Ruang Kerja",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.error
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = errMsg,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(onClick = onSignOut) {
                        Text("Masuk Ulang")
                    }
                }
            }
        }

        showWorkspaceSetup || activeWorkspace == null -> {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets(0, 0, 0, 0)
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(innerPadding)
                ) {
                    WorkspaceSetupScreen(
                        currentUserDisplayName = viewModel.currentUserDisplayName,
                        existingWorkspaces = existingWorkspaces,
                        canNavigateBack = activeWorkspace != null,
                        isBusy = isBusy,
                        isDarkTheme = isDarkTheme,
                        onToggleTheme = { viewModel.cycleThemeMode() },
                        onBack = { viewModel.closeWorkspaceSetup() },
                        onSelectWorkspace = { viewModel.selectWorkspace(it) },
                        onCreateWorkspace = { team, owner, div, pin ->
                            viewModel.createWorkspace(team, owner, div, pin)
                        },
                        onJoinWorkspace = { code, name, div, pin, desiredRole ->
                            viewModel.joinWorkspace(code, name, div, pin, desiredRole)
                        },
                        onStartDemoMode = { viewModel.startDemoMode() },
                        onSignOut = onSignOut
                    )
                }
            }
        }

        else -> {
            val ws = activeWorkspace!!
            val currentMember = activeMember ?: WorkspaceMember(
                id = viewModel.currentUserId,
                workspaceId = ws.id,
                userId = viewModel.currentUserId,
                fullName = viewModel.currentUserDisplayName,
                division = "Tim",
                role = if (ws.ownerUid == viewModel.currentUserId) "PRIMARY_ADMIN" else "MEMBER"
            )

            // Gate for Pending / Rejected Join Requests (real-time auto-unlocks once an Admin approves)
            val membershipStatus = currentMember.parsedMembershipStatus
            if (!ws.demoMode && activeMember != null && membershipStatus != MembershipStatus.APPROVED) {
                PendingMembershipGateScreen(
                    workspaceName = ws.name,
                    joinCode = ws.joinCode,
                    member = currentMember,
                    isDarkTheme = isDarkTheme,
                    onToggleTheme = { viewModel.cycleThemeMode() },
                    onSwitchWorkspace = { viewModel.openWorkspaceSetup() },
                    onSignOut = onSignOut
                )
            } else {
                val isAdmin = currentMember.parsedRole.isAdminRole
                val pendingApprovalCount = remember(entries, pendingMemberRequests) {
                    entries.count { it.parsedStatus == OvertimeStatus.PENDING } + pendingMemberRequests.size
                }
                val visibleTabs = remember(isAdmin) {
                    if (isAdmin) {
                        listOf(
                            WorkspaceTab.DASHBOARD,
                            WorkspaceTab.APPROVALS,
                            WorkspaceTab.RECAP,
                            WorkspaceTab.TEAM
                        )
                    } else {
                        listOf(
                            WorkspaceTab.DASHBOARD,
                            WorkspaceTab.RECAP,
                            WorkspaceTab.TEAM
                        )
                    }
                }
                val effectiveTab = if (selectedTab in visibleTabs) selectedTab else WorkspaceTab.DASHBOARD

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    val useNavigationRail = maxWidth >= 600.dp

                    Scaffold(
                        containerColor = MaterialTheme.colorScheme.background,
                        contentWindowInsets = WindowInsets.navigationBars,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        topBar = {
                            FlatTopHeaderBar(
                                title = ws.name,
                                subtitle = "${currentMember.fullName} • ${currentMember.parsedRole.label}",
                                actions = {
                                    if (ws.demoMode && approvedMembers.isNotEmpty()) {
                                        IconButton(
                                            onClick = { showDemoPersonaDialog = true },
                                            modifier = Modifier.testTag("header_demo_persona_button")
                                        ) {
                                            Icon(
                                                imageVector = AppIcons.PersonOutline,
                                                tint = statusColors.onHeaderBackground,
                                                contentDescription = "Ganti peran demo"
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { viewModel.cycleThemeMode() },
                                        modifier = Modifier.testTag("header_theme_toggle")
                                    ) {
                                        Icon(
                                            imageVector = if (isDarkTheme) AppIcons.LightMode else AppIcons.DarkMode,
                                            tint = statusColors.onHeaderBackground,
                                            contentDescription = "Ubah tema terang atau gelap"
                                        )
                                    }
                                    IconButton(
                                        onClick = { viewModel.openWorkspaceSetup() },
                                        modifier = Modifier.testTag("header_switch_workspace")
                                    ) {
                                        Icon(
                                            imageVector = AppIcons.SwapHoriz,
                                            tint = statusColors.onHeaderBackground,
                                            contentDescription = "Ganti ruang kerja"
                                        )
                                    }
                                }
                            )
                        },
                        bottomBar = {
                            if (!useNavigationRail) {
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    windowInsets = WindowInsets.navigationBars
                                ) {
                                    visibleTabs.forEach { tab ->
                                        val selected = effectiveTab == tab
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { viewModel.selectTab(tab) },
                                            icon = {
                                                TabIconWithBadge(
                                                    tab = tab,
                                                    selected = selected,
                                                    pendingCount = if (tab == WorkspaceTab.APPROVALS) pendingApprovalCount else 0
                                                )
                                            },
                                            label = { Text(tab.label) },
                                            modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                                        )
                                    }
                                }
                            }
                        },
                        floatingActionButton = {
                            if (effectiveTab == WorkspaceTab.DASHBOARD) {
                                FloatingActionButton(
                                    onClick = {
                                        editingEntry = null
                                        showOvertimeDialog = true
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    elevation = FloatingActionButtonDefaults.elevation(
                                        defaultElevation = 8.dp,
                                        pressedElevation = 12.dp
                                    ),
                                    modifier = Modifier
                                        .size(50.dp)
                                        .testTag("fab_log_overtime")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Add,
                                        contentDescription = "Catat lembur baru",
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                        }
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.background)
                                .padding(innerPadding)
                        ) {
                            if (useNavigationRail) {
                                NavigationRail(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.fillMaxHeight()
                                ) {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    visibleTabs.forEach { tab ->
                                        val selected = effectiveTab == tab
                                        NavigationRailItem(
                                            selected = selected,
                                            onClick = { viewModel.selectTab(tab) },
                                            icon = {
                                                TabIconWithBadge(
                                                    tab = tab,
                                                    selected = selected,
                                                    pendingCount = if (tab == WorkspaceTab.APPROVALS) pendingApprovalCount else 0
                                                )
                                            },
                                            label = { Text(tab.label) },
                                            modifier = Modifier.testTag("rail_tab_${tab.name.lowercase()}")
                                        )
                                    }
                                }
                                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .background(MaterialTheme.colorScheme.background),
                                contentAlignment = Alignment.TopCenter
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .widthIn(max = 880.dp)
                                        .background(MaterialTheme.colorScheme.background)
                                ) {
                                    when (effectiveTab) {
                                        WorkspaceTab.DASHBOARD -> {
                                            val personalEntries = remember(entries, currentMember.id) {
                                                entries.filter { it.memberId == currentMember.id }
                                            }
                                            MemberDashboardScreen(
                                                workspace = ws,
                                                member = currentMember,
                                                stats = personalStats,
                                                personalEntries = personalEntries,
                                                showPayEstimate = showPayEstimate,
                                                onOpenNewOvertime = {
                                                    editingEntry = null
                                                    showOvertimeDialog = true
                                                },
                                                onEditEntry = { entry ->
                                                    editingEntry = entry
                                                    showOvertimeDialog = true
                                                },
                                                onCancelEntry = { entryId ->
                                                    viewModel.cancelPendingOvertime(entryId)
                                                }
                                            )
                                        }

                                        WorkspaceTab.APPROVALS -> {
                                            AdminApprovalScreen(
                                                workspace = ws,
                                                activeAdminUid = currentMember.userId,
                                                activeAdminName = currentMember.fullName,
                                                pendingMembers = pendingMemberRequests,
                                                allEntries = entries,
                                                membersById = membersById,
                                                showPayEstimate = showPayEstimate,
                                                isBusy = isBusy,
                                                onApproveMember = { member, asAdmin ->
                                                    viewModel.approvePendingMember(member, asAdmin)
                                                },
                                                onRejectMember = { member, reason ->
                                                    viewModel.rejectPendingMember(member, reason)
                                                },
                                                onApproveOvertime = { entry ->
                                                    viewModel.approveOvertime(entry)
                                                },
                                                onRejectOvertime = { entry, reason ->
                                                    viewModel.rejectOvertime(entry, reason)
                                                }
                                            )
                                        }

                                        WorkspaceTab.RECAP -> {
                                            RecapExportScreen(
                                                workspace = ws,
                                                activeMember = currentMember,
                                                allMembers = approvedMembers,
                                                filterState = recapFilter,
                                                periodLabel = viewModel.currentPeriodLabel(),
                                                summaries = memberSummaries,
                                                filteredEntries = filteredRecapEntries,
                                                showPayEstimate = showPayEstimate,
                                                onSelectPeriod = { viewModel.setRecapPeriod(it) },
                                                onSelectSpecificDate = { viewModel.setRecapSpecificDate(it) },
                                                onSelectWeekOffset = { viewModel.setRecapWeekOffset(it) },
                                                onSelectYearMonth = { viewModel.setRecapYearMonth(it) },
                                                onSelectMemberFilter = { viewModel.setRecapMemberFilter(it) },
                                                onShowMessage = { viewModel.showMessage(it) }
                                            )
                                        }

                                        WorkspaceTab.TEAM -> {
                                            TeamSettingsScreen(
                                                workspace = ws,
                                                activeMember = currentMember,
                                                members = approvedMembers,
                                                themeMode = themeMode,
                                                showPayEstimate = showPayEstimate,
                                                isBusy = isBusy,
                                                onToggleMemberAdmin = { m, promote ->
                                                    viewModel.toggleMemberAdmin(m, promote)
                                                },
                                                onUpdateOwnProfile = { name, div, pin, rate ->
                                                    viewModel.updateProfileAndPin(name, div, pin, rate)
                                                },
                                                onSetShowPayEstimate = { viewModel.setShowPayEstimate(it) },
                                                onUpdateWorkspaceRateSettings = { enabled, mode, flat, t1, t2, t3 ->
                                                    viewModel.updateWorkspaceRateSettings(enabled, mode, flat, t1, t2, t3)
                                                },
                                                onUpdateMemberHourlyRate = { memberId, memberName, rate ->
                                                    viewModel.updateMemberHourlyRate(memberId, memberName, rate)
                                                },
                                                onSelectThemeMode = { viewModel.updateThemeMode(it) },
                                                onSwitchWorkspace = { viewModel.openWorkspaceSetup() },
                                                onOpenDemoPersonaPicker = { showDemoPersonaDialog = true },
                                                onSignOut = onSignOut,
                                                onShowMessage = { viewModel.showMessage(it) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (showOvertimeDialog) {
                    OvertimeEntryDialog(
                        editingEntry = editingEntry,
                        isBusy = isBusy,
                        onDismiss = {
                            showOvertimeDialog = false
                            editingEntry = null
                        },
                        onSubmit = { dateIso, start, end, notes ->
                            val existing = editingEntry
                            if (existing == null) {
                                viewModel.submitOvertime(dateIso, start, end, notes) {
                                    showOvertimeDialog = false
                                }
                            } else {
                                viewModel.updatePendingOvertime(existing.id, dateIso, start, end, notes) {
                                    showOvertimeDialog = false
                                    editingEntry = null
                                }
                            }
                        }
                    )
                }

                if (showDemoPersonaDialog && ws.demoMode) {
                    DemoPersonaPickerDialog(
                        members = approvedMembers,
                        activeMemberId = currentMember.id,
                        onSelect = {
                            showDemoPersonaDialog = false
                            viewModel.switchDemoPersona(it)
                        },
                        onDismiss = { showDemoPersonaDialog = false }
                    )
                }
            }
        }
    }

    // Immediate Invite Share Celebration Dialog after Creating a New Workspace
    newlyCreatedWorkspace?.let { createdWs ->
        val url = OvertimeTimeUtils.resolveWebPortalUrl(createdWs)
        AlertDialog(
            onDismissRequest = { viewModel.dismissNewlyCreatedWorkspace() },
            title = { Text("Tim Berhasil Dibuat!") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Bagikan Kode Bergabung dan Link Portal Web ini agar Anggota & Admin dapat langsung masuk melalui Android maupun browser Safari iOS/Desktop.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "Kode Tim: ${createdWs.joinCode}",
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = url,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val msg = ReportExportUtils.buildWhatsAppInviteMessage(
                            workspaceName = createdWs.name,
                            joinCode = createdWs.joinCode,
                            webPortalUrl = url
                        )
                        ReportExportUtils.shareTextToWhatsApp(context, msg)
                        viewModel.dismissNewlyCreatedWorkspace()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = WhatsAppGreen,
                        contentColor = WhatsAppOnGreen
                    ),
                    modifier = Modifier.testTag("dialog_share_new_workspace_wa")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Bagikan ke WhatsApp")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissNewlyCreatedWorkspace() }) {
                    Text("Nanti Saja")
                }
            }
        )
    }
}

@Composable
private fun PendingMembershipGateScreen(
    workspaceName: String,
    joinCode: String,
    member: WorkspaceMember,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onSwitchWorkspace: () -> Unit,
    onSignOut: () -> Unit
) {
    val statusColors = LocalStatusColors.current
    val isRejected = member.parsedMembershipStatus == MembershipStatus.REJECTED

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
    ) {
        FlatTopHeaderBar(
            title = workspaceName,
            subtitle = "Kode Tim: $joinCode",
            actions = {
                IconButton(onClick = onToggleTheme) {
                    Icon(
                        imageVector = if (isDarkTheme) AppIcons.LightMode else AppIcons.DarkMode,
                        tint = statusColors.onHeaderBackground,
                        contentDescription = "Ubah tema"
                    )
                }
            }
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            SoftNeumorphicCard(
                shape = RoundedCornerShape(20.dp),
                borderColor = if (isRejected) statusColors.rejectedAccent.copy(alpha = 0.5f) else statusColors.pendingAccent.copy(alpha = 0.5f),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .testTag("pending_membership_gate_card")
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        color = if (isRejected) statusColors.rejectedContainer else statusColors.pendingContainer,
                        contentColor = if (isRejected) statusColors.onRejectedContainer else statusColors.onPendingContainer,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (isRejected) AppIcons.Cancel else AppIcons.PendingActions,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (isRejected) "Pendaftaran Ditolak" else "Menunggu Persetujuan Admin",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Text(
                        text = if (isRejected) {
                            "Maaf, permintaan bergabung Anda belum disetujui"
                        } else {
                            "Permintaan Bergabung Sedang Ditinjau Real-Time"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Text(
                        text = if (isRejected) {
                            "Alasan Admin: ${member.rejectionReason ?: "Tidak ada catatan"}"
                        } else {
                            "Pendaftaran Anda sebagai ${member.parsedRequestedRole.label} (${member.fullName} — ${member.division}) sudah masuk ke kotak persetujuan seluruh Admin tim \"$workspaceName\". Halaman ini otomatis terbuka begitu disetujui."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Button(
                        onClick = onSwitchWorkspace,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("pending_gate_switch_workspace")
                    ) {
                        Text(if (isRejected) "Daftar Ulang / Pilih Tim Lain" else "Pilih atau Buat Tim Lain")
                    }

                    OutlinedButton(
                        onClick = onSignOut,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("pending_gate_sign_out")
                    ) {
                        Text("Keluar Akun Google")
                    }
                }
            }
        }
    }
}

@Composable
private fun TabIconWithBadge(
    tab: WorkspaceTab,
    selected: Boolean,
    pendingCount: Int
) {
    val icon: ImageVector = when (tab) {
        WorkspaceTab.DASHBOARD -> if (selected) AppIcons.DashboardFilled else AppIcons.DashboardOutlined
        WorkspaceTab.APPROVALS -> if (selected) AppIcons.FactCheckFilled else AppIcons.FactCheckOutlined
        WorkspaceTab.RECAP -> if (selected) AppIcons.AssessmentFilled else AppIcons.AssessmentOutlined
        WorkspaceTab.TEAM -> if (selected) AppIcons.GroupsFilled else AppIcons.GroupsOutlined
    }

    if (pendingCount > 0) {
        BadgedBox(
            badge = {
                Badge { Text(if (pendingCount > 99) "99+" else pendingCount.toString()) }
            }
        ) {
            Icon(imageVector = icon, contentDescription = tab.label)
        }
    } else {
        Icon(imageVector = icon, contentDescription = tab.label)
    }
}

@Composable
private fun DemoPersonaPickerDialog(
    members: List<WorkspaceMember>,
    activeMemberId: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pilih Peran Mode Demo") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Uji tampilan sebagai Admin Utama, salah satu dari 5 Admin, atau Anggota tim secara instan:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(members, key = { it.id }) { m ->
                        val isSelected = m.id == activeMemberId
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(m.id) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            },
                            border = if (isSelected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = m.fullName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = m.division,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                MemberRoleBadge(role = m.parsedRole)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Tutup") }
        }
    )
}
