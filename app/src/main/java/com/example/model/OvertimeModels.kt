package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class MemberRole(val label: String) {
    PRIMARY_ADMIN("Admin Utama"),
    ADMIN("Admin"),
    MEMBER("Anggota");

    val isAdminRole: Boolean
        get() = this == PRIMARY_ADMIN || this == ADMIN

    companion object {
        fun fromRaw(raw: String?): MemberRole {
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MEMBER
        }
    }
}

enum class MembershipStatus(val label: String) {
    PENDING("Menunggu Persetujuan"),
    APPROVED("Disetujui"),
    REJECTED("Ditolak");

    companion object {
        fun fromRaw(raw: String?): MembershipStatus {
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: APPROVED
        }
    }
}

enum class OvertimeRateMode(val label: String) {
    FLAT("Tarif Rata per Jam"),
    TIERED("Tarif Bertingkat per Jam");

    companion object {
        fun fromRaw(raw: String?): OvertimeRateMode {
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: FLAT
        }
    }
}

enum class OvertimeStatus(val label: String) {
    PENDING("Menunggu Persetujuan"),
    APPROVED("Disetujui"),
    REJECTED("Ditolak");

    companion object {
        fun fromRaw(raw: String?): OvertimeStatus {
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING
        }
    }
}

enum class RecapPeriod(val label: String) {
    TODAY("Hari Ini"),
    SPECIFIC_DATE("Pilih Tanggal"),
    THIS_WEEK("Mingguan"),
    CUSTOM_MONTH("Bulanan"),
    ALL_TIME("Semua Waktu")
}

enum class AppThemeMode(val label: String) {
    SYSTEM("Ikuti Sistem"),
    LIGHT("Mode Terang"),
    DARK("Mode Gelap");

    companion object {
        fun fromRaw(raw: String?): AppThemeMode {
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SYSTEM
        }
    }
}

@Keep
@IgnoreExtraProperties
data class WorkspaceInvite(
    @DocumentId val id: String = "",
    val workspaceId: String = "",
    val workspaceName: String = "",
    val joinCode: String = "",
    val ownerUid: String = "",
    val adminCount: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Workspace(
    @DocumentId val id: String = "",
    val name: String = "",
    val joinCode: String = "",
    val ownerUid: String = "",
    val adminUids: List<String> = emptyList(),
    val memberUids: List<String> = emptyList(),
    val demoMode: Boolean = false,
    val webPortalUrl: String? = null,
    val rateEnabled: Boolean = false,
    val rateMode: String = OvertimeRateMode.FLAT.name,
    val defaultHourlyRate: Long = 0L,
    val tier1HourlyRate: Long = 0L,
    val tier2HourlyRate: Long = 0L,
    val tier3PlusHourlyRate: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedRateMode: OvertimeRateMode
        get() = OvertimeRateMode.fromRaw(rateMode)

    val hasAnyConfiguredRate: Boolean
        get() = when (parsedRateMode) {
            OvertimeRateMode.FLAT -> defaultHourlyRate > 0L
            OvertimeRateMode.TIERED -> tier1HourlyRate > 0L || tier2HourlyRate > 0L || tier3PlusHourlyRate > 0L
        }
}

@Keep
@IgnoreExtraProperties
data class WorkspaceMember(
    @DocumentId val id: String = "",
    val workspaceId: String = "",
    val userId: String = "",
    val fullName: String = "",
    val division: String = "",
    val role: String = MemberRole.MEMBER.name,
    val requestedRole: String = MemberRole.MEMBER.name,
    val membershipStatus: String = MembershipStatus.APPROVED.name,
    val reviewedByUid: String? = null,
    val reviewedByName: String? = null,
    val approvedByName: String? = null,
    val approvedByEmail: String? = null,
    val approvedAt: Timestamp? = null,
    val rejectionReason: String? = null,
    val pinHash: String = "",
    val active: Boolean = true,
    val hourlyRate: Long = 0L,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedRole: MemberRole
        get() = MemberRole.fromRaw(role)

    val parsedRequestedRole: MemberRole
        get() = MemberRole.fromRaw(requestedRole)

    val parsedMembershipStatus: MembershipStatus
        get() = MembershipStatus.fromRaw(membershipStatus)

    val isApprovedMember: Boolean
        get() = parsedMembershipStatus == MembershipStatus.APPROVED

    val hasPin: Boolean
        get() = pinHash.isNotBlank()

    fun effectiveReviewerName(): String? {
        return approvedByName?.trim()?.takeIf { it.isNotBlank() }
            ?: reviewedByName?.trim()?.takeIf { it.isNotBlank() }
    }

    fun effectiveReviewedAt(): Timestamp? = approvedAt ?: updatedAt

    fun effectiveHourlyRate(workspaceDefaultRate: Long): Long {
        return when {
            hourlyRate > 0L -> hourlyRate
            workspaceDefaultRate > 0L -> workspaceDefaultRate
            else -> 0L
        }
    }
}

@Keep
@IgnoreExtraProperties
data class OvertimeEntry(
    @DocumentId val id: String = "",
    val workspaceId: String = "",
    val userId: String = "",
    val memberId: String = "",
    val memberName: String = "",
    val memberDivision: String = "",
    val submitterRole: String? = null,
    val dateIso: String = "",
    val startTime: String = "",
    val endTime: String = "",
    val durationMinutes: Long = 0L,
    val overnight: Boolean = false,
    val notes: String = "",
    val status: String = OvertimeStatus.PENDING.name,
    val reviewedByUid: String? = null,
    val reviewedByName: String? = null,
    val approvedByName: String? = null,
    val approvedByEmail: String? = null,
    val approvedAt: Timestamp? = null,
    val rejectionReason: String? = null,
    val reviewedAt: Timestamp? = null,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedStatus: OvertimeStatus
        get() = OvertimeStatus.fromRaw(status)

    val parsedSubmitterRole: MemberRole
        get() = MemberRole.fromRaw(submitterRole)

    fun effectiveReviewerName(): String? {
        return approvedByName?.trim()?.takeIf { it.isNotBlank() }
            ?: reviewedByName?.trim()?.takeIf { it.isNotBlank() }
    }

    fun effectiveReviewedAt(): Timestamp? = approvedAt ?: reviewedAt
}

data class MemberOvertimeSummary(
    val memberId: String,
    val memberName: String,
    val division: String,
    val role: MemberRole,
    val approvedWeekMinutes: Int,
    val approvedMonthMinutes: Int,
    val approvedPeriodMinutes: Int,
    val pendingPeriodMinutes: Int,
    val approvedCount: Int,
    val pendingCount: Int,
    val rejectedCount: Int,
    val effectiveHourlyRate: Long = 0L,
    val approvedWeekPay: Long = 0L,
    val approvedMonthPay: Long = 0L,
    val approvedPeriodPay: Long = 0L
)

data class PersonalOvertimeStats(
    val approvedWeekMinutes: Int = 0,
    val pendingWeekMinutes: Int = 0,
    val approvedMonthMinutes: Int = 0,
    val pendingMonthMinutes: Int = 0,
    val approvedYearMinutes: Int = 0,
    val pendingYearMinutes: Int = 0,
    val effectiveHourlyRate: Long = 0L,
    val approvedMonthPay: Long = 0L,
    val approvedWeekPay: Long = 0L,
    val approvedYearPay: Long = 0L
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
