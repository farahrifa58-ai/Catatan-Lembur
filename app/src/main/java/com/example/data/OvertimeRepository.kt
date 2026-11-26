package com.example.data

import android.content.Context
import com.example.R
import com.example.model.MemberRole
import com.example.model.OvertimeEntry
import com.example.model.OvertimeStatus
import com.example.model.Workspace
import com.example.model.WorkspaceMember
import com.example.util.OvertimeTimeUtils
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale

class OvertimeRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Pengguna harus masuk dengan Google terlebih dahulu.")
    }

    // --- REAL-TIME STREAMS (aligned 1:1 with firestore.rules allow list) ---

    fun observeWorkspaces(userId: String): Flow<List<Workspace>> = flow {
        val uid = userId.takeIf { it.isNotBlank() } ?: requireUserId()
        val path = "workspaces"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Workspace::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfSignedIn(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeMembers(workspaceId: String, userId: String): Flow<List<WorkspaceMember>> = flow {
        val uid = userId.takeIf { it.isNotBlank() } ?: requireUserId()
        val path = "workspaces/$workspaceId/members"
        emitAll(
            db.collection("workspaces")
                .document(workspaceId)
                .collection("members")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        WorkspaceMember::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareBy<WorkspaceMember> {
                            when (it.parsedRole) {
                                MemberRole.PRIMARY_ADMIN -> 0
                                MemberRole.ADMIN -> 1
                                MemberRole.MEMBER -> 2
                            }
                        }.thenBy { it.fullName.lowercase(Locale.US) }
                    )
                }
                .catch { error ->
                    logStreamErrorIfSignedIn(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeOvertimeEntries(workspaceId: String, userId: String): Flow<List<OvertimeEntry>> = flow {
        val uid = userId.takeIf { it.isNotBlank() } ?: requireUserId()
        val path = "workspaces/$workspaceId/overtimeEntries"
        emitAll(
            db.collection("workspaces")
                .document(workspaceId)
                .collection("overtimeEntries")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        OvertimeEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<OvertimeEntry> { it.dateIso }
                            .thenByDescending { it.createdAt ?: Timestamp(0, 0) }
                    )
                }
                .catch { error ->
                    logStreamErrorIfSignedIn(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    private fun logStreamErrorIfSignedIn(
        error: Throwable,
        expectedUid: String,
        op: OperationType,
        path: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val toLog = firestoreError ?: (error as? Exception)
        if (toLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(toLog, op, path)
        }
    }

    // --- WORKSPACE MANAGEMENT ---

    suspend fun createWorkspace(
        teamName: String,
        ownerName: String,
        ownerDivision: String,
        pin: String
    ): Result<Workspace> {
        val cleanTeam = teamName.trim()
        val cleanOwner = ownerName.trim()
        val cleanDiv = ownerDivision.trim().ifBlank { "Manajemen" }
        val cleanPin = pin.trim()
        if (cleanTeam.length !in 2..100) {
            return Result.failure(IllegalArgumentException("Nama tim harus 2–100 karakter."))
        }
        if (cleanOwner.length !in 2..80) {
            return Result.failure(IllegalArgumentException("Nama lengkap harus 2–80 karakter."))
        }
        if (cleanPin.isNotEmpty() && (cleanPin.length !in 4..6 || !cleanPin.all { it.isDigit() })) {
            return Result.failure(IllegalArgumentException("PIN harus berupa 4–6 digit angka."))
        }

        val workspaceId = OvertimeTimeUtils.generateId("ws")
        val joinCode = OvertimeTimeUtils.generateJoinCode()
        val webPortalUrl = OvertimeTimeUtils.buildWebPortalUrl(joinCode)
        var currentPath = "workspaces/$workspaceId"

        return try {
            val uid = requireUserId()

            val workspacePayload = mapOf(
                "name" to cleanTeam,
                "joinCode" to joinCode,
                "ownerUid" to uid,
                "adminUids" to listOf(uid),
                "memberUids" to listOf(uid),
                "demoMode" to false,
                "webPortalUrl" to webPortalUrl,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("workspaces").document(workspaceId).set(workspacePayload).await()

            currentPath = "workspaceInvites/$joinCode"
            val invitePayload = mapOf(
                "workspaceId" to workspaceId,
                "workspaceName" to cleanTeam,
                "joinCode" to joinCode,
                "ownerUid" to uid,
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("workspaceInvites").document(joinCode).set(invitePayload).await()

            currentPath = "workspaces/$workspaceId/members/$uid"
            val memberPayload = mapOf(
                "workspaceId" to workspaceId,
                "userId" to uid,
                "fullName" to cleanOwner,
                "division" to cleanDiv,
                "role" to MemberRole.PRIMARY_ADMIN.name,
                "pinHash" to OvertimeTimeUtils.sha256Hex(cleanPin),
                "active" to true,
                "memberUids" to listOf(uid),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("workspaces").document(workspaceId)
                .collection("members").document(uid)
                .set(memberPayload)
                .await()

            Result.success(
                Workspace(
                    id = workspaceId,
                    name = cleanTeam,
                    joinCode = joinCode,
                    ownerUid = uid,
                    adminUids = listOf(uid),
                    memberUids = listOf(uid),
                    demoMode = false,
                    webPortalUrl = webPortalUrl
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, currentPath)
            Result.failure(e)
        }
    }

    suspend fun joinWorkspaceByCode(
        joinCodeInput: String,
        fullName: String,
        division: String,
        pin: String
    ): Result<String> {
        val cleanCode = joinCodeInput.trim().uppercase(Locale.US)
        val cleanName = fullName.trim()
        val cleanDiv = division.trim()
        val cleanPin = pin.trim()

        if (cleanCode.length !in 4..24 || !cleanCode.matches(Regex("^[A-Z0-9_\\-]+$"))) {
            return Result.failure(IllegalArgumentException("Format Kode Bergabung Tim tidak valid (contoh: LMB-XXXXXX)."))
        }
        if (cleanName.length !in 2..80) {
            return Result.failure(IllegalArgumentException("Nama lengkap minimal 2 karakter."))
        }
        if (cleanDiv.length !in 1..80) {
            return Result.failure(IllegalArgumentException("Divisi / Jabatan wajib diisi."))
        }
        if (cleanPin.length !in 4..6 || !cleanPin.all { it.isDigit() }) {
            return Result.failure(IllegalArgumentException("PIN keamanan wajib 4–6 digit angka."))
        }

        var currentPath = "workspaceInvites/$cleanCode"
        return try {
            val uid = requireUserId()
            val inviteSnap = db.collection("workspaceInvites").document(cleanCode).get().await()
            if (!inviteSnap.exists()) {
                return Result.failure(IllegalArgumentException("Kode tim \"$cleanCode\" tidak ditemukan."))
            }
            val workspaceId = inviteSnap.getString("workspaceId")?.takeIf { it.isNotBlank() }
                ?: return Result.failure(IllegalStateException("Data undangan tidak valid."))

            currentPath = "workspaces/$workspaceId"
            val wsRef = db.collection("workspaces").document(workspaceId)
            // First check if user is already a member; if not, append own UID via FieldValue.arrayUnion
            val existingWs = try {
                wsRef.get().await()
            } catch (_: Exception) {
                null
            }

            if (existingWs == null || !existingWs.exists()) {
                wsRef.update(
                    mapOf(
                        "memberUids" to FieldValue.arrayUnion(uid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val updatedWs = wsRef.get().await()
            val memberUids = (updatedWs.get("memberUids") as? List<*>)
                ?.mapNotNull { it as? String }
                ?.distinct()
                ?.ifEmpty { listOf(uid) }
                ?: listOf(uid)

            currentPath = "workspaces/$workspaceId/members/$uid"
            val memberRef = wsRef.collection("members").document(uid)
            val existingMember = try {
                memberRef.get().await()
            } catch (_: Exception) {
                null
            }

            if (existingMember == null || !existingMember.exists()) {
                val memberPayload = mapOf(
                    "workspaceId" to workspaceId,
                    "userId" to uid,
                    "fullName" to cleanName,
                    "division" to cleanDiv,
                    "role" to MemberRole.MEMBER.name,
                    "pinHash" to OvertimeTimeUtils.sha256Hex(cleanPin),
                    "active" to true,
                    "memberUids" to memberUids,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                memberRef.set(memberPayload).await()
            } else {
                memberRef.update(
                    mapOf(
                        "fullName" to cleanName,
                        "division" to cleanDiv,
                        "pinHash" to OvertimeTimeUtils.sha256Hex(cleanPin),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            Result.success(workspaceId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }

    /**
     * Syncs denormalized memberUids onto member & overtime docs when new members join a workspace.
     * Executed quietly by Admin clients so newly joined members immediately see full team rosters.
     */
    suspend fun syncMemberUidsIfNeeded(
        workspace: Workspace,
        members: List<WorkspaceMember>,
        entries: List<OvertimeEntry>
    ): Result<Unit> {
        val targetUids = workspace.memberUids.distinct()
        if (targetUids.isEmpty() || workspace.id.isBlank()) return Result.success(Unit)
        val path = "workspaces/${workspace.id}"
        return try {
            val uid = requireUserId()
            if (uid !in workspace.adminUids) return Result.success(Unit)

            val wsRef = db.collection("workspaces").document(workspace.id)
            val batch = db.batch()
            var ops = 0

            members.filter { !it.memberUids.containsAll(targetUids) }.forEach { m ->
                batch.update(
                    wsRef.collection("members").document(m.id),
                    mapOf("memberUids" to targetUids, "updatedAt" to FieldValue.serverTimestamp())
                )
                ops++
            }
            entries.filter { !it.memberUids.containsAll(targetUids) }.forEach { e ->
                batch.update(
                    wsRef.collection("overtimeEntries").document(e.id),
                    mapOf("memberUids" to targetUids, "updatedAt" to FieldValue.serverTimestamp())
                )
                ops++
            }

            if (ops > 0) {
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- MULTI-ADMIN ROLE MANAGEMENT (5 TO 10 ADMINS, MAX 10) ---

    suspend fun toggleMemberAdminRole(
        workspace: Workspace,
        member: WorkspaceMember,
        promoteToAdmin: Boolean
    ): Result<Unit> {
        if (member.parsedRole == MemberRole.PRIMARY_ADMIN) {
            return Result.failure(IllegalArgumentException("Peran Admin Utama tidak dapat dicabut."))
        }
        val path = "workspaces/${workspace.id}/members/${member.id}"
        return try {
            val uid = requireUserId()
            if (workspace.ownerUid != uid) {
                return Result.failure(IllegalStateException("Hanya Admin Utama yang dapat mengatur peran Admin."))
            }

            val currentAdmins = workspace.adminUids.toMutableList()
            val newRole = if (promoteToAdmin) {
                if (member.id !in currentAdmins && currentAdmins.size >= 10) {
                    return Result.failure(IllegalArgumentException("Batas maksimal 10 Admin per tim telah tercapai."))
                }
                if (member.id !in currentAdmins) currentAdmins.add(member.id)
                MemberRole.ADMIN
            } else {
                currentAdmins.remove(member.id)
                MemberRole.MEMBER
            }

            // Ensure owner always remains in adminUids
            if (workspace.ownerUid !in currentAdmins) {
                currentAdmins.add(0, workspace.ownerUid)
            }

            val wsRef = db.collection("workspaces").document(workspace.id)
            wsRef.update(
                mapOf(
                    "adminUids" to currentAdmins.take(10),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            wsRef.collection("members").document(member.id).update(
                mapOf(
                    "role" to newRole.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateWorkspaceDefaultHourlyRate(
        workspaceId: String,
        defaultHourlyRate: Long
    ): Result<Unit> {
        if (defaultHourlyRate !in 0L..100_000_000L) {
            return Result.failure(IllegalArgumentException("Tarif lembur harus antara Rp 0 hingga Rp 100.000.000/jam."))
        }
        val path = "workspaces/$workspaceId"
        return try {
            requireUserId()
            db.collection("workspaces").document(workspaceId)
                .update(
                    mapOf(
                        "defaultHourlyRate" to defaultHourlyRate,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMemberHourlyRate(
        workspaceId: String,
        memberId: String,
        hourlyRate: Long
    ): Result<Unit> {
        if (hourlyRate !in 0L..100_000_000L) {
            return Result.failure(IllegalArgumentException("Tarif lembur harus antara Rp 0 hingga Rp 100.000.000/jam."))
        }
        val path = "workspaces/$workspaceId/members/$memberId"
        return try {
            requireUserId()
            db.collection("workspaces").document(workspaceId)
                .collection("members").document(memberId)
                .update(
                    mapOf(
                        "hourlyRate" to hourlyRate,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateOwnMemberProfile(
        workspaceId: String,
        memberId: String,
        fullName: String,
        division: String,
        newPin: String?,
        hourlyRate: Long? = null
    ): Result<Unit> {
        val cleanName = fullName.trim()
        val cleanDiv = division.trim()
        val cleanPin = newPin?.trim().orEmpty()
        if (cleanName.length !in 2..80) {
            return Result.failure(IllegalArgumentException("Nama lengkap harus 2–80 karakter."))
        }
        if (cleanDiv.length !in 1..80) {
            return Result.failure(IllegalArgumentException("Divisi tidak boleh kosong."))
        }
        if (cleanPin.isNotEmpty() && (cleanPin.length !in 4..6 || !cleanPin.all { it.isDigit() })) {
            return Result.failure(IllegalArgumentException("PIN baru harus 4–6 digit angka."))
        }
        if (hourlyRate != null && hourlyRate !in 0L..100_000_000L) {
            return Result.failure(IllegalArgumentException("Tarif lembur harus antara Rp 0 hingga Rp 100.000.000/jam."))
        }

        val path = "workspaces/$workspaceId/members/$memberId"
        return try {
            requireUserId()
            val updates = mutableMapOf<String, Any>(
                "fullName" to cleanName,
                "division" to cleanDiv,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanPin.isNotEmpty()) {
                updates["pinHash"] = OvertimeTimeUtils.sha256Hex(cleanPin)
            }
            if (hourlyRate != null) {
                updates["hourlyRate"] = hourlyRate
            }
            db.collection("workspaces").document(workspaceId)
                .collection("members").document(memberId)
                .update(updates)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- OVERTIME SUBMISSION, EDIT, CANCEL & ADMIN APPROVAL ---

    suspend fun submitOvertimeEntry(
        workspace: Workspace,
        member: WorkspaceMember,
        dateIso: String,
        startTime: String,
        endTime: String,
        notes: String
    ): Result<Unit> {
        val cleanNotes = notes.trim()
        if (cleanNotes.length !in 1..500) {
            return Result.failure(IllegalArgumentException("Keterangan tugas lembur wajib diisi (1–500 karakter)."))
        }
        val duration = OvertimeTimeUtils.calculateDuration(startTime, endTime)
        if (duration.durationMinutes !in 1..1440) {
            return Result.failure(IllegalArgumentException("Durasi lembur tidak valid."))
        }

        val entryId = OvertimeTimeUtils.generateId("ot")
        val path = "workspaces/${workspace.id}/overtimeEntries/$entryId"
        return try {
            val uid = requireUserId()
            val payload = mapOf(
                "workspaceId" to workspace.id,
                "userId" to uid,
                "memberId" to member.id,
                "memberName" to member.fullName,
                "memberDivision" to member.division,
                "dateIso" to dateIso,
                "startTime" to startTime,
                "endTime" to endTime,
                "durationMinutes" to duration.durationMinutes.toLong(),
                "overnight" to duration.overnight,
                "notes" to cleanNotes,
                "status" to OvertimeStatus.PENDING.name,
                "memberUids" to workspace.memberUids.ifEmpty { listOf(uid) },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("workspaces").document(workspace.id)
                .collection("overtimeEntries").document(entryId)
                .set(payload)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePendingOvertimeEntry(
        workspaceId: String,
        entryId: String,
        dateIso: String,
        startTime: String,
        endTime: String,
        notes: String
    ): Result<Unit> {
        val cleanNotes = notes.trim()
        if (cleanNotes.length !in 1..500) {
            return Result.failure(IllegalArgumentException("Keterangan lembur wajib diisi (1–500 karakter)."))
        }
        val duration = OvertimeTimeUtils.calculateDuration(startTime, endTime)
        if (duration.durationMinutes !in 1..1440) {
            return Result.failure(IllegalArgumentException("Durasi lembur tidak valid."))
        }

        val path = "workspaces/$workspaceId/overtimeEntries/$entryId"
        return try {
            requireUserId()
            db.collection("workspaces").document(workspaceId)
                .collection("overtimeEntries").document(entryId)
                .update(
                    mapOf(
                        "dateIso" to dateIso,
                        "startTime" to startTime,
                        "endTime" to endTime,
                        "durationMinutes" to duration.durationMinutes.toLong(),
                        "overnight" to duration.overnight,
                        "notes" to cleanNotes,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun cancelPendingOvertimeEntry(workspaceId: String, entryId: String): Result<Unit> {
        val path = "workspaces/$workspaceId/overtimeEntries/$entryId"
        return try {
            requireUserId()
            db.collection("workspaces").document(workspaceId)
                .collection("overtimeEntries").document(entryId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun approveOvertimeEntry(
        workspaceId: String,
        entryId: String,
        adminName: String
    ): Result<Unit> {
        val path = "workspaces/$workspaceId/overtimeEntries/$entryId"
        return try {
            val uid = requireUserId()
            db.collection("workspaces").document(workspaceId)
                .collection("overtimeEntries").document(entryId)
                .update(
                    mapOf(
                        "status" to OvertimeStatus.APPROVED.name,
                        "reviewedByUid" to uid,
                        "reviewedByName" to adminName.trim().ifBlank { "Admin" },
                        "reviewedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun rejectOvertimeEntry(
        workspaceId: String,
        entryId: String,
        adminName: String,
        reason: String
    ): Result<Unit> {
        val cleanReason = reason.trim()
        if (cleanReason.length !in 1..300) {
            return Result.failure(IllegalArgumentException("Alasan penolakan wajib diisi (1–300 karakter)."))
        }
        val path = "workspaces/$workspaceId/overtimeEntries/$entryId"
        return try {
            val uid = requireUserId()
            db.collection("workspaces").document(workspaceId)
                .collection("overtimeEntries").document(entryId)
                .update(
                    mapOf(
                        "status" to OvertimeStatus.REJECTED.name,
                        "reviewedByUid" to uid,
                        "reviewedByName" to adminName.trim().ifBlank { "Admin" },
                        "rejectionReason" to cleanReason,
                        "reviewedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- DEMO SEED (1 TEAM, 5 ADMINS, 5 MEMBERS, 12 REALISTIC OVERTIME ENTRIES) ---

    suspend fun seedDemoWorkspace(currentUserName: String): Result<Workspace> {
        val workspaceId = OvertimeTimeUtils.generateId("ws_demo")
        val joinCode = OvertimeTimeUtils.generateJoinCode()
        val webPortalUrl = OvertimeTimeUtils.buildWebPortalUrl(joinCode)
        val teamName = "PT Karya Digital Nusantara (Demo)"
        var currentPath = "workspaces/$workspaceId"

        return try {
            val uid = requireUserId()
            val ownerDisplayName = currentUserName.trim().ifBlank { "Anda (Admin Utama)" }

            val demoAdminIds = listOf(uid, "demo_admin_2", "demo_admin_3", "demo_admin_4", "demo_admin_5")
            val wsPayload = mapOf(
                "name" to teamName,
                "joinCode" to joinCode,
                "ownerUid" to uid,
                "adminUids" to demoAdminIds,
                "memberUids" to listOf(uid),
                "demoMode" to true,
                "webPortalUrl" to webPortalUrl,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("workspaces").document(workspaceId).set(wsPayload).await()

            currentPath = "workspaceInvites/$joinCode"
            db.collection("workspaceInvites").document(joinCode).set(
                mapOf(
                    "workspaceId" to workspaceId,
                    "workspaceName" to teamName,
                    "joinCode" to joinCode,
                    "ownerUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // Seed 5 Admins (including current user as Primary Admin) + 5 Members
            data class DemoPerson(val id: String, val name: String, val div: String, val role: MemberRole)
            val roster = listOf(
                DemoPerson(uid, ownerDisplayName, "HR & Operasional", MemberRole.PRIMARY_ADMIN),
                DemoPerson("demo_admin_2", "Budi Santoso", "Engineering Lead", MemberRole.ADMIN),
                DemoPerson("demo_admin_3", "Rina Kusuma", "Finance & Payroll", MemberRole.ADMIN),
                DemoPerson("demo_admin_4", "Dimas Prasetyo", "Product Manager", MemberRole.ADMIN),
                DemoPerson("demo_admin_5", "Nadia Putri", "Operations Supervisor", MemberRole.ADMIN),
                DemoPerson("demo_member_1", "Citra Dewi", "Backend Developer", MemberRole.MEMBER),
                DemoPerson("demo_member_2", "Agus Wijaya", "Frontend & iOS Web", MemberRole.MEMBER),
                DemoPerson("demo_member_3", "Sari Melati", "QA Automation", MemberRole.MEMBER),
                DemoPerson("demo_member_4", "Fajar Nugroho", "DevOps Engineer", MemberRole.MEMBER),
                DemoPerson("demo_member_5", "Tari Wulandari", "Customer Success", MemberRole.MEMBER)
            )

            val wsRef = db.collection("workspaces").document(workspaceId)
            val batch = db.batch()
            val defaultPinHash = OvertimeTimeUtils.sha256Hex("1234")

            roster.forEach { person ->
                val mRef = wsRef.collection("members").document(person.id)
                batch.set(
                    mRef,
                    mapOf(
                        "workspaceId" to workspaceId,
                        "userId" to uid,
                        "fullName" to person.name,
                        "division" to person.div,
                        "role" to person.role.name,
                        "pinHash" to defaultPinHash,
                        "active" to true,
                        "memberUids" to listOf(uid),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            // Seed 12 realistic overtime records (Approved, Pending, Rejected + cross-midnight shifts)
            data class DemoOvertime(
                val personIdx: Int,
                val daysAgo: Int,
                val start: String,
                val end: String,
                val notes: String,
                val status: OvertimeStatus,
                val reviewerName: String? = null,
                val rejectReason: String? = null
            )

            val demoEntries = listOf(
                // Pending entries ready for 1-click Admin Approval testing
                DemoOvertime(5, 0, "18:00", "21:30", "Migrasi API pembayaran & uji beban server", OvertimeStatus.PENDING),
                DemoOvertime(6, 0, "22:00", "02:00", "Deploy rilis portal web iOS lintas tengah malam", OvertimeStatus.PENDING),
                DemoOvertime(7, 1, "17:30", "20:00", "Regression testing modul rekap bulanan", OvertimeStatus.PENDING),
                DemoOvertime(0, 1, "18:00", "20:30", "Finalisasi audit jam kerja & jadwal shift tim", OvertimeStatus.PENDING),
                // Approved entries this week
                DemoOvertime(0, 2, "17:00", "21:00", "Rekonsiliasi payroll lembur bulan berjalan", OvertimeStatus.APPROVED, "Budi Santoso"),
                DemoOvertime(5, 2, "17:30", "21:30", "Optimasi query database Firestore produksi", OvertimeStatus.APPROVED, "Budi Santoso"),
                DemoOvertime(8, 3, "21:30", "01:30", "Maintenance sertifikat SSL & backup cluster malam", OvertimeStatus.APPROVED, "Nadia Putri"),
                DemoOvertime(6, 4, "18:00", "21:00", "Perbaikan tampilan responsif Safari iOS", OvertimeStatus.APPROVED, "Dimas Prasetyo"),
                // Rejected entry with clear admin note
                DemoOvertime(9, 2, "17:00", "19:00", "Follow up tiket pelanggan reguler", OvertimeStatus.REJECTED, "Rina Kusuma", "Masuk jam kerja shift sore, mohon lampirkan nomor tiket eskalasi"),
                // Approved earlier this month & previous month for Monthly/Yearly stats
                DemoOvertime(0, 10, "17:30", "21:00", "Penyusunan laporan evaluasi SDM kuartalan", OvertimeStatus.APPROVED, "Rina Kusuma"),
                DemoOvertime(7, 12, "18:00", "22:00", "Uji performa release v2.3 pra-produksi", OvertimeStatus.APPROVED, "Dimas Prasetyo"),
                DemoOvertime(8, 35, "22:00", "02:30", "Upgrade infrastruktur server bulan lalu", OvertimeStatus.APPROVED, "Budi Santoso")
            )

            demoEntries.forEachIndexed { idx, item ->
                val person = roster[item.personIdx]
                val dur = OvertimeTimeUtils.calculateDuration(item.start, item.end)
                val eRef = wsRef.collection("overtimeEntries").document("demo_ot_${idx + 1}")
                val rawMap = mutableMapOf<String, Any?>(
                    "workspaceId" to workspaceId,
                    "userId" to uid,
                    "memberId" to person.id,
                    "memberName" to person.name,
                    "memberDivision" to person.div,
                    "dateIso" to OvertimeTimeUtils.daysAgoIso(item.daysAgo),
                    "startTime" to item.start,
                    "endTime" to item.end,
                    "durationMinutes" to dur.durationMinutes.toLong(),
                    "overnight" to dur.overnight,
                    "notes" to item.notes,
                    "status" to item.status.name,
                    "memberUids" to listOf(uid),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (item.status != OvertimeStatus.PENDING && item.reviewerName != null) {
                    rawMap["reviewedByUid"] = uid
                    rawMap["reviewedByName"] = item.reviewerName
                    rawMap["reviewedAt"] = FieldValue.serverTimestamp()
                }
                if (item.status == OvertimeStatus.REJECTED && item.rejectReason != null) {
                    rawMap["rejectionReason"] = item.rejectReason
                }
                @Suppress("UNCHECKED_CAST")
                val cleanPayload = rawMap.filterValues { it != null } as Map<String, Any>
                batch.set(eRef, cleanPayload)
            }

            currentPath = "workspaces/$workspaceId/demoSeedBatch"
            batch.commit().await()

            Result.success(
                Workspace(
                    id = workspaceId,
                    name = teamName,
                    joinCode = joinCode,
                    ownerUid = uid,
                    adminUids = demoAdminIds,
                    memberUids = listOf(uid),
                    demoMode = true,
                    webPortalUrl = webPortalUrl
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, currentPath)
            Result.failure(e)
        }
    }
}
