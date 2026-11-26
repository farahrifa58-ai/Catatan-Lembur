package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.OvertimeRepository
import com.example.data.PreferencesRepository
import com.example.model.AppThemeMode
import com.example.model.MemberOvertimeSummary
import com.example.model.MemberRole
import com.example.model.OvertimeEntry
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
    val period: RecapPeriod = RecapPeriod.THIS_MONTH,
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

    val personalStats: StateFlow<PersonalOvertimeStats> = combine(
        entriesState,
        activeMember,
        activeWorkspace
    ) { eState, member, workspace ->
        val allEntries = (eState as? UiState.Success)?.data ?: return@combine PersonalOvertimeStats()
        val targetMemberId = member?.id ?: currentUserId
        val mine = allEntries.filter { it.memberId == targetMemberId }
        val effectiveRate = member?.effectiveHourlyRate(workspace?.defaultHourlyRate ?: 0L)
            ?: (workspace?.defaultHourlyRate ?: 0L)

        var appWeek = 0
        var pendWeek = 0
        var appMonth = 0
        var pendMonth = 0
        var appYear = 0
        var pendYear = 0

        mine.forEach { entry ->
            val mins = entry.durationMinutes.toInt()
            val status = entry.parsedStatus
            if (OvertimeTimeUtils.isDateInCurrentWeek(entry.dateIso)) {
                if (status == OvertimeStatus.APPROVED) appWeek += mins
                if (status == OvertimeStatus.PENDING) pendWeek += mins
            }
            if (OvertimeTimeUtils.isDateInCurrentMonth(entry.dateIso)) {
                if (status == OvertimeStatus.APPROVED) appMonth += mins
                if (status == OvertimeStatus.PENDING) pendMonth += mins
            }
            if (OvertimeTimeUtils.isDateInCurrentYear(entry.dateIso)) {
                if (status == OvertimeStatus.APPROVED) appYear += mins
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
            approvedWeekPay = OvertimeTimeUtils.calculateOvertimePay(appWeek, effectiveRate),
            approvedMonthPay = OvertimeTimeUtils.calculateOvertimePay(appMonth, effectiveRate),
            approvedYearPay = OvertimeTimeUtils.calculateOvertimePay(appYear, effectiveRate)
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
            val matchesPeriod = when (filter.period) {
                RecapPeriod.THIS_WEEK -> OvertimeTimeUtils.isDateInCurrentWeek(entry.dateIso)
                RecapPeriod.THIS_MONTH -> OvertimeTimeUtils.isDateInCurrentMonth(entry.dateIso)
                RecapPeriod.CUSTOM_MONTH -> OvertimeTimeUtils.isDateInYearMonth(entry.dateIso, filter.selectedYearMonth)
                RecapPeriod.ALL_TIME -> true
            }
            matchesMember && matchesPeriod
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptyList()
    )

    val memberSummaries: StateFlow<List<MemberOvertimeSummary>> = combine(
        membersState,
        entriesState,
        recapFilter,
        activeMember,
        activeWorkspace
    ) { mState, eState, filter, currentMember, workspace ->
        val members = (mState as? UiState.Success)?.data ?: return@combine emptyList()
        val allEntries = (eState as? UiState.Success)?.data ?: emptyList()
        val isAdmin = currentMember?.parsedRole?.isAdminRole == true
        val effectiveMemberId = if (isAdmin) filter.selectedMemberId else (currentMember?.id ?: currentUserId)
        val workspaceDefaultRate = workspace?.defaultHourlyRate ?: 0L

        val scopedMembers = if (effectiveMemberId != null) {
            members.filter { it.id == effectiveMemberId }
        } else {
            members
        }

        scopedMembers.map { m ->
            val mEntries = allEntries.filter { it.memberId == m.id }
            val weekApproved = mEntries
                .filter { it.parsedStatus == OvertimeStatus.APPROVED && OvertimeTimeUtils.isDateInCurrentWeek(it.dateIso) }
                .sumOf { it.durationMinutes.toInt() }
            val monthApproved = mEntries
                .filter { it.parsedStatus == OvertimeStatus.APPROVED && OvertimeTimeUtils.isDateInCurrentMonth(it.dateIso) }
                .sumOf { it.durationMinutes.toInt() }

            val periodEntries = mEntries.filter { entry ->
                when (filter.period) {
                    RecapPeriod.THIS_WEEK -> OvertimeTimeUtils.isDateInCurrentWeek(entry.dateIso)
                    RecapPeriod.THIS_MONTH -> OvertimeTimeUtils.isDateInCurrentMonth(entry.dateIso)
                    RecapPeriod.CUSTOM_MONTH -> OvertimeTimeUtils.isDateInYearMonth(entry.dateIso, filter.selectedYearMonth)
                    RecapPeriod.ALL_TIME -> true
                }
            }
            val periodApproved = periodEntries
                .filter { it.parsedStatus == OvertimeStatus.APPROVED }
                .sumOf { it.durationMinutes.toInt() }
            val effectiveRate = m.effectiveHourlyRate(workspaceDefaultRate)

            MemberOvertimeSummary(
                memberId = m.id,
                memberName = m.fullName,
                division = m.division,
                role = m.parsedRole,
                approvedWeekMinutes = weekApproved,
                approvedMonthMinutes = monthApproved,
                approvedPeriodMinutes = periodApproved,
                pendingPeriodMinutes = periodEntries.filter { it.parsedStatus == OvertimeStatus.PENDING }
                    .sumOf { it.durationMinutes.toInt() },
                approvedCount = periodEntries.count { it.parsedStatus == OvertimeStatus.APPROVED },
                pendingCount = periodEntries.count { it.parsedStatus == OvertimeStatus.PENDING },
                rejectedCount = periodEntries.count { it.parsedStatus == OvertimeStatus.REJECTED },
                effectiveHourlyRate = effectiveRate,
                approvedWeekPay = OvertimeTimeUtils.calculateOvertimePay(weekApproved, effectiveRate),
                approvedMonthPay = OvertimeTimeUtils.calculateOvertimePay(monthApproved, effectiveRate),
                approvedPeriodPay = OvertimeTimeUtils.calculateOvertimePay(periodApproved, effectiveRate)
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
            RecapPeriod.THIS_WEEK -> "Minggu Ini"
            RecapPeriod.THIS_MONTH -> "Bulan Ini (${OvertimeTimeUtils.formatYearMonthIndonesian(OvertimeTimeUtils.currentYearMonth())})"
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
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.joinWorkspaceByCode(joinCode, fullName, division, pin)
            _isBusy.value = false
            result.onSuccess { wsId ->
                selectWorkspace(wsId)
                showMessage("Berhasil bergabung ke tim!")
                onSuccess()
            }.onFailure { err ->
                showMessage(err.localizedMessage ?: "Gagal bergabung ke tim.")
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

    fun approveOvertime(entryId: String) {
        val ws = activeWorkspace.value ?: return
        val adminName = activeMember.value?.fullName ?: currentUserDisplayName
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.approveOvertimeEntry(ws.id, entryId, adminName)
            _isBusy.value = false
            result.onSuccess {
                showMessage("Lembur disetujui oleh $adminName.")
            }.onFailure { err ->
                showMessage(err.localizedMessage ?: "Gagal menyetujui pengajuan.")
            }
        }
    }

    fun rejectOvertime(entryId: String, reason: String, onSuccess: () -> Unit = {}) {
        val ws = activeWorkspace.value ?: return
        val adminName = activeMember.value?.fullName ?: currentUserDisplayName
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.rejectOvertimeEntry(ws.id, entryId, adminName, reason)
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
