package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.Announcement
import com.example.data.model.BlockedUser
import com.example.data.model.ContentReport
import com.example.data.model.StudyMessage
import com.example.data.model.StudyMessageType
import com.example.data.model.StudyRoom
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.google.firebase.Firebase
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
import java.util.UUID

class GroupStudyRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Google Sign-In is required for Group Study.")

    fun observeActiveRooms(): Flow<List<StudyRoom>> = flow {
        val uid = requireUserId()
        val path = "study_rooms"
        emitAll(
            db.collection(path)
                .whereEqualTo("active", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(StudyRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeRoomMessages(roomId: String): Flow<List<StudyMessage>> = flow {
        val uid = requireUserId()
        val path = "study_rooms/$roomId/messages"
        emitAll(
            db.collection("study_rooms").document(roomId).collection("messages")
                .whereEqualTo("flagged", false)
                .snapshots()
                .map { snap ->
                    snap.toObjects(StudyMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeBlockedUsers(userId: String): Flow<List<BlockedUser>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Cannot observe another user's block list." }
        val path = "users/$userId/blocked_users"
        emitAll(
            db.collection("users").document(userId).collection("blocked_users")
                .snapshots()
                .map { snap ->
                    snap.toObjects(BlockedUser::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observePublishedAnnouncements(): Flow<List<Announcement>> = flow {
        val uid = requireUserId()
        val path = "announcements"
        emitAll(
            db.collection(path)
                .whereEqualTo("published", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Announcement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createRoom(
        title: String,
        branchCode: String,
        curriculumCode: String,
        semester: Int,
        subjectCode: String,
        description: String,
    ): Result<String> {
        val roomId = "room_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "study_rooms/$roomId"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim()
            require(cleanTitle.length in 3..80) { "Room title must be 3 to 80 characters." }
            require(subjectCode.trim().length in 1..20) { "Subject code is required." }
            val payload = mapOf(
                "title" to cleanTitle,
                "branchCode" to branchCode.trim().take(20),
                "curriculumCode" to curriculumCode.trim().take(10),
                "semester" to semester.coerceIn(1, 6),
                "subjectCode" to subjectCode.trim().take(20),
                "description" to description.trim().take(300),
                "createdBy" to uid,
                "memberCount" to 1,
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            db.collection("study_rooms").document(roomId).set(payload).await()
            Result.success(roomId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
        roomId: String,
        branchCode: String,
        messageType: StudyMessageType,
        body: String,
    ): Result<Unit> {
        val messageId = "msg_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "study_rooms/$roomId/messages/$messageId"
        return try {
            val user = auth.currentUser ?: error("Google Sign-In is required.")
            val cleanBody = body.trim()
            require(cleanBody.length in 1..1000) { "Message must be 1 to 1000 characters." }
            val senderName = (user.displayName ?: user.email?.substringBefore('@') ?: "Student").take(60)
            val payload = mapOf(
                "roomId" to roomId,
                "senderId" to user.uid,
                "senderName" to senderName,
                "branchCode" to branchCode.trim().take(20),
                "messageType" to messageType.name,
                "body" to cleanBody,
                "flagged" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            db.collection("study_rooms").document(roomId)
                .collection("messages").document(messageId)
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

    suspend fun reportMessage(
        roomId: String,
        messageId: String,
        targetUserId: String,
        reason: String,
    ): Result<Unit> {
        val reportId = "rep_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "content_reports/$reportId"
        return try {
            val uid = requireUserId()
            val cleanReason = reason.trim()
            require(cleanReason.length in 3..300) { "Report reason must be 3 to 300 characters." }
            val reportPayload = mapOf(
                "reporterId" to uid,
                "roomId" to roomId,
                "messageId" to messageId,
                "targetUserId" to targetUserId,
                "reason" to cleanReason,
                "status" to "OPEN",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            db.collection("content_reports").document(reportId).set(reportPayload).await()
            db.collection("study_rooms").document(roomId)
                .collection("messages").document(messageId)
                .update(mapOf("flagged" to true, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun blockUser(blockedUserId: String, reason: String = "Blocked by student"): Result<Unit> {
        var path = "users/unknown/blocked_users/$blockedUserId"
        return try {
            val uid = requireUserId()
            path = "users/$uid/blocked_users/$blockedUserId"
            val payload = mapOf(
                "blockedUserId" to blockedUserId,
                "reason" to reason.trim().take(200),
                "createdAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            db.collection("users").document(uid)
                .collection("blocked_users").document(blockedUserId)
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

    suspend fun unblockUser(blockedUserId: String): Result<Unit> {
        var path = "users/unknown/blocked_users/$blockedUserId"
        return try {
            val uid = requireUserId()
            path = "users/$uid/blocked_users/$blockedUserId"
            db.collection("users").document(uid)
                .collection("blocked_users").document(blockedUserId)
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

    /**
     * Verifies server-side Admin authorization by checking /admins/{uid} or verified owner email.
     * Never trusts client-side role toggles.
     */
    suspend fun verifyServerAdminStatus(): Result<Boolean> {
        val user = auth.currentUser ?: return Result.success(false)
        val path = "admins/${user.uid}"
        return try {
            if (user.isEmailVerified && user.email.equals("narayananakka475@gmail.com", ignoreCase = true)) {
                return Result.success(true)
            }
            val doc = db.collection("admins").document(user.uid).get().await()
            Result.success(doc.exists())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun publishAnnouncement(
        title: String,
        body: String,
        branchCode: String,
        curriculumCode: String,
        published: Boolean = true,
    ): Result<Unit> {
        val annId = "ann_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "announcements/$annId"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim()
            val cleanBody = body.trim()
            require(cleanTitle.length in 3..120) { "Announcement title must be 3 to 120 characters." }
            require(cleanBody.length in 3..1000) { "Announcement body must be 3 to 1000 characters." }
            val payload = mapOf(
                "title" to cleanTitle,
                "body" to cleanBody,
                "branchCode" to branchCode.trim().take(20),
                "curriculumCode" to curriculumCode.trim().take(10),
                "authorId" to uid,
                "published" to published,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            db.collection("announcements").document(annId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }
}
