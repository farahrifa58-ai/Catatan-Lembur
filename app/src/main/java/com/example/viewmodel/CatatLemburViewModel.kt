package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.OvertimeRepository
import com.example.data.PreferencesRepository
import com.example.model.AppThemeMode
import com.example.model.MemberOvertimeSummary
import com.example.model.MemberRole
import com.example.model.MembershipStatus
import com.example.model.OvertimeEntry
import com.example.model.OvertimeRateMode
import com.example.model.OvertimeStatus
import com.example.model.PersonalOvertimeStats
import com.example.model.RecapPeriod
import com.example.model.UiState
import com.example.model.Workspace
import com.example.model.WorkspaceMember
import com.example.util.OvertimeTimeUtils
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class WorkspaceTab(val label: String) {
    DASHBOARD("Ringkasan"),
    APPROVALS("Persetujuan"),
    RECAP("Rekap"),
    TEAM("Tim")
}

data class RecapFilterState(
    val period: RecapPeriod = RecapPeriod.CUSTOM_MONTH,
    val selectedDateIso: String = OvertimeTimeUtils.todayIso(),
    val selectedWeekOffset: Int = -1, // -1 = 7 Hari Terakhir, 0 = Minggu Ini, 1+ = minggu sebelumnya
    val selectedYearMonth: String = OvertimeTimeUtils.currentYearMonth(),
    val selectedMemberId: String? = null // null = Semua Anggota
)

@OptIn(ExperimentalCoroutinesApi::class)
class CatatLemburViewModel(
    private val repository: OvertimeRepository,
    private val preferences: PreferencesRepository,
    val currentUserId: String,
    val currentUserDisplayName: String
) : ViewModel() {

    private val _selectedWorkspaceId = MutableStateFlow<String?>(null)
    val selectedWorkspaceId: StateFlow<String?> = _selectedWorkspaceId.asStateFlow()

    private val _showWorkspaceSetup = MutableStateFlow(false)
    val showWorkspaceSetup: StateFlow<Boolean> = _showWorkspaceSetup.asStateFlow()

    private val _selectedTab = MutableStateFlow(WorkspaceTab.DASHBOARD)
    val selectedTab: StateFlow<WorkspaceTab> = _selectedTab.asStateFlow()

    private val _activeDemoMemberId = MutableStateFlow<String?>(null)
    val activeDemoMemberId: StateFlow<String?> = _activeDemoMemberId.asStateFlow()

    private val _recapFilter = MutableStateFlow(RecapFilterState())
    val recapFilter: StateFlow<RecapFilterState> = _recapFilter.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _newlyCreatedWorkspace = MutableStateFlow<Workspace?>(null)
    val newlyCreatedWorkspace: StateFlow<Workspace?> = _newlyCreatedWorkspace.asStateFlow()

    val themeMode: StateFlow<AppThemeMode> = preferences.themeMode.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = AppThemeMode.SYSTEM
    )

    val showPayEstimate: StateFlow<Boolean> = preferences.showPayEstimate.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = true
    )

    val workspacesState: StateFlow<UiState<List<Workspace>>> = repository.observeWorkspaces(currentUserId)
        .map<List<Workspace>, UiState<List<Workspace>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = unwrapFirestoreErrorOrRethrow(error)
            Log.w(TAG, "Error observing workspaces", firestoreError)
            emit(UiState.Error(firestoreError.message ?: "Gagal memuat daftar ruang kerja."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val activeWorkspace: StateFlow<Workspace?> = combine(
        workspacesState,
        selectedWorkspaceId,
        preferences.activeWorkspaceId
    ) { wsState, manualId, savedId ->
        val list = (wsState as? UiState.Success)?.data ?: return@combine null
        if (list.isEmpty()) return@combine null
        list.firstOrNull { it.id == manualId }
            ?: list.firstOrNull { it.id == savedId }
            ?: list.first()
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = null
    )

    val membersState: StateFlow<UiState<List<WorkspaceMember>>> = activeWorkspace
        .map { it?.id }
        .flatMapLatest { wsId ->
            if (wsId.isNullOrBlank()) {
                flowOf<UiState<List<WorkspaceMember>>>(UiState.Success(emptyList()))
            } else {
                repository.observeMembers(wsId, currentUserId)
                    .map<List<WorkspaceMember>, UiState<List<WorkspaceMember>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = unwrapFirestoreErrorOrRethrow(error)
                        Log.w(TAG, "Error observing members", firestoreError)
                        emit(UiState.Error(firestoreError.message ?: "Gagal memuat daftar anggota."))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val entriesState: StateFlow<UiState<List<OvertimeEntry>>> = activeWorkspace
        .map { it?.id }
        .flatMapLatest { wsId ->
            if (wsId.isNullOrBlank()) {
                flowOf<UiState<List<OvertimeEntry>>>(UiState.Success(emptyList()))
            } else {
                repository.observeOvertimeEntries(wsId, currentUserId)
                    .map<List<OvertimeEntry>, UiState<List<OvertimeEntry>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = unwrapFirestoreErrorOrRethrow(error)
                        Log.w(TAG, "Error observing overtime entries", firestoreError)
                        emit(UiState.Error(firestoreError.message ?: "Gagal memuat riwayat lembur."))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val activeMember: StateFlow<WorkspaceMember?> = combine(
        activeWorkspace,
        membersState,
        activeDemoMemberId
    ) { ws, mState, demoId ->
        val list = (mState as? UiState.Success)?.data ?: return@combine null
        if (ws?.demoMode == true && !demoId.isNullOrBlank()) {
            list.firstOrNull { it.id == demoId }
                ?: list.firstOrNull { it.id == currentUserId }
                ?: list.firstOrNull()
        } else {
            list.firstOrNull { it.id == currentUserId }
                ?: list.firstOrNull { it.userId == currentUserId }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = null
    )

    val approvedMembers: StateFlow<List<WorkspaceMember>> = membersState
        .map { state ->
            (state as? UiState.Success)?.data
                ?.filter { it.parsedMembershipStatus == MembershipStatus.APPROVED }
                .orEmpty()
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    val pendingMemberRequests: StateFlow<List<WorkspaceMember>> = membersState
        .map { state ->
            (state as? UiState.Success)?.data
                ?.filter { it.parsedMembershipStatus == MembershipStatus.PENDING }
                .orEmpty()
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    val personalStats: StateFlow<PersonalOvertimeStats> = combine(
        entriesState,
        activeMember,
        activeWorkspace
    ) { eState, member, workspace ->
        val allEntries = (eState as? UiState.Success)?.data ?: return@combine PersonalOvertimeStats()
        val targetMemberId = member?.id ?: currentUserId
        val mine = allEntries.filter { it.memberId == targetMemberId }
        val effectiveRate = if (workspace?.rateEnabled == true) {
            when (workspace.parsedRateMode) {
                OvertimeRateMode.FLAT -> member?.effectiveHourlyRate(workspace.defaultHourlyRate)
                    ?: workspace.defaultHourlyRate
                OvertimeRateMode.TIERED -> workspace.tier1HourlyRate
            }
        } else 0L

        var appWeek = 0
        var pendWeek = 0
        var appMonth = 0
        var pendMonth = 0
        var appYear = 0
        var pendYear = 0
        var appWeekPay = 0L
        var appMonthPay = 0L
        var appYearPay = 0L

        mine.forEach { entry ->
            val mins = entry.durationMinutes.toInt()
            val status = entry.parsedStatus
            val entryPay = if (status == OvertimeStatus.APPROVED) {
                OvertimeTimeUtils.calculateEntryOvertimePay(mins, workspace, member)
            } else 0L

            if (OvertimeTimeUtils.isDateInCurrentWeek(entry.dateIso)) {
                if (status == OvertimeStatus.APPROVED) {
                    appWeek += mins
                    appWeekPay += entryPay
                }
                if (status == OvertimeStatus.PENDING) pendWeek += mins
            }
            if (OvertimeTimeUtils.isDateInCurrentMonth(entry.dateIso)) {
                if (status == OvertimeStatus.APPROVED) {
                    appMonth += mins
                    appMonthPay += entryPay
                }
                if (status == OvertimeStatus.PENDING) pendMonth += mins
            }
            if (OvertimeTimeUtils.isDateInCurrentYear(entry.dateIso)) {
                if (status == OvertimeStatus.APPROVED) {
                    appYear += mins
                    appYearPay += entryPay
                }
                if (status == OvertimeStatus.PENDING) pendYear += mins
            }
        }

        PersonalOvertimeStats(
            approvedWeekMinutes = appWeek,
            pendingWeekMinutes = pendWeek,
            approvedMonthMinutes = appMonth,
            pendingMonthMinutes = pendMonth,
            approvedYearMinutes = appYear,
            pendingYearMinutes = pendYear,
            effectiveHourlyRate = effectiveRate,
            approvedWeekPay = appWeekPay,
            approvedMonthPay = appMonthPay,
            approvedYearPay = appYearPay
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = PersonalOvertimeStats()
    )

    val filteredRecapEntries: StateFlow<List<OvertimeEntry>> = combine(
        entriesState,
        recapFilter,
        activeMember
    ) { eState, filter, member ->
        val entries = (eState as? UiState.Success)?.data ?: return@combine emptyList()
        val isAdmin = member?.parsedRole?.isAdminRole == true
        val effectiveMemberId = if (isAdmin) filter.selectedMemberId else (member?.id ?: currentUserId)

        entries.filter { entry ->
            val matchesMember = effectiveMemberId == null || entry.memberId == effectiveMemberId
            val matchesPeriod = matchesRecapFilter(entry.dateIso, filter)
            matchesMember && matchesPeriod
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptyList()
    )

    val memberSummaries: StateFlow<List<MemberOvertimeSummary>> = combine(
        approvedMembers,
        entriesState,
        recapFilter,
        activeMember,
        activeWorkspace
    ) { members, eState, filter, currentMember, workspace ->
        val allEntries = (eState as? UiState.Success)?.data ?: emptyList()
        val isAdmin = currentMember?.parsedRole?.isAdminRole == true
        val effectiveMemberId = if (isAdmin) filter.selectedMemberId else (currentMember?.id ?: currentUserId)
        val rateActive = workspace?.rateEnabled == true
        val workspaceDefaultRate = workspace?.defaultHourlyRate ?: 0L

        val scopedMembers = if (effectiveMemberId != null) {
            members.filter { it.id == effectiveMemberId }
        } else {
            members
        }

        scopedMembers.map { m ->
            val mEntries = allEntries.filter { it.memberId == m.id }
            val weekApprovedEntries = mEntries.filter {
                it.parsedStatus == OvertimeStatus.APPROVED && OvertimeTimeUtils.isDateInCurrentWeek(it.dateIso)
            }
            val monthApprovedEntries = mEntries.filter {
                it.parsedStatus == OvertimeStatus.APPROVED && OvertimeTimeUtils.isDateInCurrentMonth(it.dateIso)
            }
            val periodEntries = mEntries.filter { matchesRecapFilter(it.dateIso, filter) }
            val periodApprovedEntries = periodEntries.filter { it.parsedStatus == OvertimeStatus.APPROVED }

            val effectiveRate = if (!rateActive) 0L else {
                when (workspace?.parsedRateMode) {
                    OvertimeRateMode.TIERED -> workspace.tier1HourlyRate
                    else -> m.effectiveHourlyRate(workspaceDefaultRate)
                }
            }

            MemberOvertimeSummary(
                memberId = m.id,
                memberName = m.fullName,
                division = m.division,
                role = m.parsedRole,
                approvedWeekMinutes = weekApprovedEntries.sumOf { it.durationMinutes.toInt() },
                approvedMonthMinutes = monthApprovedEntries.sumOf { it.durationMinutes.toInt() },
                approvedPeriodMinutes = periodApprovedEntries.sumOf { it.durationMinutes.toInt() },
                pendingPeriodMinutes = periodEntries.filter { it.parsedStatus == OvertimeStatus.PENDING }
                    .sumOf { it.durationMinutes.toInt() },
                approvedCount = periodApprovedEntries.size,
                pendingCount = periodEntries.count { it.parsedStatus == OvertimeStatus.PENDING },
                rejectedCount = periodEntries.count { it.parsedStatus == OvertimeStatus.REJECTED },
                effectiveHourlyRate = effectiveRate,
                approvedWeekPay = weekApprovedEntries.sumOf {
                    OvertimeTimeUtils.calculateEntryOvertimePay(it.durationMinutes.toInt(), workspace, m)
                },
                approvedMonthPay = monthApprovedEntries.sumOf {
                    OvertimeTimeUtils.calculateEntryOvertimePay(it.durationMinutes.toInt(), workspace, m)
                },
                approvedPeriodPay = periodApprovedEntries.sumOf {
                    OvertimeTimeUtils.calculateEntryOvertimePay(it.durationMinutes.toInt(), workspace, m)
                }
            )
        }.sortedByDescending { it.approvedPeriodMinutes }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptyList()
    )

    init {
        // Auto-sync denormalized memberUids when an Admin observes a newly joined member
        viewModelScope.launch {
            combine(activeWorkspace, membersState, entriesState) { ws, mState, eState ->
                Triple(
                    ws,
                    (mState as? UiState.Success)?.data ?: emptyList(),
                    (eState as? UiState.Success)?.data ?: emptyList()
                )
            }.collect { (ws, members, entries) ->
                if (ws != null && currentUserId in ws.adminUids && ws.memberUids.size > 1) {
                    val needsSync = members.any { !it.memberUids.containsAll(ws.memberUids) } ||
                        entries.any { !it.memberUids.containsAll(ws.memberUids) }
                    if (needsSync) {
                        repository.syncMemberUidsIfNeeded(ws, members, entries)
                    }
                }
            }
        }
    }

    private fun matchesRecapFilter(dateIso: String, filter: RecapFilterState): Boolean {
        return when (filter.period) {
            RecapPeriod.TODAY -> OvertimeTimeUtils.isDateToday(dateIso)
            RecapPeriod.SPECIFIC_DATE -> OvertimeTimeUtils.isDateEqual(dateIso, filter.selectedDateIso)
            RecapPeriod.THIS_WEEK -> OvertimeTimeUtils.isDateInWeekSelection(dateIso, filter.selectedWeekOffset)
            RecapPeriod.CUSTOM_MONTH -> OvertimeTimeUtils.isDateInYearMonth(dateIso, filter.selectedYearMonth)
            RecapPeriod.ALL_TIME -> true
        }
    }

    private fun unwrapFirestoreErrorOrRethrow(error: Throwable): Throwable {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        return firestoreError ?: error
    }

    fun selectTab(tab: WorkspaceTab) {
        _selectedTab.value = tab
    }

    fun openWorkspaceSetup() {
        _showWorkspaceSetup.value = true
    }

    fun closeWorkspaceSetup() {
        _showWorkspaceSetup.value = false
    }

    fun selectWorkspace(workspaceId: String) {
        _selectedWorkspaceId.value = workspaceId
        _activeDemoMemberId.value = null
        _showWorkspaceSetup.value = false
        _selectedTab.value = WorkspaceTab.DASHBOARD
        viewModelScope.launch {
            preferences.setActiveWorkspaceId(workspaceId)
        }
    }

    fun switchDemoPersona(memberId: String) {
        _activeDemoMemberId.value = memberId
        val members = (membersState.value as? UiState.Success)?.data.orEmpty()
        val chosen = members.firstOrNull { it.id == memberId }
        if (chosen != null) {
            if (!chosen.parsedRole.isAdminRole && _selectedTab.value == WorkspaceTab.APPROVALS) {
                _selectedTab.value = WorkspaceTab.DASHBOARD
            }
            showMessage("Mode Demo aktif sebagai ${chosen.fullName} (${chosen.parsedRole.label})")
        }
    }

    fun updateThemeMode(mode: AppThemeMode) {
        viewModelScope.launch {
            preferences.setThemeMode(mode)
        }
    }

    fun cycleThemeMode() {
        val next = when (themeMode.value) {
            AppThemeMode.SYSTEM -> AppThemeMode.DARK
            AppThemeMode.DARK -> AppThemeMode.LIGHT
            AppThemeMode.LIGHT -> AppThemeMode.SYSTEM
        }
        updateThemeMode(next)
        showMessage("Tema diubah ke ${next.label}")
    }

    fun setRecapPeriod(period: RecapPeriod) {
        _recapFilter.value = _recapFilter.value.copy(period = period)
    }

    fun setRecapSpecificDate(dateIso: String) {
        _recapFilter.value = _recapFilter.value.copy(
            period = RecapPeriod.SPECIFIC_DATE,
            selectedDateIso = dateIso
        )
    }

    fun setRecapWeekOffset(weekOffset: Int) {
        _recapFilter.value = _recapFilter.value.copy(
            period = RecapPeriod.THIS_WEEK,
            selectedWeekOffset = weekOffset
        )
    }

    fun setRecapYearMonth(yearMonth: String) {
        _recapFilter.value = _recapFilter.value.copy(
            period = RecapPeriod.CUSTOM_MONTH,
            selectedYearMonth = yearMonth
        )
    }

    fun setRecapMemberFilter(memberId: String?) {
        _recapFilter.value = _recapFilter.value.copy(selectedMemberId = memberId)
    }

    fun currentPeriodLabel(): String {
        val filter = _recapFilter.value
        return when (filter.period) {
            RecapPeriod.TODAY -> "Hari Ini (${OvertimeTimeUtils.formatDateIndonesian(OvertimeTimeUtils.todayIso())})"
            RecapPeriod.SPECIFIC_DATE -> OvertimeTimeUtils.formatDateIndonesian(filter.selectedDateIso)
            RecapPeriod.THIS_WEEK -> OvertimeTimeUtils.formatWeekSelectionLabel(filter.selectedWeekOffset)
            RecapPeriod.CUSTOM_MONTH -> OvertimeTimeUtils.formatYearMonthIndonesian(filter.selectedYearMonth)
            RecapPeriod.ALL_TIME -> "Semua Waktu"
        }
    }

    fun dismissNewlyCreatedWorkspace() {
        _newlyCreatedWorkspace.value = null
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    // --- ACTIONS ---

    fun createWorkspace(
        teamName: String,
        ownerName: String,
        ownerDivision: String,
        pin: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.createWorkspace(teamName, ownerName, ownerDivision, pin)
            _isBusy.value = false
            result.onSuccess { ws ->
                _newlyCreatedWorkspace.value = ws
                selectWorkspace(ws.id)
                showMessage("Tim \"${ws.name}\" berhasil dibuat! Kode: ${ws.joinCode}")
                onSuccess()
            }.onFailure { err ->
                showMessage(err.localizedMessage ?: "Gagal membuat tim baru.")
            }
        }
    }

    fun joinWorkspace(
        joinCode: String,
        fullName: String,
        division: String,
        pin: String,
        desiredRole: MemberRole = MemberRole.MEMBER,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.joinWorkspaceByCode(joinCode, fullName, division, pin, desiredRole)
            _isBusy.value = false
            result.onSuccess { outcome ->
                selectWorkspace(outcome.workspaceId)
                val msg = if (outcome.pendingApproval) {
                    if (outcome.requestedRole == MemberRole.ADMIN) {
                        "Permintaan bergabung sebagai Admin dikirim. Menunggu persetujuan Admin tim."
                    } else {
                        "Permintaan bergabung sebagai Anggota dikirim. Menunggu persetujuan Admin tim."
                    }
                } else {
                    "Berhasil masuk ke ruang kerja tim!"
                }
                showMessage(msg)
                onSuccess()
            }.onFailure { err ->
                showMessage(err.localizedMessage ?: "Gagal bergabung ke tim.")
            }
        }
    }

    fun approvePendingMember(member: WorkspaceMember, approveAsAdmin: Boolean) {
        val ws = activeWorkspace.value ?: return
        val adminName = activeMember.value?.fullName ?: currentUserDisplayName
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.approvePendingMember(ws, member, approveAsAdmin, adminName)
            _isBusy.value = false
            result.onSuccess {
                val roleWord = if (approveAsAdmin) "Admin" else "Anggota"
                showMessage("${member.fullName} disetujui bergabung sebagai $roleWord.")
            }.onFailure { err ->
                showMessage(err.localizedMessage ?: "Gagal menyetujui permintaan bergabung.")
            }
        }
    }

    fun rejectPendingMember(member: WorkspaceMember, reason: String, onSuccess: () -> Unit = {}) {
        val ws = activeWorkspace.value ?: return
        val adminName = activeMember.value?.fullName ?: currentUserDisplayName
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.rejectPendingMember(ws, member, adminName, reason)
            _isBusy.value = false
            result.onSuccess {
                showMessage("Permintaan ${member.fullName} ditolak.")
                onSuccess()
            }.onFailure { err ->
                showMessage(err.localizedMessage ?: "Gagal menolak permintaan bergabung.")
            }
        }
    }

    fun startDemoMode() {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.seedDemoWorkspace(currentUserDisplayName)
            _isBusy.value = false
            result.onSuccess { ws ->
                selectWorkspace(ws.id)
                showMessage("Mode Demo siap! Terisi 5 Admin, 5 Anggota & 12 data lembur.")
            }.onFailure { err ->
                showMessage(err.localizedMessage ?: "Gagal membuat ruang kerja demo.")
            }
        }
    }

    fun submitOvertime(
        dateIso: String,
        startTime: String,
        endTime: String,
        notes: String,
        onSuccess: () -> Unit = {}
    ) {
        val ws = activeWorkspace.value ?: return
        val member = activeMember.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.submitOvertimeEntry(ws, member, dateIso, startTime, endTime, notes)
            _isBusy.value = false
            result.onSuccess {
                showMessage("Pengajuan lembur dicatat (Menunggu Persetujuan).")
                onSuccess()
            }.onFailure { err ->
                showMessage(err.localizedMessage ?: "Gagal menyimpan pengajuan lembur.")
            }
        }
    }

    fun updatePendingOvertime(
        entryId: String,
        dateIso: String,
        startTime: String,
        endTime: String,
        notes: String,
        onSuccess: () -> Unit = {}
    ) {
        val ws = activeWorkspace.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.updatePendingOvertimeEntry(ws.id, entryId, dateIso, startTime, endTime, notes)
            _isBusy.value = false
            result.onSuccess {
                showMessage("Pengajuan lembur berhasil diperbarui.")
                onSuccess()
            }.onFailure { err ->
                showMessage(err.localizedMessage ?: "Gagal memperbarui pengajuan lembur.")
            }
        }
    }

    fun cancelPendingOvertime(entryId: String) {
        val ws = activeWorkspace.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.cancelPendingOvertimeEntry(ws.id, entryId)
            _isBusy.value = false
            result.onSuccess {
                showMessage("Pengajuan lembur dibatalkan.")
            }.onFailure { err ->
                showMessage(err.localizedMessage ?: "Gagal membatalkan pengajuan.")
            }
        }
    }

    fun approveOvertime(entry: OvertimeEntry) {
        val ws = activeWorkspace.value ?: return
        val adminName = activeMember.value?.fullName ?: currentUserDisplayName
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.approveOvertimeEntry(ws, entry, adminName)
            _isBusy.value = false
            result.onSuccess {
                showMessage("Lembur disetujui oleh $adminName.")
            }.onFailure { err ->
                showMessage(err.localizedMessage ?: "Gagal menyetujui pengajuan.")
            }
        }
    }

    fun rejectOvertime(entry: OvertimeEntry, reason: String, onSuccess: () -> Unit = {}) {
        val ws = activeWorkspace.value ?: return
        val adminName = activeMember.value?.fullName ?: currentUserDisplayName
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.rejectOvertimeEntry(ws, entry, adminName, reason)
            _isBusy.value = false
            result.onSuccess {
                showMessage("Pengajuan lembur ditolak dengan catatan.")
                onSuccess()
            }.onFailure { err ->
                showMessage(err.localizedMessage ?: "Gagal menolak pengajuan.")
            }
        }
    }

    fun toggleMemberAdmin(member: WorkspaceMember, promoteToAdmin: Boolean) {
        val ws = activeWorkspace.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.toggleMemberAdminRole(ws, member, promoteToAdmin)
            _isBusy.value = false
            result.onSuccess {
                val msg = if (promoteToAdmin) {
                    "${member.fullName} diangkat menjadi Admin."
                } else {
                    "Akses Admin ${member.fullName} dicabut (kembali menjadi Anggota)."
                }
                showMessage(msg)
            }.onFailure { err ->
                showMessage(err.localizedMessage ?: "Gagal mengubah peran anggota.")
            }
        }
    }

    fun setShowPayEstimate(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setShowPayEstimate(enabled)
        }
    }

    fun updateWorkspaceRateSettings(
        rateEnabled: Boolean,
        rateMode: OvertimeRateMode,
        defaultHourlyRate: Long,
        tier1HourlyRate: Long,
        tier2HourlyRate: Long,
        tier3PlusHourlyRate: Long,
        onSuccess: () -> Unit = {}
    ) {
        val ws = activeWorkspace.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.updateWorkspaceRateSettings(
                workspaceId = ws.id,
                rateEnabled = rateEnabled,
                rateMode = rateMode,
                defaultHourlyRate = defaultHourlyRate,
                tier1HourlyRate = tier1HourlyRate,
                tier2HourlyRate = tier2HourlyRate,
                tier3PlusHourlyRate = tier3PlusHourlyRate
            )
            _isBusy.value = false
            result.onSuccess {
                if (rateEnabled) {
                    preferences.setShowPayEstimate(true)
                    showMessage("Pengaturan tarif lembur (${rateMode.label}) berhasil disimpan.")
                } else {
                    showMessage("Perhitungan tarif lembur dinonaktifkan (mode jam murni).")
                }
                onSuccess()
            }.onFailure { err ->
                showMessage(err.localizedMessage ?: "Gagal menyimpan pengaturan tarif lembur.")
            }
        }
    }

    fun updateWorkspaceDefaultHourlyRate(hourlyRate: Long, onSuccess: () -> Unit = {}) {
        val ws = activeWorkspace.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.updateWorkspaceDefaultHourlyRate(ws.id, hourlyRate)
            _isBusy.value = false
            result.onSuccess {
                if (hourlyRate > 0L) {
                    preferences.setShowPayEstimate(true)
                    showMessage("Tarif default tim diatur ke ${OvertimeTimeUtils.formatRupiah(hourlyRate)}/jam.")
                } else {
                    showMessage("Tarif default tim dikosongkan.")
                }
                onSuccess()
            }.onFailure { err ->
                showMessage(err.localizedMessage ?: "Gagal memperbarui tarif default tim.")
            }
        }
    }

    fun updateMemberHourlyRate(
        memberId: String,
        memberName: String,
        hourlyRate: Long,
        onSuccess: () -> Unit = {}
    ) {
        val ws = activeWorkspace.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.updateMemberHourlyRate(ws.id, memberId, hourlyRate)
            _isBusy.value = false
            result.onSuccess {
                if (hourlyRate > 0L) {
                    preferences.setShowPayEstimate(true)
                    showMessage("Tarif lembur $memberName diatur ke ${OvertimeTimeUtils.formatRupiah(hourlyRate)}/jam.")
                } else {
                    showMessage("Tarif khusus $memberName dikosongkan (mengikuti tarif default tim).")
                }
                onSuccess()
            }.onFailure { err ->
                showMessage(err.localizedMessage ?: "Gagal memperbarui tarif anggota.")
            }
        }
    }

    fun updateProfileAndPin(
        fullName: String,
        division: String,
        newPin: String?,
        hourlyRate: Long? = null,
        onSuccess: () -> Unit = {}
    ) {
        val ws = activeWorkspace.value ?: return
        val member = activeMember.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.updateOwnMemberProfile(
                workspaceId = ws.id,
                memberId = member.id,
                fullName = fullName,
                division = division,
                newPin = newPin,
                hourlyRate = hourlyRate
            )
            _isBusy.value = false
            result.onSuccess {
                if ((hourlyRate ?: 0L) > 0L) {
                    preferences.setShowPayEstimate(true)
                }
                showMessage("Profil, PIN & tarif lembur berhasil diperbarui.")
                onSuccess()
            }.onFailure { err ->
                showMessage(err.localizedMessage ?: "Gagal memperbarui profil.")
            }
        }
    }

    private companion object {
        const val TAG = "CatatLemburVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
